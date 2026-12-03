package app.roadstr.feature.map

import kotlin.math.abs

/**
 * Passes on the map's real bearing only when the compass needle would visibly
 * move: the renderer reports its camera many times a second, mostly unchanged.
 */
class NativeMapBearingGate(private val minimumChangeDegrees: Float = 0.5f) {
    private var last: Float? = null

    /** The bearing in [0, 360) to draw, or null when the needle can stay where it is. */
    fun accept(degrees: Double): Float? {
        if (!degrees.isFinite()) return null
        val normalized = (((degrees % 360.0) + 360.0) % 360.0).toFloat()
        val previous = last
        if (previous != null) {
            // The short way round: 359.9 to 0.1 is a fifth of a degree.
            val turned = abs((normalized - previous + 540f) % 360f - 180f)
            if (turned < minimumChangeDegrees) return null
        }
        last = normalized
        return normalized
    }
}
