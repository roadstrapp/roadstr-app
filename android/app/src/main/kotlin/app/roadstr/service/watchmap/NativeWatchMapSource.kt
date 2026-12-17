package app.roadstr.service.watchmap

import app.roadstr.core.geo.GeoMath
import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.watchmap.WatchMapCodec
import app.roadstr.core.watchmap.WatchMapLine
import app.roadstr.feature.navigation.NativeNavigationMapView
import app.roadstr.feature.route.NativeRouteTransportMode
import kotlin.math.max
import kotlin.math.min

/**
 * Answers "what does the watch show now?": the position every time, the scene only when the one the
 * watch holds no longer covers it.
 */
class NativeWatchMapSource {
    class Answer(val sceneId: Int, val scene: ByteArray?, val position: ByteArray)

    private class Scene(
        val id: Int,
        val anchor: GeoPoint,
        val viewMeters: Int,
        val mode: NativeRouteTransportMode,
        val revision: Long,
        val roadsVersion: Int,
        val bytes: ByteArray,
    )

    private var scene: Scene? = null

    // Not from 1: after a restart of the app the watch may still hold the last trip's scene.
    private var nextId = (System.nanoTime() ushr 20).toInt() and 0xFFFF

    /** [heldScene] is the scene the watch says it has, or -1. */
    @Synchronized
    fun answer(view: NativeNavigationMapView, roads: NativeWatchMapRoads.Snapshot, heldScene: Int): Answer {
        val held = scene?.takeIf { covers(it, view, roads) } ?: build(view, roads).also { scene = it }
        return Answer(
            sceneId = held.id,
            scene = held.bytes.takeIf { held.id != heldScene },
            position = WatchMapCodec.position(
                sceneId = held.id,
                anchor = held.anchor,
                point = view.position,
                headingDegrees = view.headingDegrees,
                remainingMeters = view.remainingMeters,
                remainingSeconds = view.remainingSeconds,
                maneuverMeters = view.maneuverMeters,
            ),
        )
    }

    private fun covers(scene: Scene, view: NativeNavigationMapView, roads: NativeWatchMapRoads.Snapshot) =
        scene.revision == view.revision && scene.mode == view.mode && scene.roadsVersion == roads.version &&
            GeoMath.distanceMeters(scene.anchor, view.position) < scene.viewMeters * MAX_DRIFT

    private fun build(view: NativeNavigationMapView, roads: NativeWatchMapRoads.Snapshot): Scene {
        val viewMeters = viewMeters(view)
        val id = nextId
        nextId = (nextId + 1) and 0xFFFF
        val from = max(0, view.routePointIndex - ROUTE_POINTS_BEHIND)
        val to = min(view.points.size, view.routePointIndex + ROUTE_POINTS_AHEAD)
        return Scene(
            id = id,
            anchor = view.position,
            viewMeters = viewMeters,
            mode = view.mode,
            revision = view.revision,
            roadsVersion = roads.version,
            bytes = WatchMapCodec.scene(id, view.position, viewMeters, view.points.subList(from, to), nearby(roads.lines, view.position, viewMeters)),
        )
    }

    /** A cheap first cut, so the codec does not project thousands of far streets. */
    private fun nearby(lines: List<WatchMapLine>, centre: GeoPoint, viewMeters: Int): List<WatchMapLine> {
        val padLat = viewMeters / GeoMath.metresPerDegree
        val padLon = padLat / max(0.1, kotlin.math.cos(Math.toRadians(centre.latitude)))
        return lines.filter { line ->
            line.points.minOf { it.latitude } <= centre.latitude + padLat &&
                line.points.maxOf { it.latitude } >= centre.latitude - padLat &&
                line.points.minOf { it.longitude } <= centre.longitude + padLon &&
                line.points.maxOf { it.longitude } >= centre.longitude - padLon
        }
    }

    /** Metres across the watch's screen. Chosen when a scene is built, so the scale never flickers. */
    private fun viewMeters(view: NativeNavigationMapView): Int = when (view.mode) {
        NativeRouteTransportMode.Walking, NativeRouteTransportMode.Transit -> 320
        NativeRouteTransportMode.Cycling -> 500
        NativeRouteTransportMode.Driving -> when {
            view.speedKilometresPerHour < 45.0 -> 600
            view.speedKilometresPerHour < 85.0 -> 1_000
            else -> 1_600
        }
    }

    private companion object {
        /** The scene reaches one view width each way; the screen shows at most 0.62 of it from the cursor. */
        const val MAX_DRIFT = 0.35
        const val ROUTE_POINTS_BEHIND = 40
        const val ROUTE_POINTS_AHEAD = 3_000
    }
}
