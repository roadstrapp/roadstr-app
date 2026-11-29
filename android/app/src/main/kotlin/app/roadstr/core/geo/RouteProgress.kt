package app.roadstr.core.geo

import kotlin.math.max
import kotlin.math.min

/** Route-progress algorithms kept engine-independent for parity testing. */
object RouteProgress {
    fun cumulativeDistances(polyline: List<GeoPoint>): List<Double> {
        val cumulative = MutableList(polyline.size) { 0.0 }
        for (i in 1 until polyline.size) {
            cumulative[i] = cumulative[i - 1] +
                GeoMath.distanceMeters(polyline[i - 1], polyline[i])
        }
        return cumulative
    }

    fun nearestIndex(polyline: List<GeoPoint>, position: GeoPoint): Int {
        var best = 0
        var bestDistance = Double.POSITIVE_INFINITY
        for (i in polyline.indices) {
            val distance = GeoMath.distanceMeters(polyline[i], position)
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best
    }

    /**
     * The route vertex nearest to [position], searched around [hint] first.
     *
     * The window is judged by the distance to its *segments*, not its vertices. On a motorway
     * vertices can be hundreds of metres apart, so a car exactly on the route is often more
     * than [acceptMeters] from every vertex; the old vertex test then fell back to a search of
     * the whole route, which on an out-and-back route could pick the return carriageway a few
     * metres away, kilometres later, and progress (kept with max()) never came back.
     *
     * The whole route is searched only when no window segment is within [acceptMeters] (after a
     * long gap the car may really be further along), and its answer is used only if it is itself
     * on the route; a car that is simply off the route stays at the window's best guess.
     */
    fun nearestIndexNear(
        polyline: List<GeoPoint>,
        position: GeoPoint,
        hint: Int,
        back: Int = 30,
        ahead: Int = 600,
        acceptMeters: Double = 60.0,
    ): Int {
        if (polyline.size < 2) return 0
        val from = max(0, min(hint, polyline.lastIndex) - back)
        val to = min(polyline.lastIndex, max(hint, 0) + ahead)
        val window = nearestOnSegments(polyline, position, from, to)
        if (window.distanceMeters <= acceptMeters) return window.index
        val whole = nearestOnSegments(polyline, position, 0, polyline.lastIndex)
        return if (whole.distanceMeters <= acceptMeters) whole.index else window.index
    }

    private class Nearest(val index: Int, val distanceMeters: Double)

    /** The nearest segment between vertices [from] and [to], reported as its closer end vertex. */
    private fun nearestOnSegments(polyline: List<GeoPoint>, position: GeoPoint, from: Int, to: Int): Nearest {
        if (from >= to) {
            val index = from.coerceIn(0, polyline.lastIndex)
            return Nearest(index, GeoMath.distanceMeters(polyline[index], position))
        }
        var bestIndex = from
        var bestDistance = Double.POSITIVE_INFINITY
        for (i in from until to) {
            val projection = GeoMath.projectOnSegment(position, polyline[i], polyline[i + 1])
            if (projection.distanceMeters < bestDistance) {
                bestDistance = projection.distanceMeters
                bestIndex = if (projection.t < 0.5) i else i + 1
            }
        }
        return Nearest(bestIndex, bestDistance)
    }

    fun nearestIndicesAlong(
        polyline: List<GeoPoint>,
        points: List<GeoPoint>,
        exactMeters: Double = 1.0,
        acceptMeters: Double = 60.0,
        maxAhead: Int = 4000,
    ): List<Int> {
        if (points.isEmpty()) return emptyList()
        if (polyline.isEmpty()) return List(points.size) { 0 }

        val result = mutableListOf<Int>()
        var cursor = 0
        for (point in points) {
            var best = -1
            var bestDistance = Double.POSITIVE_INFINITY
            val end = min(polyline.lastIndex, cursor + maxAhead)
            for (i in cursor..end) {
                val distance = GeoMath.distanceMeters(polyline[i], point)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = i
                    if (distance <= exactMeters) break
                }
            }
            // The fallback never looks behind the cursor: a step matched to an earlier pass of
            // the same junction made the indices go backwards, and the step after it was then
            // already "passed" and its cue never played.
            val index = if (best >= 0 && bestDistance <= acceptMeters) {
                best
            } else {
                nearestIndexFrom(polyline, point, cursor)
            }
            result += index
            cursor = index
        }
        return result
    }

    private fun nearestIndexFrom(polyline: List<GeoPoint>, position: GeoPoint, from: Int): Int {
        var best = from
        var bestDistance = Double.POSITIVE_INFINITY
        for (i in from..polyline.lastIndex) {
            val distance = GeoMath.distanceMeters(polyline[i], position)
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best
    }
}
