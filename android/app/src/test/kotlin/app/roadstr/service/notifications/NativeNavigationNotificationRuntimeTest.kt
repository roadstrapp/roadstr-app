package app.roadstr.service.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeNavigationNotificationRuntimeTest {
    @Test
    fun `dispatcher delivers commands only while the service is attached`() {
        val commands = mutableListOf<NativeNavigationNotificationCommand>()
        assertFalse(
            NativeNavigationNotificationDispatcher.dispatch(
                NativeNavigationNotificationCommand.Reset,
            ),
        )
        val subscription = NativeNavigationNotificationDispatcher.attach(commands::add)

        try {
            assertTrue(
                NativeNavigationNotificationDispatcher.dispatch(
                    NativeNavigationNotificationCommand.Update("Turn right", "200 m"),
                ),
            )
            assertTrue(
                NativeNavigationNotificationDispatcher.dispatch(
                    NativeNavigationNotificationCommand.Reset,
                ),
            )
            assertEquals(2, commands.size)
        } finally {
            subscription.cancel()
        }

        assertFalse(
            NativeNavigationNotificationDispatcher.dispatch(
                NativeNavigationNotificationCommand.Reset,
            ),
        )
    }

    @Test
    fun `stale cancellation cannot detach a replacement service`() {
        val first = NativeNavigationNotificationDispatcher.attach {}
        val replacementCommands = mutableListOf<NativeNavigationNotificationCommand>()
        val replacement =
            NativeNavigationNotificationDispatcher.attach(replacementCommands::add)

        try {
            first.cancel()
            assertTrue(
                NativeNavigationNotificationDispatcher.dispatch(
                    NativeNavigationNotificationCommand.Reset,
                ),
            )
            assertEquals(
                listOf(NativeNavigationNotificationCommand.Reset),
                replacementCommands,
            )
        } finally {
            first.cancel()
            replacement.cancel()
        }
    }

    @Test
    fun `an instruction sent before the service attaches reaches it on attach`() {
        // The service attaches in onCreate, after the host already showed the first turn.
        NativeNavigationNotificationDispatcher.dispatch(NativeNavigationNotificationCommand.Reset)
        assertFalse(
            NativeNavigationNotificationDispatcher.dispatch(
                NativeNavigationNotificationCommand.Update("Head north", "2 km"),
            ),
        )
        val commands = mutableListOf<NativeNavigationNotificationCommand>()
        val subscription = NativeNavigationNotificationDispatcher.attach(commands::add)
        try {
            assertEquals(listOf(NativeNavigationNotificationCommand.Update("Head north", "2 km")), commands)
        } finally {
            subscription.cancel()
            NativeNavigationNotificationDispatcher.dispatch(NativeNavigationNotificationCommand.Reset)
        }
        // After a Reset nothing is replayed to the next service.
        val later = mutableListOf<NativeNavigationNotificationCommand>()
        val next = NativeNavigationNotificationDispatcher.attach(later::add)
        next.cancel()
        assertTrue(later.isEmpty())
    }
}
