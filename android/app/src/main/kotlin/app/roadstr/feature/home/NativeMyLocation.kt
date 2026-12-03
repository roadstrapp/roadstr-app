package app.roadstr.feature.home

/** What stands between a tap on “My location” and a position a route can start from. */
enum class NativeMyLocationReadiness { Ready, Fixing, GpsOff, PermissionMissing }

object NativeMyLocationPolicy {
    /**
     * A fix older than this no longer says where the driver is. Outside
     * navigation the feed asks for one a second, so this is a lost signal, not
     * a slow one.
     */
    const val MAX_FIX_AGE_MILLIS = 30_000L

    fun readiness(
        snapshot: NativeShellGpsSnapshot,
        nowElapsedRealtimeMillis: Long,
    ): NativeMyLocationReadiness = when (snapshot.phase) {
        NativeShellGpsPhase.PermissionRequired,
        NativeShellGpsPhase.PermissionDenied,
        -> NativeMyLocationReadiness.PermissionMissing
        NativeShellGpsPhase.Disabled,
        NativeShellGpsPhase.ProviderDisabled,
        -> NativeMyLocationReadiness.GpsOff
        NativeShellGpsPhase.Starting,
        NativeShellGpsPhase.WaitingForFix,
        NativeShellGpsPhase.Paused,
        NativeShellGpsPhase.Failed,
        -> NativeMyLocationReadiness.Fixing
        NativeShellGpsPhase.Active -> {
            val fix = requireNotNull(snapshot.fix)
            // The position Android remembered from earlier is good enough to draw
            // the map around, not to start a route from: it may be another town.
            val live = !fix.cached &&
                nowElapsedRealtimeMillis - fix.receivedAtElapsedRealtimeMillis <= MAX_FIX_AGE_MILLIS
            if (live) NativeMyLocationReadiness.Ready else NativeMyLocationReadiness.Fixing
        }
    }
}

/** What re-reading the permission and the device's location switch asks of the GPS owner. */
enum class NativeGpsRecheck { Keep, Restart, ReportProviderDisabled }

object NativeGpsRecheckPolicy {
    fun decide(
        phase: NativeShellGpsPhase,
        permitted: Boolean,
        providerEnabled: Boolean,
    ): NativeGpsRecheck = when {
        !permitted ->
            if (
                phase == NativeShellGpsPhase.PermissionRequired ||
                phase == NativeShellGpsPhase.PermissionDenied
            ) {
                NativeGpsRecheck.Keep
            } else {
                NativeGpsRecheck.Restart
            }
        !providerEnabled ->
            if (phase == NativeShellGpsPhase.ProviderDisabled) {
                NativeGpsRecheck.Keep
            } else {
                NativeGpsRecheck.ReportProviderDisabled
            }
        phase == NativeShellGpsPhase.Starting ||
            phase == NativeShellGpsPhase.WaitingForFix ||
            phase == NativeShellGpsPhase.Active -> NativeGpsRecheck.Keep
        // Permission granted or GPS switched back on since the feed gave up.
        else -> NativeGpsRecheck.Restart
    }
}
