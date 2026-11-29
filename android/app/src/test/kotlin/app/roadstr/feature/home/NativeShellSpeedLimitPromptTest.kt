package app.roadstr.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeShellSpeedLimitPromptTest {
    @Test
    fun `a typed limit is accepted only when it converts into the range reports take`() {
        assertEquals(50, speedLimitKmh("50", imperial = false))
        assertEquals(80, speedLimitKmh(" 50 ", imperial = true))
        assertEquals(298, speedLimitKmh("185", imperial = true))
        // 200 mph is 322 km/h: the old prompt accepted it and the report service dropped it silently.
        assertNull(speedLimitKmh("200", imperial = true))
        assertNull(speedLimitKmh("3", imperial = false))
        assertNull(speedLimitKmh("2", imperial = true))
        assertNull(speedLimitKmh("8O", imperial = false))
    }
}
