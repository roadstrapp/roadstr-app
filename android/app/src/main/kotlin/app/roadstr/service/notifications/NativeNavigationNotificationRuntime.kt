package app.roadstr.service.notifications

sealed interface NativeNavigationNotificationCommand {
    data class Update(
        val instruction: String,
        val distance: String,
    ) : NativeNavigationNotificationCommand

    data object Reset : NativeNavigationNotificationCommand
}

fun interface NativeNavigationNotificationSubscription {
    fun cancel()
}

/** Process-local command boundary between the Flutter bridge and service. */
object NativeNavigationNotificationDispatcher {
    private class Entry(
        val handler: (NativeNavigationNotificationCommand) -> Unit,
    )

    private val lock = Any()
    private var active: Entry? = null

    /**
     * The newest instruction, kept for a handler that attaches late. The service attaches in
     * onCreate, which runs after startForegroundService returns, while the host shows the
     * first instruction right away: without this the trip's first turn never reached the
     * notification. A Reset clears it.
     */
    private var latest: NativeNavigationNotificationCommand.Update? = null

    internal fun attach(
        handler: (NativeNavigationNotificationCommand) -> Unit,
    ): NativeNavigationNotificationSubscription {
        val entry = Entry(handler)
        val replay = synchronized(lock) {
            active = entry
            latest
        }
        replay?.let { runCatching { handler(it) } }
        return NativeNavigationNotificationSubscription {
            synchronized(lock) {
                if (active === entry) active = null
            }
        }
    }

    internal fun dispatch(command: NativeNavigationNotificationCommand): Boolean {
        val entry = synchronized(lock) {
            latest = command as? NativeNavigationNotificationCommand.Update
            active
        } ?: return false
        return try {
            entry.handler(command)
            true
        } catch (_: Exception) {
            false
        }
    }
}
