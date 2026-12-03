package app.roadstr.service.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * AOSP-only LocationManager source. It deliberately never asks for a fused
 * provider or a Google Play Services dependency; permission prompting remains
 * the responsibility of the lifecycle/UI owner.
 */
class AndroidLocationManagerSource(
    context: Context,
    private val looper: Looper = Looper.getMainLooper(),
    initialMinTimeMillis: Long = 1_000L,
    private val minDistanceMeters: Float = 0f,
) : NativeLocationSource {
    private val locationManager =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val callbackHandler = Handler(looper)
    private val callbackExecutor = Executor { runnable -> callbackHandler.post(runnable) }
    private var listener: LocationListener? = null
    private var initialFixSignal: CancellationSignal? = null
    private var minTimeMillis: Long = initialMinTimeMillis

    init {
        require(initialMinTimeMillis in 250L..60_000L) { "Invalid initial location interval" }
    }

    override suspend fun isLocationEnabled(): Boolean = try {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        // Some location-less Android builds do not register the GPS provider.
        false
    }

    /**
     * Asks the platform GNSS engine to refresh its predicted-orbit data
     * (PSDS/XTRA) and NTP time via pure AOSP [LocationManager.sendExtraCommand].
     *
     * Deliberately not a Google dependency: the platform fetches from whatever
     * `/etc/gps.conf` configures (chipset vendor or the ROM's own proxy, such
     * as GrapheneOS's PSDS proxy), and silently no-ops when offline or ignored.
     * Runs on a background daemon thread so IPC never delays listener startup.
     */
    override fun primeAssistance() {
        val now = SystemClock.elapsedRealtime()
        val cooldown = if (liveFixSeen.get()) {
            PRIME_COOLDOWN_AFTER_FIX_MILLIS
        } else {
            PRIME_COOLDOWN_COLD_MILLIS
        }
        val previous = lastPrimeAttemptMillis.get()
        if (previous != NEVER_PRIMED && now - previous < cooldown) return
        if (!lastPrimeAttemptMillis.compareAndSet(previous, now)) return
        assistanceExecutor.execute {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val psdsAccepted = sendExtraCommandSafe("force_psds_injection")
                if (!psdsAccepted) {
                    // Some Android 11+ vendor HALs still recognize only the legacy XTRA name.
                    sendExtraCommandSafe("force_xtra_injection")
                }
                sendExtraCommandSafe("force_time_injection")
            } else {
                sendExtraCommandSafe("force_xtra_injection")
                sendExtraCommandSafe("force_time_injection")
            }
        }
    }

    override suspend fun start(onLocation: (NativeRawLocation) -> Unit): Boolean {
        if (listener != null) return true
        if (!isLocationEnabled()) return false

        val newListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                liveFixSeen.set(true)
                cancelInitialFixRequest()
                onLocation(location.toNativeRawLocation())
            }

            // These three only gained default bodies in API 30. On Android
            // 7-10 the platform calls them as abstract methods, so a listener
            // that omits them can fail with AbstractMethodError.
            @Deprecated("Called only below API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            // The registration deliberately survives the provider being
            // switched off: LocationManager resumes delivery when it comes
            // back. Forgetting the listener here without removeUpdates left
            // the registration orphaned, so a watchdog restart added a second
            // one and stop() could never remove the first — GPS stayed on
            // after the host stopped.
            override fun onProviderDisabled(provider: String) = Unit
        }
        return try {
            registerLocationUpdates(newListener, minTimeMillis)
            listener = newListener
            requestInitialFreshFix(onLocation)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    override suspend fun stop() {
        cancelInitialFixRequest()
        val activeListener = listener ?: return
        listener = null
        try {
            locationManager.removeUpdates(activeListener)
        } catch (_: SecurityException) {
            // Permission may have been revoked while navigation was stopping.
        }
    }

    override suspend fun updateIntervalMillis(intervalMillis: Long): Boolean {
        require(intervalMillis in 250L..60_000L) { "Invalid location interval" }
        if (intervalMillis == minTimeMillis) return true
        val activeListener = listener
        if (activeListener == null) {
            minTimeMillis = intervalMillis
            return true
        }
        val previous = minTimeMillis
        return try {
            locationManager.removeUpdates(activeListener)
            registerLocationUpdates(activeListener, intervalMillis)
            minTimeMillis = intervalMillis
            true
        } catch (_: SecurityException) {
            if (!restoreListener(activeListener, previous)) listener = null
            false
        } catch (_: IllegalArgumentException) {
            // A listener that could not be put back is no registration at all: forget it so
            // the next start() registers again instead of reporting success with nothing behind it.
            if (!restoreListener(activeListener, previous)) listener = null
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates(activeListener: LocationListener, intervalMillis: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Explicit high-accuracy, zero-batching request so the GNSS HAL
            // delivers the very first fix immediately without coalescing.
            val request = LocationRequest.Builder(intervalMillis)
                .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                .setMinUpdateIntervalMillis(0L)
                .setMaxUpdateDelayMillis(0L)
                .setMinUpdateDistanceMeters(minDistanceMeters)
                .build()
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                request,
                callbackExecutor,
                activeListener,
            )
        } else {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                intervalMillis,
                minDistanceMeters,
                activeListener,
                looper,
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestInitialFreshFix(onLocation: (NativeRawLocation) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        cancelInitialFixRequest()
        val signal = CancellationSignal()
        initialFixSignal = signal
        runCatching {
            locationManager.getCurrentLocation(
                LocationManager.GPS_PROVIDER,
                signal,
                callbackExecutor,
            ) { location ->
                if (initialFixSignal !== signal || listener == null) return@getCurrentLocation
                initialFixSignal = null
                if (location == null) return@getCurrentLocation
                val ageNanos = SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos
                if (ageNanos in 0L..MAX_INITIAL_FIX_AGE_NANOS) {
                    liveFixSeen.set(true)
                    onLocation(location.toNativeRawLocation())
                }
            }
        }
    }

    private fun cancelInitialFixRequest() {
        val signal = initialFixSignal ?: return
        initialFixSignal = null
        runCatching { signal.cancel() }
    }

    private fun sendExtraCommandSafe(command: String): Boolean = runCatching {
        locationManager.sendExtraCommand(LocationManager.GPS_PROVIDER, command, null)
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun restoreListener(activeListener: LocationListener, intervalMillis: Long): Boolean =
        runCatching {
            registerLocationUpdates(activeListener, intervalMillis)
        }.isSuccess

    override suspend fun lastKnown(): NativeRawLocation? {
        // No GPS-only gate here: in network-only or battery-saving mode the GPS provider is
        // off while the network one holds a fresh fix, and getProviders(true) already lists
        // only enabled providers.
        // Every enabled provider, not only GPS: on a cold start the satellite
        // provider has nothing cached, while the network or passive one often
        // holds a recent fix. Starting from nothing left the cursor and the
        // camera without a position until the first satellite fix.
        val providers = try {
            locationManager.getProviders(true)
        } catch (_: SecurityException) {
            return null
        }
        var best: NativeRawLocation? = null
        for (provider in providers) {
            val candidate = try {
                locationManager.getLastKnownLocation(provider)?.toNativeRawLocation()
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } ?: continue
            if (NativeLocationPolicy.isBetterCachedFix(candidate, best)) best = candidate
        }
        return best
    }

    private fun Location.toNativeRawLocation(): NativeRawLocation = NativeRawLocation(
        latitude = latitude,
        longitude = longitude,
        // A fix without accuracy or speed reports 0.0 for them, which reads as "perfect"
        // and "standing still". NaN makes the policy treat them as unknown.
        speedMetersPerSecond = if (hasSpeed()) speed.toDouble() else Double.NaN,
        accuracyMeters = if (hasAccuracy()) accuracy.toDouble() else Double.NaN,
        // hasBearing/hasAltitude exist since API 1; only the *Accuracy variants
        // need API 26. Gating these on O dropped the provider course on the
        // Android 7 devices this app still supports.
        bearingDegrees = if (hasBearing()) bearing.toDouble() else -1.0,
        altitudeMeters = if (hasAltitude()) altitude else 0.0,
        timestampMillis = time,
        provider = provider,
    )

    private companion object {
        const val NEVER_PRIMED = Long.MIN_VALUE
        const val PRIME_COOLDOWN_COLD_MILLIS = 30_000L
        const val PRIME_COOLDOWN_AFTER_FIX_MILLIS = 30 * 60_000L
        const val MAX_INITIAL_FIX_AGE_NANOS = 10_000_000_000L
        val lastPrimeAttemptMillis = AtomicLong(NEVER_PRIMED)
        val liveFixSeen = AtomicBoolean(false)
        val assistanceExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "roadstr-gnss-assist").apply { isDaemon = true }
        }
    }
}
