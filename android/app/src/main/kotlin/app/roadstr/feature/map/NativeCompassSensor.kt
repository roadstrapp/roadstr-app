package app.roadstr.feature.map

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Tilt-compensated compass azimuth from the on-device sensors.
 *
 * Prefers Android's hardware-fused [Sensor.TYPE_ROTATION_VECTOR] (gyroscope +
 * accelerometer + magnetometer) when present for smooth, jitter-free heading
 * and falls back to raw accelerometer + magnetometer on devices without a
 * gyroscope. Everything stays on the device.
 */
class NativeCompassSensor(
    context: Context,
    private val samplingPeriodMicros: Int,
    private val onAzimuth: (Double) -> Unit,
) : SensorEventListener {
    init {
        require(samplingPeriodMicros in 1..1_000_000) { "Invalid compass sampling period" }
    }

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val rotationMatrix = FloatArray(9)
    private var gravity: FloatArray? = null
    private var heading = 0.0
    private var hasHeading = false
    private var lastEmitMillis = 0L
    private var started = false
    private var usingRotationVector = false

    /** False on a phone without the required orientation sensors. */
    fun start(): Boolean {
        val sensors = manager ?: return false
        if (started) return true
        val rotationVector = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationVector != null && sensors.registerListener(this, rotationVector, samplingPeriodMicros)) {
            usingRotationVector = true
            started = true
            return true
        }
        val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
        val magnetometer = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) ?: return false
        if (!sensors.registerListener(this, accelerometer, samplingPeriodMicros)) return false
        try {
            usingRotationVector = false
            started = sensors.registerListener(this, magnetometer, samplingPeriodMicros)
            return started
        } finally {
            if (!started) sensors.unregisterListener(this)
        }
    }

    fun stop() {
        if (!started) return
        manager?.unregisterListener(this)
        started = false
        usingRotationVector = false
        // A stale gravity vector or old low-pass heading would bias the first
        // readings after resuming.
        gravity = null
        hasHeading = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!started) return
        val rawAzimuth = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                if (!usingRotationVector) return
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                azimuthFromRotationMatrix(rotationMatrix, displayRotation())
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (usingRotationVector) return
                gravity = event.values.clone()
                return
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                if (usingRotationVector) return
                val acceleration = gravity ?: return
                azimuth(acceleration, event.values, displayRotation())
            }
            else -> return
        } ?: return
        if (!rawAzimuth.isFinite()) return

        if (!hasHeading) {
            // Snap immediately to the first real reading instead of creeping from 0° (north).
            heading = normalizeDegrees(rawAzimuth)
            hasHeading = true
            lastEmitMillis = SystemClock.elapsedRealtime()
            onAzimuth(heading)
            return
        }

        var difference = rawAzimuth - heading
        while (difference > 180.0) difference -= 360.0
        while (difference < -180.0) difference += 360.0
        // Exponential low-pass with wrap-around: slow enough to hide sensor noise,
        // fast enough to feel responsive.
        val alpha = if (usingRotationVector) ROTATION_VECTOR_ALPHA else LOW_PASS_ALPHA
        heading = normalizeDegrees(heading + difference * alpha)
        val now = SystemClock.elapsedRealtime()
        if (now - lastEmitMillis >= samplingPeriodMicros / 1_000L) {
            lastEmitMillis = now
            onAzimuth(heading)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun displayRotation(): Int =
        runCatching { displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation }
            .getOrNull()
            ?: Surface.ROTATION_0

    companion object {
        /** Degrees clockwise from north; returns null when the vectors degenerate. */
        internal fun azimuth(
            acceleration: FloatArray,
            magnetic: FloatArray,
            displayRotation: Int = Surface.ROTATION_0,
        ): Double? {
            var gx = -acceleration[0].toDouble()
            var gy = -acceleration[1].toDouble()
            var gz = -acceleration[2].toDouble()
            val gravityNorm = sqrt(gx * gx + gy * gy + gz * gz)
            if (gravityNorm < MIN_NORM) return null
            gx /= gravityNorm
            gy /= gravityNorm
            gz /= gravityNorm

            val mx = magnetic[0].toDouble()
            val my = magnetic[1].toDouble()
            val mz = magnetic[2].toDouble()
            var ex = gy * mz - gz * my
            var ey = gz * mx - gx * mz
            var ez = gx * my - gy * mx
            val eastNorm = sqrt(ex * ex + ey * ey + ez * ez)
            if (eastNorm < MIN_NORM) return null
            ex /= eastNorm
            ey /= eastNorm
            ez /= eastNorm

            val nx = ey * gz - ez * gy
            val ny = ez * gx - ex * gz
            val nz = ex * gy - ey * gx
            return projectHeading(ex, ey, ez, nx, ny, nz, displayRotation)
        }

        /** Extracts tilt-compensated heading from a 3x3 world-from-device rotation matrix. */
        internal fun azimuthFromRotationMatrix(
            matrix: FloatArray,
            displayRotation: Int = Surface.ROTATION_0,
        ): Double? {
            if (matrix.size < 9) return null
            val ex = matrix[0].toDouble()
            val ey = matrix[1].toDouble()
            val ez = matrix[2].toDouble()
            val nx = matrix[3].toDouble()
            val ny = matrix[4].toDouble()
            val nz = matrix[5].toDouble()
            if (!ex.isFinite() || !ey.isFinite() || !ez.isFinite() ||
                !nx.isFinite() || !ny.isFinite() || !nz.isFinite()
            ) {
                return null
            }
            return projectHeading(ex, ey, ez, nx, ny, nz, displayRotation)
        }

        private fun projectHeading(
            ex: Double,
            ey: Double,
            ez: Double,
            nx: Double,
            ny: Double,
            nz: Double,
            displayRotation: Int,
        ): Double {
            val radians = if (ez * ez + nz * nz < MIN_FORWARD_PROJECTION_SQUARED) {
                // When the display faces up, use the top edge of the display (adjusted
                // for screen rotation) to measure heading.
                when (displayRotation) {
                    Surface.ROTATION_90 -> atan2(ex, nx)
                    Surface.ROTATION_180 -> atan2(-ey, -ny)
                    Surface.ROTATION_270 -> atan2(-ex, -nx)
                    else -> atan2(ey, ny)
                }
            } else {
                // When tilted upright, the back of the device (-Z) points forward
                // regardless of screen rotation.
                atan2(-ez, -nz)
            }
            return normalizeDegrees(Math.toDegrees(radians))
        }

        private fun normalizeDegrees(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0

        private const val LOW_PASS_ALPHA = 0.15
        private const val ROTATION_VECTOR_ALPHA = 0.35
        private const val MIN_NORM = 0.1
        private const val MIN_FORWARD_PROJECTION_SQUARED = 0.1
    }
}
