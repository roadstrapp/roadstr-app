package app.roadstr.feature.map

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeCompassSensorTest {
    @Test
    fun `flat portrait and landscape orientations compute clockwise azimuth from north`() {
        // Device flat on a table, top (+Y) facing East, right (+X) facing South, North along -X.
        // Gravity reaction points +Z; magnetic field points North (-X) and down (-Z).
        val gravity = floatArrayOf(0f, 0f, 9.81f)
        val magneticEastFacing = floatArrayOf(-20f, 0f, -40f)

        assertEquals(
            90.0,
            requireNotNull(NativeCompassSensor.azimuth(gravity, magneticEastFacing, Surface.ROTATION_0)),
            0.5,
        )
        // Rotated 90° CCW (landscape): top of display is device +X (South = 180°).
        assertEquals(
            180.0,
            requireNotNull(NativeCompassSensor.azimuth(gravity, magneticEastFacing, Surface.ROTATION_90)),
            0.5,
        )
        // Rotated 270° (reverse landscape): top of display is device -X (North = 0°).
        assertEquals(
            0.0,
            requireNotNull(NativeCompassSensor.azimuth(gravity, magneticEastFacing, Surface.ROTATION_270)),
            0.5,
        )
    }

    @Test
    fun `upright phone measures azimuth from back of device regardless of display rotation`() {
        // Upright portrait: +Y is Up, back (-Z) faces East, +X faces South, North is -X.
        val gravity = floatArrayOf(0f, 9.81f, 0f)
        val magnetic = floatArrayOf(-20f, -40f, 0f)

        assertEquals(
            90.0,
            requireNotNull(NativeCompassSensor.azimuth(gravity, magnetic, Surface.ROTATION_0)),
            0.5,
        )
        assertEquals(
            90.0,
            requireNotNull(NativeCompassSensor.azimuth(gravity, magnetic, Surface.ROTATION_90)),
            0.5,
        )
    }

    @Test
    fun `rotation matrix extraction matches identity and rotated headings`() {
        // Identity matrix: device +X = East, +Y = North, +Z = Up -> flat facing North (0°).
        val identity = floatArrayOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f,
        )
        assertEquals(
            0.0,
            requireNotNull(NativeCompassSensor.azimuthFromRotationMatrix(identity, Surface.ROTATION_0)),
            0.001,
        )
        assertEquals(
            90.0,
            requireNotNull(NativeCompassSensor.azimuthFromRotationMatrix(identity, Surface.ROTATION_90)),
            0.001,
        )
        assertNull(NativeCompassSensor.azimuthFromRotationMatrix(floatArrayOf(1f, 2f)))
    }
}
