package app.roadstr.feature.home

import app.roadstr.feature.map.NativeMapPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class NativeMyLocationTest {
    private val now = 100_000L

    @Test
    fun `only a live recent fix is a position to start from`() {
        assertEquals(NativeMyLocationReadiness.Ready, readiness(active(receivedAt = now)))
        assertEquals(
            NativeMyLocationReadiness.Ready,
            readiness(active(receivedAt = now - NativeMyLocationPolicy.MAX_FIX_AGE_MILLIS)),
        )
        assertEquals(
            NativeMyLocationReadiness.Fixing,
            readiness(active(receivedAt = now - NativeMyLocationPolicy.MAX_FIX_AGE_MILLIS - 1)),
        )
    }

    @Test
    fun `the position Android remembered is still a fix in progress`() {
        assertEquals(NativeMyLocationReadiness.Fixing, readiness(active(receivedAt = now, cached = true)))
    }

    @Test
    fun `each blocked phase says what is in the way`() {
        val expected = mapOf(
            NativeShellGpsPhase.Disabled to NativeMyLocationReadiness.GpsOff,
            NativeShellGpsPhase.ProviderDisabled to NativeMyLocationReadiness.GpsOff,
            NativeShellGpsPhase.PermissionRequired to NativeMyLocationReadiness.PermissionMissing,
            NativeShellGpsPhase.PermissionDenied to NativeMyLocationReadiness.PermissionMissing,
            NativeShellGpsPhase.Starting to NativeMyLocationReadiness.Fixing,
            NativeShellGpsPhase.WaitingForFix to NativeMyLocationReadiness.Fixing,
            NativeShellGpsPhase.Paused to NativeMyLocationReadiness.Fixing,
            NativeShellGpsPhase.Failed to NativeMyLocationReadiness.Fixing,
        )

        expected.forEach { (phase, readiness) ->
            assertEquals(phase.name, readiness, readiness(NativeShellGpsSnapshot(phase)))
        }
    }

    @Test
    fun `a recheck reports a GPS switched off under a running feed`() {
        listOf(NativeShellGpsPhase.Active, NativeShellGpsPhase.WaitingForFix, NativeShellGpsPhase.Starting)
            .forEach { phase ->
                assertEquals(NativeGpsRecheck.ReportProviderDisabled, decide(phase, enabled = false))
                assertEquals(NativeGpsRecheck.Keep, decide(phase))
            }
        assertEquals(NativeGpsRecheck.Keep, decide(NativeShellGpsPhase.ProviderDisabled, enabled = false))
    }

    @Test
    fun `a recheck restarts the feed once what blocked it is gone`() {
        listOf(
            NativeShellGpsPhase.ProviderDisabled,
            NativeShellGpsPhase.PermissionRequired,
            NativeShellGpsPhase.PermissionDenied,
            NativeShellGpsPhase.Paused,
            NativeShellGpsPhase.Failed,
        ).forEach { phase -> assertEquals(phase.name, NativeGpsRecheck.Restart, decide(phase)) }
    }

    @Test
    fun `a missing permission is not asked for again on every recheck`() {
        assertEquals(NativeGpsRecheck.Keep, decide(NativeShellGpsPhase.PermissionRequired, permitted = false))
        assertEquals(NativeGpsRecheck.Keep, decide(NativeShellGpsPhase.PermissionDenied, permitted = false))
        assertEquals(NativeGpsRecheck.Restart, decide(NativeShellGpsPhase.Active, permitted = false))
    }

    private fun readiness(snapshot: NativeShellGpsSnapshot) = NativeMyLocationPolicy.readiness(snapshot, now)

    private fun decide(
        phase: NativeShellGpsPhase,
        permitted: Boolean = true,
        enabled: Boolean = true,
    ) = NativeGpsRecheckPolicy.decide(phase, permitted, enabled)

    private fun active(receivedAt: Long, cached: Boolean = false) = NativeShellGpsSnapshot(
        NativeShellGpsPhase.Active,
        NativeShellGpsFix(
            sequence = 1L,
            point = NativeMapPoint(45.0, 9.0),
            speedMetersPerSecond = 0.0,
            accuracyMeters = 5.0,
            headingDegrees = null,
            altitudeMeters = 0.0,
            receivedAtElapsedRealtimeMillis = receivedAt,
            cached = cached,
        ),
    )
}
