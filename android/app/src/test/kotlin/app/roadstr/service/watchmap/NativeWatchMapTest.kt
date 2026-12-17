package app.roadstr.service.watchmap

import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.network.SearchProviderRequest
import app.roadstr.core.watchmap.WatchMapLineKind
import app.roadstr.feature.navigation.NativeNavigationMapView
import app.roadstr.feature.route.NativeRouteTransportMode
import app.roadstr.service.network.NativeHttpRequestLimits
import app.roadstr.service.network.NativeHttpResponse
import app.roadstr.service.network.NativeSearchHttpTransport
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeWatchMapTest {
    private var now = Instant.parse("2026-12-17T20:00:00Z")
    private val queries = mutableListOf<String>()
    private var status = 200
    private var body = """{"elements":[
        {"type":"way","id":1,"tags":{"highway":"primary_link"},"geometry":[{"lat":45.0,"lon":9.0},{"lat":45.001,"lon":9.0}]},
        {"type":"way","id":2,"tags":{"highway":"footway"},"geometry":[{"lat":45.0,"lon":9.0},null,{"lat":45.0,"lon":9.001}]},
        {"type":"way","id":3,"tags":{"highway":"residential"},"geometry":[{"lat":45.0,"lon":9.0}]},
        {"type":"way","id":4,"geometry":[{"lat":45.0,"lon":9.0},{"lat":45.001,"lon":9.0}]}]}"""
    private val roads = NativeWatchMapRoads(
        transport = object : NativeSearchHttpTransport {
            override suspend fun execute(request: SearchProviderRequest, limits: NativeHttpRequestLimits): NativeHttpResponse {
                queries += java.net.URLDecoder.decode(request.body.orEmpty().removePrefix("data="), "UTF-8")
                return NativeHttpResponse(status, "", emptyMap(), body.toByteArray())
            }
        },
        clock = { now },
    )

    /** Ten kilometres due north, a vertex every 100 m or so. */
    private val route = (0..100).map { GeoPoint(45.0 + it * 0.0009, 9.0) }

    private fun view(
        progress: Double = 0.0,
        revision: Long = 1,
        mode: NativeRouteTransportMode = NativeRouteTransportMode.Walking,
        speed: Double = 5.0,
    ) = NativeNavigationMapView(
        revision = revision, mode = mode, points = route, routePointIndex = (progress / 100).toInt(),
        position = GeoPoint(45.0 + progress / 111_320.0, 9.0), headingDegrees = 0.0, speedKilometresPerHour = speed,
        progressMeters = progress, remainingMeters = 10_000.0 - progress, remainingSeconds = 600.0, maneuverMeters = 50.0,
    )

    @Test
    fun `streets come in one query for a long stretch, and again only near its end`() = runBlocking {
        roads.update(view())
        assertEquals(1, queries.size)
        assertTrue(queries[0].contains("way[highway~") && queries[0].contains("(around:250,"))
        assertEquals(listOf(WatchMapLineKind.MajorRoad, WatchMapLineKind.Path), roads.current().lines.map { it.kind })

        assertFalse(roads.isDue(view(progress = 1_000.0)))
        assertTrue(roads.isDue(view(progress = 1_300.0)))
        assertTrue("a new route", roads.isDue(view(progress = 10.0, revision = 2)))
    }

    @Test
    fun `a refusing server is left alone for a while and the old streets stay`() = runBlocking {
        roads.update(view())
        status = 429
        roads.update(view(progress = 1_300.0))
        assertEquals(2, roads.current().lines.size)
        val asked = queries.size
        roads.update(view(progress = 1_310.0))
        assertEquals(asked, queries.size)
        now = now.plus(Duration.ofMinutes(6))
        assertTrue(roads.isDue(view(progress = 1_310.0)))
    }

    @Test
    fun `an error page sent as a good answer is not an empty town`() = runBlocking {
        body = "<?xml version=\"1.0\"?><html><body>runtime error: open64: 2 No such file or directory</body></html>"
        roads.update(view())
        assertTrue("every mirror is tried", queries.size > 1)
        assertEquals(0, roads.current().version)
        assertFalse("then a pause", roads.isDue(view()))
    }

    @Test
    fun `leaving the motorway asks for the side streets`() = runBlocking {
        roads.update(view(mode = NativeRouteTransportMode.Driving, speed = 120.0))
        assertFalse(queries.last().contains("residential"))
        assertFalse(roads.isDue(view(progress = 500.0, mode = NativeRouteTransportMode.Driving, speed = 70.0)))
        val slow = view(progress = 500.0, mode = NativeRouteTransportMode.Driving, speed = 40.0)
        assertTrue(roads.isDue(slow))
        roads.update(slow)
        assertTrue(queries.last().contains("residential"))
    }

    @Test
    fun `a scene is sent once, and again only when it no longer fits`() {
        val source = NativeWatchMapSource()
        val none = NativeWatchMapRoads.Snapshot()
        val first = source.answer(view(), none, heldScene = -1)
        assertNotNull(first.scene)
        val second = source.answer(view(progress = 100.0), none, first.sceneId)
        assertEquals(first.sceneId, second.sceneId)
        assertNull(second.scene)
        assertNotNull("the watch lost it", source.answer(view(progress = 100.0), none, -1).scene)

        val moved = source.answer(view(progress = 120.0), none, first.sceneId)
        assertNotNull("too far from the centre", moved.scene)
        val rerouted = source.answer(view(progress = 120.0, revision = 2), none, moved.sceneId)
        assertNotNull("another route", rerouted.scene)
        val streets = source.answer(view(progress = 120.0, revision = 2), NativeWatchMapRoads.Snapshot(1), rerouted.sceneId)
        assertNotNull("the streets came", streets.scene)
    }
}
