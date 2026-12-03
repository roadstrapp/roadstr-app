package app.roadstr.roadtest

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.roadstr.feature.home.NativeGpsRecheck
import app.roadstr.feature.home.NativeGpsRecheckPolicy
import app.roadstr.feature.home.NativeShellGpsFix
import app.roadstr.feature.home.NativeShellGpsPhase
import app.roadstr.feature.home.NativeShellGpsSnapshot
import app.roadstr.feature.map.NativeMapPoint
import app.roadstr.service.location.AndroidLocationManagerSource
import app.roadstr.service.location.NativeLocationFix
import app.roadstr.service.location.NativeLocationService
import app.roadstr.service.location.NativeLocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owner of the GPS feed for the Kotlin app.
 *
 * Permission prompting stays in the Activity, while this class owns one AOSP
 * listener and publishes value-only snapshots. It never logs or persists
 * coordinates and stops callbacks whenever the host is not visible, except
 * while a trip is under way: [holdForNavigation] keeps the listener running
 * (the foreground service keeps the process alive) so guidance continues with
 * the screen off or another app in front.
 */
internal class NativeRoadTestLocationController(
    context: Context,
    private val source: NativeLocationSource = AndroidLocationManagerSource(context),
    private val hasLocationPermission: () -> Boolean = {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
    },
    private val elapsedRealtimeMillis: () -> Long = SystemClock::elapsedRealtime,
    private val stopGraceMillis: Long = STOP_GRACE_MILLIS,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(
        NativeShellGpsSnapshot(NativeShellGpsPhase.PermissionRequired),
    )
    private val service = NativeLocationService(
        source = source,
        onFix = { publishFix(it) },
        scope = scope,
    )
    // True while the feed is wanted: the host is visible, or a trip holds it.
    private var hostStarted = false
    private var visible = false
    private var held = false
    private var permissionDenied = false
    private var generation = 0L
    private var nextFixSequence = 0L
    private var requestedIntervalMillis = 1_000L
    private var pendingStopJob: Job? = null

    val state: StateFlow<NativeShellGpsSnapshot> = mutableState.asStateFlow()

    fun onHostStart() {
        visible = true
        refresh()
    }

    fun onHostStop() {
        visible = false
        refresh()
    }

    /** Keeps the feed running while a trip lasts, whatever the host's visibility; releases it afterwards. */
    fun holdForNavigation(hold: Boolean) {
        held = hold
        refresh()
    }

    // The feed is started or stopped only when "wanted" changes: a stop and start of the screen during a
    // trip leaves the running listener alone, and a brief stop (rotation, quick settings, switching
    // back quickly) keeps the GNSS receiver warm for a few seconds instead of forcing a cold re-lock.
    private fun refresh() {
        val wanted = visible || held
        if (wanted) {
            pendingStopJob?.cancel()
            pendingStopJob = null
            if (hostStarted) return
            hostStarted = true
            val requestedGeneration = ++generation
            scope.launch { start(requestedGeneration) }
        } else {
            if (!hostStarted) return
            if (stopGraceMillis <= 0L) {
                stopFeed()
                return
            }
            if (pendingStopJob?.isActive == true) return
            pendingStopJob = scope.launch {
                delay(stopGraceMillis)
                if (!visible && !held && hostStarted) stopFeed()
            }
        }
    }

    private fun stopFeed() {
        hostStarted = false
        val stoppedGeneration = ++generation
        scope.launch {
            service.stop()
            if (stoppedGeneration != generation) return@launch
            val current = mutableState.value
            if (
                current.phase == NativeShellGpsPhase.Starting ||
                current.phase == NativeShellGpsPhase.WaitingForFix ||
                current.phase == NativeShellGpsPhase.Active
            ) {
                mutableState.value = current.copy(phase = NativeShellGpsPhase.Paused)
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        permissionDenied = !granted
        if (!granted) {
            mutableState.value = NativeShellGpsSnapshot(NativeShellGpsPhase.PermissionDenied)
            return
        }
        if (hostStarted) retry()
    }

    fun retry() {
        if (!hostStarted) return
        val requestedGeneration = ++generation
        scope.launch { start(requestedGeneration) }
    }

    /**
     * Re-reads the permission and the device's location switch. The running
     * listener reports neither, so a GPS turned off (or back on) from the quick
     * settings would otherwise go unnoticed. Publishes only what changed.
     */
    fun recheck() {
        if (!hostStarted) return
        scope.launch {
            if (!hostStarted) return@launch
            val permitted = hasLocationPermission()
            val enabled = permitted && source.isLocationEnabled()
            when (NativeGpsRecheckPolicy.decide(mutableState.value.phase, permitted, enabled)) {
                NativeGpsRecheck.Keep -> Unit
                NativeGpsRecheck.Restart -> retry()
                NativeGpsRecheck.ReportProviderDisabled -> mutableState.value =
                    NativeShellGpsSnapshot(NativeShellGpsPhase.ProviderDisabled)
            }
        }
    }

    /** Safe to call repeatedly; the active AOSP listener is reconfigured only when the value changes. */
    fun setUpdateIntervalMillis(intervalMillis: Long) {
        require(intervalMillis in 250L..60_000L) { "Invalid location interval" }
        if (intervalMillis == requestedIntervalMillis) return
        requestedIntervalMillis = intervalMillis
        scope.launch { service.updateIntervalMillis(intervalMillis) }
    }

    fun close() {
        pendingStopJob?.cancel()
        pendingStopJob = null
        hostStarted = false
        ++generation
        scope.launch {
            service.dispose()
            scope.cancel()
        }
    }

    private suspend fun start(requestedGeneration: Long) {
        if (!hostStarted || requestedGeneration != generation) return
        if (!hasLocationPermission()) {
            mutableState.value = NativeShellGpsSnapshot(
                if (permissionDenied) {
                    NativeShellGpsPhase.PermissionDenied
                } else {
                    NativeShellGpsPhase.PermissionRequired
                },
            )
            return
        }

        if (!source.isLocationEnabled()) {
            mutableState.value = NativeShellGpsSnapshot(NativeShellGpsPhase.ProviderDisabled)
            return
        }

        // Already acquiring or active: do not clobber live state with a cached seed; just
        // nudge GNSS assistance data in case a cold start is still searching for satellites.
        if (service.isRunning) {
            service.primeAssistance()
            val phase = mutableState.value.phase
            if (phase != NativeShellGpsPhase.WaitingForFix && phase != NativeShellGpsPhase.Active) {
                val seed = service.lastKnown()
                if (seed == null) {
                    mutableState.value = NativeShellGpsSnapshot(NativeShellGpsPhase.WaitingForFix)
                } else {
                    publishFix(seed, cached = true)
                }
            }
            return
        }

        mutableState.value = mutableState.value.copy(phase = NativeShellGpsPhase.Starting)
        val seed = service.lastKnown()
        if (seed == null) {
            mutableState.value = NativeShellGpsSnapshot(NativeShellGpsPhase.WaitingForFix)
        } else {
            publishFix(seed, cached = true)
        }
        val started = service.start()
        if (!hostStarted || requestedGeneration != generation) {
            service.stop()
            return
        }
        if (!started) {
            mutableState.value = NativeShellGpsSnapshot(
                if (source.isLocationEnabled()) {
                    NativeShellGpsPhase.Failed
                } else {
                    NativeShellGpsPhase.ProviderDisabled
                },
            )
        }
    }

    private fun publishFix(fix: NativeLocationFix, cached: Boolean = false) {
        if (!hostStarted) return
        val accuracy = fix.accuracyMeters.takeIf { it.isFinite() && it >= 0.0 }
            ?: UNKNOWN_ACCURACY_METERS
        mutableState.value = NativeShellGpsSnapshot(
            phase = NativeShellGpsPhase.Active,
            fix = NativeShellGpsFix(
                sequence = nextFixSequence++,
                point = NativeMapPoint(fix.latitude, fix.longitude),
                speedMetersPerSecond = fix.speedKilometresPerHour / 3.6,
                accuracyMeters = accuracy,
                headingDegrees = fix.headingDegrees,
                altitudeMeters = fix.altitudeMeters,
                receivedAtElapsedRealtimeMillis = elapsedRealtimeMillis(),
                cached = cached,
            ),
        )
    }

    private companion object {
        const val UNKNOWN_ACCURACY_METERS = 9_999.0
        const val STOP_GRACE_MILLIS = 5_000L
    }
}
