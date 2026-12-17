package app.roadstr.core.watchmap

import app.roadstr.core.geo.GeoMath
import app.roadstr.core.geo.GeoPoint
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/** What a line on the watch's map is; the number is the one on the wire. */
enum class WatchMapLineKind(val wire: Int) {
    Route(0),
    MajorRoad(1),
    Street(2),
    Path(3),
}

data class WatchMapLine(val kind: WatchMapLineKind, val points: List<GeoPoint>)

/**
 * The bytes the watch draws a map from; docs/WATCH_MAP.md describes them.
 *
 * A scene is a set of lines in whole metres around an anchor, so it is small enough for a slow
 * Bluetooth link and holds no coordinates: the anchor stays on the phone.
 */
object WatchMapCodec {
    const val VERSION = 1
    const val MAX_SCENE_BYTES = 6 * 1024
    const val HEADER_BYTES = 6
    private const val FLAG_ROADS = 1
    private const val MAX_STEP = 127
    private const val MAX_LINE_POINTS = 255
    private const val SIMPLIFY_METERS = 2.5

    /**
     * The route and the [roads] within [viewMeters] of [anchor]. The route always goes in; roads
     * follow by importance, then by distance, until [maxBytes] are used.
     */
    fun scene(
        id: Int,
        anchor: GeoPoint,
        viewMeters: Int,
        route: List<GeoPoint>,
        roads: List<WatchMapLine>,
        maxBytes: Int = MAX_SCENE_BYTES,
    ): ByteArray {
        require(viewMeters in 50..MAX_VIEW_METERS) { "Watch map view out of range" }
        val out = ByteArrayOutputStream(maxBytes)
        out.write(VERSION)
        out.u16(id)
        out.u16(viewMeters)
        out.write(if (roads.isEmpty()) 0 else FLAG_ROADS)
        val half = viewMeters.toDouble()
        for (line in encode(WatchMapLineKind.Route, route, anchor, half)) {
            if (out.size() + line.size <= maxBytes) out.write(line)
        }
        roads.asSequence()
            .map { road -> road to clip(road.points, anchor, half) }
            .filter { (_, runs) -> runs.isNotEmpty() }
            .sortedWith(
                compareBy(
                    { (road, _) -> road.kind.wire },
                    { (_, runs) -> runs.minOf { run -> run.minOf { max(abs(it.x), abs(it.y)) } } },
                ),
            )
            .forEach { (road, runs) ->
                for (line in runs.flatMap { pack(road.kind, it) }) {
                    if (out.size() + line.size <= maxBytes) out.write(line)
                }
            }
        return out.toByteArray()
    }

    /** Where the person is in scene [sceneId], and what is left of the trip. */
    fun position(
        sceneId: Int,
        anchor: GeoPoint,
        point: GeoPoint,
        headingDegrees: Double,
        remainingMeters: Double,
        remainingSeconds: Double,
        maneuverMeters: Double,
    ): ByteArray {
        val local = project(point, anchor)
        val out = ByteArrayOutputStream(POSITION_BYTES)
        out.u16(sceneId)
        out.i16(local.x.roundToInt())
        out.i16(local.y.roundToInt())
        out.u16((((headingDegrees % 360.0) + 360.0) % 360.0).roundToInt() % 360)
        val metres = remainingMeters.coerceIn(0.0, 4.0e9).toLong()
        out.u16((metres and 0xFFFF).toInt())
        out.u16((metres shr 16).toInt())
        out.u16(ceil(remainingSeconds.coerceAtLeast(0.0) / 60.0).coerceAtMost(65_535.0).toInt())
        out.u16(maneuverMeters.coerceIn(0.0, 65_535.0).roundToInt())
        return out.toByteArray()
    }

    const val POSITION_BYTES = 16
    const val MAX_VIEW_METERS = 4_000

    private class Local(val x: Double, val y: Double)

    /** Metres east and north of [anchor]. */
    private fun project(point: GeoPoint, anchor: GeoPoint): Local {
        var dLon = point.longitude - anchor.longitude
        if (dLon > 180.0) dLon -= 360.0 else if (dLon < -180.0) dLon += 360.0
        return Local(
            dLon * GeoMath.metresPerDegree * cos(anchor.latitude * Math.PI / 180.0),
            (point.latitude - anchor.latitude) * GeoMath.metresPerDegree,
        )
    }

    private fun encode(kind: WatchMapLineKind, points: List<GeoPoint>, anchor: GeoPoint, half: Double) =
        clip(points, anchor, half).flatMap { pack(kind, it) }

