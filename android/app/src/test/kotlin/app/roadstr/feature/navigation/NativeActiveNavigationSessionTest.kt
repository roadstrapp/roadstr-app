package app.roadstr.feature.navigation

import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.network.RoutingParsedRoute
import app.roadstr.core.network.RoutingResponsePoint
import app.roadstr.core.network.RoutingResponseStep
import app.roadstr.core.network.RoutingSpeedLimitEntry
import app.roadstr.feature.map.NativeMapPoint
import app.roadstr.feature.map.NativeRouteCandidate
import app.roadstr.feature.map.NativeRouteOverlaySession
import app.roadstr.feature.route.NativeRouteTransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeActiveNavigationSessionTest {
    @Test
    fun `gps fixes advance committed geometry and live maneuver summary together`() {
        val route = route()
        val overlay = preparedOverlay(route, revision = 4)
        val hud = NativeNavigationHudSession()
        val session = NativeActiveNavigationSession(hud, overlay)

        assertTrue(session.startNavigation(4, route))
        assertEquals(NativeNavigationHudStatus.Active, hud.state.value.status)
        assertEquals(1, hud.state.value.current?.index)

        assertTrue(
            session.submitFix(
                sequence = 1,
                point = route.polyline[1].toMapPoint(),
                speedMetersPerSecond = 10.0,
                altitudeMeters = 240.0,
            ),
        )

        assertEquals(2, hud.state.value.current?.index)
        assertEquals(36, hud.state.value.speed)
        assertEquals(30, hud.state.value.speedLimit)
        assertTrue(hud.state.value.overSpeedLimit)
        assertTrue(session.state.value.progressMeters > 90.0)
        assertTrue(overlay.state.value.progressMeters > 90.0)

        val progress = session.state.value.progressMeters
        assertTrue(
            session.submitFix(
                sequence = 2,
                point = route.polyline.first().toMapPoint(),
                speedMetersPerSecond = 5.0,
                altitudeMeters = 230.0,
            ),
        )
        assertEquals(progress, session.state.value.progressMeters, 0.000001)
        assertEquals(progress, overlay.state.value.progressMeters, 0.000001)
    }

    @Test
    fun `voice state stale fixes and stop remain revision fenced`() {
        val route = route()
        val overlay = preparedOverlay(route, revision = 7)
        val hud = NativeNavigationHudSession()
        val session = NativeActiveNavigationSession(hud, overlay)

        assertTrue(session.startNavigation(7, route))
        assertTrue(session.toggleVoice(7))
        assertTrue(hud.state.value.voiceMuted)
        assertFalse(session.toggleVoice(6))
        assertTrue(
            session.submitFix(
                sequence = 3,
                point = route.polyline.first().toMapPoint(),
                speedMetersPerSecond = 0.0,
                altitudeMeters = 0.0,
            ),
        )
        assertFalse(
            session.submitFix(
                sequence = 3,
                point = route.polyline[1].toMapPoint(),
                speedMetersPerSecond = 0.0,
                altitudeMeters = 0.0,
            ),
        )
        assertFalse(session.stop(6))
        assertTrue(session.stop(7))
        assertFalse(session.state.value.active)
        assertEquals(NativeNavigationHudStatus.Hidden, hud.state.value.status)
        assertTrue(overlay.state.value.snapshot.activeRuns.isEmpty())
        assertFalse(session.stop(7))
    }

    @Test
    fun `arrival uses true destination distance and clears guidance atomically`() {
        val route = route()
        val overlay = preparedOverlay(route, revision = 11)
        val hud = NativeNavigationHudSession()
        val session = NativeActiveNavigationSession(hud, overlay)
        val destination = point(250.0).toMapPoint()

        assertTrue(session.startNavigation(11, route, destination))
        assertTrue(
            session.submitFix(
                sequence = 1,
                point = point(205.0).toMapPoint(),
                speedMetersPerSecond = 2.0,
                altitudeMeters = 0.0,
                accuracyMeters = 5.0,
            ),
        )
        assertTrue(session.state.value.active)
        assertFalse(session.state.value.arrived)

        assertTrue(
            session.submitFix(
                sequence = 2,
                point = point(325.0).toMapPoint(),
                speedMetersPerSecond = 2.0,
                altitudeMeters = 0.0,
                accuracyMeters = 5.0,
            ),
        )
        assertFalse(session.state.value.active)
        assertTrue(session.state.value.arrived)
        assertEquals(NativeNavigationHudStatus.Hidden, hud.state.value.status)
        assertTrue(overlay.state.value.snapshot.activeRuns.isEmpty())
        assertEquals(route.polyline.last().toMapPoint(), overlay.state.value.snapshot.destinationPoint)
        assertTrue(session.dismissArrival(11))
        assertFalse(session.state.value.arrived)
    }

    @Test
    fun `hard route deviation emits one bounded reroute and accepts its replacement`() {
        val route = route()
        val overlay = preparedOverlay(route, revision = 15)
        val hud = NativeNavigationHudSession()
        val session = NativeActiveNavigationSession(hud, overlay)
        val destination = point(1_000.0).toMapPoint()

        assertTrue(session.startNavigation(15, route, destination))
        assertTrue(
            session.submitFix(
                sequence = 1,
                point = NativeMapPoint(0.0, 70.0 / 111_320.0),
                speedMetersPerSecond = 10.0,
                altitudeMeters = 100.0,
                accuracyMeters = 5.0,
                headingDegrees = 725.0,
            ),
        )
        val request = requireNotNull(session.state.value.rerouteRequest)
        assertTrue(session.state.value.rerouting)
        assertEquals(36.0, request.speedKilometresPerHour, 0.000001)
        assertEquals(5.0, request.headingDegrees!!, 0.000001)
        assertFalse(session.failReroute(request.sequence + 1))

        assertTrue(session.completeReroute(request.sequence, route))
        assertEquals(16, session.state.value.revision)
        assertFalse(session.state.value.rerouting)
        assertEquals(NativeNavigationHudStatus.Active, hud.state.value.status)
        assertFalse(overlay.state.value.snapshot.activeRuns.isEmpty())
    }

    @Test
    fun `gps progress emits one far and one imminent voice cue per maneuver`() {
        val points = listOf(point(0.0), point(50.0), point(100.0), point(150.0), point(200.0))
        val route = RoutingParsedRoute(
            polyline = points,
            steps = listOf(
                step("Depart", "depart", points[0]),
                step("Turn right", "turn", points[2]),
                step("Arrive", "arrive", points[4]),
            ),
            totalDistanceM = 200.0,
            totalDurationS = 40.0,
            speedLimits = emptyList(),
        )
        val overlay = preparedOverlay(route, revision = 20)
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), overlay)
        assertTrue(session.startNavigation(20, route))

        assertTrue(
            session.submitFix(
                sequence = 1,
                point = points[0].toMapPoint(),
                speedMetersPerSecond = 10.0,
                altitudeMeters = 0.0,
            ),
        )
        val far = requireNotNull(session.state.value.voiceCue)
        assertEquals("Turn right", far.instruction)
        assertEquals(100, far.distanceMeters)

        assertTrue(
            session.submitFix(
                sequence = 2,
                point = points[1].toMapPoint(),
                speedMetersPerSecond = 10.0,
                altitudeMeters = 0.0,
            ),
        )
        val near = requireNotNull(session.state.value.voiceCue)
        assertTrue(near.sequence > far.sequence)
        assertEquals("Turn right", near.instruction)
        assertEquals(0, near.distanceMeters)

        assertTrue(
            session.submitFix(
                sequence = 3,
                point = points[1].toMapPoint(),
                speedMetersPerSecond = 10.0,
                altitudeMeters = 0.0,
            ),
        )
        assertEquals(near, session.state.value.voiceCue)
    }

    @Test
    fun `the arrive step is never announced as a manoeuvre`() {
        val points = listOf(point(0.0), point(100.0), point(200.0))
        val route = RoutingParsedRoute(
            polyline = points,
            steps = listOf(step("Depart", "depart", points[0]), step("Arrive", "arrive", points[2])),
            totalDistanceM = 200.0,
            totalDurationS = 40.0,
        )
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), preparedOverlay(route, revision = 30))
        assertTrue(session.startNavigation(30, route))
        session.submitFix(1, points[0].toMapPoint(), 10.0, 0.0)
        session.submitFix(2, points[1].toMapPoint(), 10.0, 0.0)
        assertNull(session.state.value.voiceCue)
    }

    @Test
    fun `an out-of-range speed limit is ignored instead of crashing`() {
        val route = route()
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), preparedOverlay(route, revision = 31))
        assertTrue(session.startNavigation(31, route))
        assertFalse(session.updateExternalSpeedLimit(31, 3))
        assertFalse(session.updateExternalSpeedLimit(31, 0))
        assertTrue(session.updateExternalSpeedLimit(31, 50))
    }

    @Test
    fun `stopping at the end of the route arrives at a destination set back from the road`() {
        // The POI is 25 m off the road; the tight last-step radius (10 m with good GPS) and
        // the "moving away" rule meant a driver parked there never arrived.
        val route = route()
        val destination = NativeMapPoint(point(200.0).latitude, 25.0 / 111_320.0)
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), preparedOverlay(route, revision = 32))
        assertTrue(session.startNavigation(32, route, destination))
        session.submitFix(1, point(150.0).toMapPoint(), 8.0, 0.0, accuracyMeters = 5.0)
        assertFalse(session.state.value.arrived)
        session.submitFix(2, point(200.0).toMapPoint(), 0.0, 0.0, accuracyMeters = 5.0)
        assertTrue(session.state.value.arrived)
    }

    private fun NativeActiveNavigationSession.startNavigation(
        revision: Long,
        route: RoutingParsedRoute,
        destination: NativeMapPoint = route.polyline.last().toMapPoint(),
    ) = start(
        revision = revision,
        route = route,
        destination = destination,
        mode = NativeRouteTransportMode.Driving,
        nowLabel = "Now",
    )

    private fun preparedOverlay(
        route: RoutingParsedRoute,
        revision: Long,
    ) = NativeRouteOverlaySession(0xFF71_58E2L).also { overlay ->
        assertTrue(
            overlay.submitAlternatives(
                revision = revision,
                candidates = listOf(
                    NativeRouteCandidate(
                        points = route.polyline.map { point -> point.toMapPoint() },
                        restricted = List(route.polyline.size) { false },
                    ),
                ),
                selectedIndex = 0,
            ),
        )
        assertTrue(overlay.commitSelectedAlternative(revision))
    }

    @Test
    fun `route local bearing follows the leg being driven on a route that doubles back`() {
        // North for 1 km, then back south along the same road: a point on the
        // shared road is equally close to both legs; the driver's progress
        // along the route has to pick the one actually being driven.
        val points = listOf(point(0.0), point(500.0), point(1_000.0), point(500.0), point(0.0))
        val route = RoutingParsedRoute(
            polyline = points,
            steps = listOf(
                step("Depart", "depart", points[0]),
                step("U-turn", "uturn", points[2]),
                step("Arrive", "arrive", points[4]),
            ),
            totalDistanceM = 2_000.0,
            totalDurationS = 200.0,
        )
        val overlay = preparedOverlay(route, revision = 11)
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), overlay)
        assertTrue(session.startNavigation(11, route))

        // Outbound at 250 m: heading north.
        session.submitFix(1, point(250.0).toMapPoint(), 10.0, 0.0)
        val outbound = session.routeLocalBearingAt(GeoPoint(250.0 / 111_320.0, 0.0))!!
        assertEquals(0.0, outbound.bearingDegrees, 1.0)

        // Past the turn, returning at 750 m: the same road, heading south.
        session.submitFix(2, point(1_000.0).toMapPoint(), 10.0, 0.0)
        session.submitFix(3, point(750.0).toMapPoint(), 10.0, 0.0)
        val inbound = session.routeLocalBearingAt(GeoPoint(750.0 / 111_320.0, 0.0))!!
        assertEquals(180.0, inbound.bearingDegrees, 1.0)
        assertTrue(inbound.distanceMeters < 2.0)
    }

    @Test
    fun `progress follows the car between distant vertices instead of jumping vertex to vertex`() {
        // A motorway polyline: vertices 3 km apart, so snapping to the nearest vertex moved
        // the grey trail and the exit countdown in 1.5 km jumps.
        val points = listOf(point(0.0), point(3_000.0), point(6_000.0))
        val route = RoutingParsedRoute(
            polyline = points,
            steps = listOf(
                step("Depart", "depart", points[0]),
                step("Exit", "turn", points[2]),
                step("Arrive", "arrive", points[2]),
            ),
            totalDistanceM = 6_000.0,
            totalDurationS = 360.0,
        )
        val overlay = preparedOverlay(route, revision = 21)
        val session = NativeActiveNavigationSession(NativeNavigationHudSession(), overlay)
        assertTrue(session.startNavigation(21, route))

        var sequence = 1L
        for (northMeters in listOf(300.0, 420.0, 1_234.0, 2_050.0)) {
            session.submitFix(sequence++, point(northMeters).toMapPoint(), 30.0, 0.0)
            assertEquals(northMeters, session.state.value.progressMeters, 2.0)
            assertEquals(northMeters, overlay.state.value.progressMeters, 2.0)
        }
    }

    private fun route(): RoutingParsedRoute {
        val points = listOf(point(0.0), point(100.0), point(200.0))
        return RoutingParsedRoute(
            polyline = points,
            steps = listOf(
                step("Depart", "depart", points[0]),
                step("Turn right", "turn", points[1]),
                step("Arrive", "arrive", points[2]),
            ),
            totalDistanceM = 200.0,
            totalDurationS = 40.0,
            speedLimits = listOf(
                RoutingSpeedLimitEntry(0.0, 50),
                RoutingSpeedLimitEntry(80.0, 30),
            ),
        )
    }

    private fun point(northMeters: Double) = RoutingResponsePoint(
        latitude = northMeters / 111_320.0,
        longitude = 0.0,
    )

    private fun step(
        instruction: String,
        direction: String,
        location: RoutingResponsePoint,
    ) = RoutingResponseStep(
        instruction = instruction,
        direction = direction,
        distanceM = 100.0,
        location = location,
    )

    private fun RoutingResponsePoint.toMapPoint() = NativeMapPoint(latitude, longitude)
}
