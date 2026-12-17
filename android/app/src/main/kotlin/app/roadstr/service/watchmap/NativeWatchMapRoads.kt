package app.roadstr.service.watchmap

import app.roadstr.core.discovery.RouteCorridor
import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.watchmap.WatchMapLine
import app.roadstr.core.watchmap.WatchMapLineKind
import app.roadstr.feature.navigation.NativeNavigationMapView
import app.roadstr.feature.route.NativeRouteTransportMode
import app.roadstr.service.hazards.NativeOverpassClient
import app.roadstr.service.hazards.NativeOverpassException
import app.roadstr.service.network.NativeSearchHttpTransport
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException

/**
 * The streets along the next stretch of the route, from OpenStreetMap through Overpass.
 *
 * Roadstr's own map is made of images, which are too heavy for the watch's link. One query covers
 * several kilometres ahead, so a trip asks a public mirror every few minutes, not at every fix.
 */
class NativeWatchMapRoads(
    transport: NativeSearchHttpTransport,
    /** Counts and failure kinds only; never coordinates or query text. */
    private val diagnostics: (String) -> Unit = {},
    private val clock: () -> Instant = Instant::now,
) {
    /** [version] changes whenever [lines] do. */
    data class Snapshot(val version: Int = 0, val lines: List<WatchMapLine> = emptyList())

    private class Reach(val aheadMeters: Double, val bufferMeters: Int, val highways: String)

    private val overpass = NativeOverpassClient(transport)
    private val lock = Any()
    private var snapshot = Snapshot()

    // The last two answers: the second covers the streets just behind, which are still on screen.
    private var newest: Map<Long, WatchMapLine> = emptyMap()
    private var fetchedRevision: Long? = null
    private var fetchedAtProgress = 0.0
    private var fetchedAhead = 0.0
    private var fetchedFast = false
    private var nextRetryAt: Instant? = null
    private var fetching = false

    fun current(): Snapshot = synchronized(lock) { snapshot }

    /** Whether [update] would ask the network now. */
    fun isDue(view: NativeNavigationMapView): Boolean = synchronized(lock) { dueLocked(view) }

    private fun dueLocked(view: NativeNavigationMapView): Boolean {
        if (fetching || nextRetryAt?.let { clock().isBefore(it) } == true) return false
        if (fetchedRevision != view.revision) return true
        if (fetchedFast && view.speedKilometresPerHour < SLOW_KMH) return true // off the motorway: the side streets matter again
        val travelled = view.progressMeters - fetchedAtProgress
        val end = fetchedAtProgress + fetchedAhead
        return travelled > fetchedAhead * REFETCH_FRACTION && end < view.progressMeters + view.remainingMeters
    }

    suspend fun update(view: NativeNavigationMapView) {
        synchronized(lock) {
            if (!dueLocked(view)) return
            fetching = true
        }
        try {
            fetch(view)
        } finally {
            synchronized(lock) { fetching = false }
        }
    }

    private suspend fun fetch(view: NativeNavigationMapView) {
        val reach = reach(view)
        val corridor = RouteCorridor.ahead(view.points, view.position, reach.aheadMeters, reach.bufferMeters)
        if (corridor == null) { // too close to the end, or off the route until the next reroute
            synchronized(lock) { nextRetryAt = clock().plus(NO_CORRIDOR_WAIT) }
            return
        }
        val line = corridor.points.joinToString(",") { "${overpass.coord(it.latitude)},${overpass.coord(it.longitude)}" }
        val query = "[out:json][timeout:20];way[highway~\"^(${reach.highways})(_link)?$\"]" +
            "[service!~\"^(parking_aisle|driveway)$\"][footway!~\"^(sidewalk|crossing)$\"][area!=yes]" +
            "(around:${reach.bufferMeters},$line);out tags geom qt $MAX_WAYS;"
        var lastError: Exception? = null
        repeat(overpass.mirrorCount) {
            try {
                val ways = parse(overpass.fetchElements(query, MAX_BYTES, TIMEOUT_MILLIS))
                overpass.noteSuccess()
                diagnostics("watch map: ${ways.size} ways")
                synchronized(lock) {
                    val both = newest + ways
                    newest = ways
                    snapshot = Snapshot(snapshot.version + 1, both.values.toList())
                    fetchedRevision = view.revision
                    fetchedAtProgress = view.progressMeters
                    fetchedAhead = reach.aheadMeters
                    fetchedFast = view.isFast()
                    nextRetryAt = null
                }
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
                val kind = (error as? NativeOverpassException)?.statusCode ?: error.javaClass.simpleName
                diagnostics("watch map: mirror failed ($kind)")
                overpass.rotate()
            }
        }
        overpass.noteFailure(lastError)
        synchronized(lock) { nextRetryAt = clock().plus(overpass.failureBackoff()) }
    }

    private fun reach(view: NativeNavigationMapView): Reach = when (view.mode) {
        NativeRouteTransportMode.Walking, NativeRouteTransportMode.Transit ->
            Reach(2_000.0, 250, "$MAJOR|$STREETS|$PATHS")
        NativeRouteTransportMode.Cycling -> Reach(4_000.0, 350, "$MAJOR|$STREETS|$PATHS")
        // On a fast road the side streets of a whole valley are noise, and a heavy answer.
        NativeRouteTransportMode.Driving ->
            if (view.isFast()) Reach(15_000.0, 600, "$MAJOR|tertiary|unclassified")
            else Reach(5_000.0, 500, "$MAJOR|$STREETS")
    }

    private fun NativeNavigationMapView.isFast() =
        mode == NativeRouteTransportMode.Driving && speedKilometresPerHour > FAST_KMH

    private fun parse(elements: List<Map<String, Any?>>): Map<Long, WatchMapLine> {
        val ways = LinkedHashMap<Long, WatchMapLine>()
        for (element in elements) {
            if (ways.size >= MAX_WAYS) break
            val id = (element["id"] as? Number)?.toLong() ?: continue
            val highway = (element["tags"] as? Map<*, *>)?.get("highway") as? String ?: continue
            val points = (element["geometry"] as? List<*>).orEmpty().mapNotNull { raw ->
                val node = raw as? Map<*, *> ?: return@mapNotNull null
                val latitude = (node["lat"] as? Number)?.toDouble() ?: return@mapNotNull null
                val longitude = (node["lon"] as? Number)?.toDouble() ?: return@mapNotNull null
                GeoPoint(latitude, longitude).takeIf { latitude in -90.0..90.0 && longitude in -180.0..180.0 }
            }
            if (points.size >= 2) ways[id] = WatchMapLine(kind(highway.removeSuffix("_link")), points)
        }
        return ways
    }

    private fun kind(highway: String): WatchMapLineKind = when (highway) {
        in MAJOR_SET -> WatchMapLineKind.MajorRoad
        in PATH_SET -> WatchMapLineKind.Path
        else -> WatchMapLineKind.Street
    }

    private companion object {
        const val MAJOR = "motorway|trunk|primary|secondary"
        const val STREETS = "tertiary|unclassified|residential|living_street|pedestrian|road"
        const val PATHS = "service|footway|cycleway|path|track|steps|bridleway"
        val MAJOR_SET = MAJOR.split('|').toSet()
        val PATH_SET = PATHS.split('|').toSet()
        const val FAST_KMH = 80.0
        const val SLOW_KMH = 55.0
        const val REFETCH_FRACTION = 0.6
        const val MAX_WAYS = 6_000
        const val MAX_BYTES = 6L * 1024 * 1024
        /** A busy public server queues the question first; 33 s was measured. Nobody waits for it. */
        const val TIMEOUT_MILLIS = 45_000L
        val NO_CORRIDOR_WAIT: Duration = Duration.ofSeconds(30)
    }
}