    /** The stretches of a line inside the square of [half] metres around the anchor, simplified. */
    private fun clip(points: List<GeoPoint>, anchor: GeoPoint, half: Double): List<List<Local>> {
        val runs = mutableListOf<List<Local>>()
        var run = mutableListOf<Local>()
        fun close() {
            if (run.size >= 2) runs += simplify(run)
            run = mutableListOf()
        }
        for (i in 0 until points.size - 1) {
            val a = project(points[i], anchor)
            val b = project(points[i + 1], anchor)
            val cut = clipSegment(a, b, half)
            if (cut == null) {
                close()
                continue
            }
            val (from, to) = cut
            if (from > 0.0) close()
            if (run.isEmpty()) run += at(a, b, from)
            run += at(a, b, to)
            if (to < 1.0) close()
        }
        close()
        return runs
    }

    private fun at(a: Local, b: Local, t: Double) = Local(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    /** Liang–Barsky: the part of a–b inside the square, as fractions; null when it stays outside. */
    private fun clipSegment(a: Local, b: Local, half: Double): Pair<Double, Double>? {
        var from = 0.0
        var to = 1.0
        val dx = b.x - a.x
        val dy = b.y - a.y
        for ((p, q) in listOf(-dx to a.x + half, dx to half - a.x, -dy to a.y + half, dy to half - a.y)) {
            if (p == 0.0) {
                if (q < 0.0) return null
                continue
            }
            val t = q / p
            if (p < 0.0) {
                if (t > to) return null
                if (t > from) from = t
            } else {
                if (t < from) return null
                if (t < to) to = t
            }
        }
        return from to to
    }

    /** Douglas–Peucker on the flat metres; a difference of one pixel is not worth its bytes. */
    private fun simplify(points: List<Local>): List<Local> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        val pending = ArrayDeque<IntArray>()
        pending.addLast(intArrayOf(0, points.lastIndex))
        while (pending.isNotEmpty()) {
            val (from, to) = pending.removeLast()
            var worst = -1
            var worstDistance = SIMPLIFY_METERS
            for (i in from + 1 until to) {
                val distance = distance(points[i], points[from], points[to])
                if (distance > worstDistance) {
                    worstDistance = distance
                    worst = i
                }
            }
            if (worst < 0) continue
            keep[worst] = true
            pending.addLast(intArrayOf(from, worst))
            pending.addLast(intArrayOf(worst, to))
        }
        return points.filterIndexed { index, _ -> keep[index] }
    }

    private fun distance(p: Local, a: Local, b: Local): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val length = dx * dx + dy * dy
        val t = if (length == 0.0) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / length).coerceIn(0.0, 1.0)
        return kotlin.math.hypot(p.x - a.x - t * dx, p.y - a.y - t * dy)
    }

    /** One line as one or more records: kind, point count, first point, then one-byte steps. */
    private fun pack(kind: WatchMapLineKind, points: List<Local>): List<ByteArray> {
        val flat = mutableListOf<IntArray>()
        for (point in points) {
            val x = point.x.roundToInt()
            val y = point.y.roundToInt()
            val last = flat.lastOrNull()
            if (last == null) {
                flat += intArrayOf(x, y)
                continue
            }
            if (last[0] == x && last[1] == y) continue
            // A step holds at most 127 m: a longer segment becomes several.
            val parts = ceil(max(abs(x - last[0]), abs(y - last[1])) / MAX_STEP.toDouble()).toInt()
            for (part in 1..parts) {
                flat += intArrayOf(last[0] + (x - last[0]) * part / parts, last[1] + (y - last[1]) * part / parts)
            }
        }
        val records = mutableListOf<ByteArray>()
        var start = 0
        while (start < flat.size - 1) {
            val end = minOf(start + MAX_LINE_POINTS, flat.size)
            val out = ByteArrayOutputStream(6 + 2 * (end - start))
            out.write(kind.wire)
            out.write(end - start)
            out.i16(flat[start][0])
            out.i16(flat[start][1])
            for (i in start + 1 until end) {
                out.write(flat[i][0] - flat[i - 1][0])
                out.write(flat[i][1] - flat[i - 1][1])
            }
            records += out.toByteArray()
            start = end - 1 // the next record starts where this one ends
        }
        return records
    }

    private fun ByteArrayOutputStream.u16(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
    }

    private fun ByteArrayOutputStream.i16(value: Int) = u16(value.coerceIn(-32_768, 32_767))
}
