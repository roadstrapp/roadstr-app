package app.roadstr.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeMapBearingGateTest {
    @Test
    fun `only a visible turn of the needle is passed on`() {
        val gate = NativeMapBearingGate()

        assertEquals(90f, gate.accept(90.0))
        assertNull(gate.accept(90.2))
        assertEquals(91f, gate.accept(91.0))
    }

    @Test
    fun `bearings wrap and the short way round counts`() {
        val gate = NativeMapBearingGate()

        assertEquals(359.9f, gate.accept(-0.1))
        assertNull(gate.accept(0.1))
        assertEquals(1f, gate.accept(361.0))
    }

    @Test
    fun `a bearing that is not a number is ignored`() {
        assertNull(NativeMapBearingGate().accept(Double.NaN))
    }
}
