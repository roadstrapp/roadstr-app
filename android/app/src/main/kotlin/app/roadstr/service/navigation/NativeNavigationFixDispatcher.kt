package app.roadstr.service.navigation

import app.roadstr.service.location.NativeLocationFix

fun interface NativeNavigationFixSubscription {
    fun cancel()
}

/**
 * Process-local fan-out from the foreground service to whoever listens in this process.
 *
 * Fixes are never persisted or logged. Listener failures are isolated so a
 * stale Activity cannot interrupt the LocationManager source or other listeners.
 */
object NativeNavigationFixDispatcher {
    private class Entry(val listener: (NativeLocationFix) -> Unit)

    private val lock = Any()
    private val listeners = linkedSetOf<Entry>()

    internal fun subscribe(
        listener: (NativeLocationFix) -> Unit,
    ): NativeNavigationFixSubscription {
        val entry = Entry(listener)
        synchronized(lock) {
            listeners += entry
        }
        return NativeNavigationFixSubscription {
            synchronized(lock) {
                listeners -= entry
            }
        }
    }

    internal fun publish(fix: NativeLocationFix) {
        val snapshot = synchronized(lock) { listeners.toList() }
        snapshot.forEach { entry ->
            try {
                entry.listener(fix)
            } catch (_: Exception) {
                // A stale listener must not interrupt GPS delivery.
            }
        }
    }
}
