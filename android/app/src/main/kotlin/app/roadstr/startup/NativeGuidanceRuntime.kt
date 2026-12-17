package app.roadstr.startup

import android.content.Context
import androidx.core.content.ContextCompat
import app.roadstr.feature.navigation.NativeNavigationPlatform
import app.roadstr.roadtest.NativeLiveStoreNames
import app.roadstr.roadtest.NativeNavigationRuntime
import app.roadstr.service.navigation.NativeNavigationForegroundService
import app.roadstr.service.notifications.NativeNavigationNotificationCommand
import app.roadstr.service.notifications.NativeNavigationNotificationDispatcher

/**
 * What keeps a trip going with the screen off: the foreground service that holds the process (and shows
 * "GPS active"), and the notification that says what the next manoeuvre is. Both already existed for the
 * Flutter app; the Kotlin app asks for them when a trip starts and lets go when it ends.
 */
internal class NativeGuidancePlatform(context: Context) : NativeNavigationPlatform {
    private val appContext = context.applicationContext

    override fun guidanceStarted() {
        // Without location permission the service could not call startForeground, and a service
        // started with startForegroundService that stops first takes the app down with it. The
        // trip then simply runs while the screen is on, as for any other refused start.
        val granted = listOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ).any { ContextCompat.checkSelfPermission(appContext, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (!granted) return
        runCatching {
            ContextCompat.startForegroundService(appContext, NativeNavigationForegroundService.startIntent(appContext))
        }
    }

    override fun guidanceStopped() {
        runCatching { appContext.stopService(NativeNavigationForegroundService.stopIntent(appContext)) }
    }

    override fun showInstruction(instruction: String, distance: String) {
        NativeNavigationNotificationDispatcher.dispatch(
            NativeNavigationNotificationCommand.Update(instruction.take(MAX_TEXT), distance.take(MAX_TEXT)),
        )
    }

    override fun clearInstruction() {
        NativeNavigationNotificationDispatcher.dispatch(NativeNavigationNotificationCommand.Reset)
    }

    private companion object {
        const val MAX_TEXT = 200
    }
}

/**
 * The one runtime of the process. An Activity takes it at creation and gives it back when it is destroyed;
 * it is released only when no trip is running, so a rotation, a swiped-away screen or a locked phone does
 * not end a trip, and the next Activity (opened from the notification) finds it still driving.
 */
internal object NativeGuidanceRuntimeHolder {
    private val lock = Any()
    private var current: NativeNavigationRuntime? = null

    /** Activities currently holding [current]; see [acquire]. */
    private var holders = 0

    /** The runtime, created if needed, without taking a hold on it (for reads such as state flows). */
    fun obtain(context: Context, names: NativeLiveStoreNames): NativeNavigationRuntime = synchronized(lock) {
        current ?: NativeNavigationRuntime(context, names, NativeGuidancePlatform(context)).also { current = it }
    }

    /** The runtime if there is one; unlike [obtain] it never starts one. */
    fun peek(): NativeNavigationRuntime? = synchronized(lock) { current }

    /**
     * Takes a hold for an Activity. A new Activity (from the launcher or the notification) can
     * be created before the finishing one is destroyed; without counting, that late onDestroy
     * released the runtime the new Activity had just been given, leaving its map without GPS.
     */
    fun acquire(context: Context, names: NativeLiveStoreNames): NativeNavigationRuntime = synchronized(lock) {
        obtain(context, names).also { holders++ }
    }

    fun release(runtime: NativeNavigationRuntime) = synchronized(lock) {
        if (current === runtime && holders > 0) holders--
        if (current === runtime && holders > 0) return@synchronized
        if (runtime.navigating) return@synchronized
        if (current === runtime) current = null
        runtime.release()
    }
}
