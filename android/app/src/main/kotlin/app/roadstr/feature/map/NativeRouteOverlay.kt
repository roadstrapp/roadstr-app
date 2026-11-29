package app.roadstr.feature.map

import kotlin.math.roundToInt

/** Value-only snapshot consumed by the private MapLibre route renderer. */
data class NativeRouteOverlaySnapshot(
    val activeRuns: List<NativeRouteRun>,
    val completedPoints: List<NativeMapPoint>,
    val accentArgb: Long,
    val alternativeRoutes: List<List<NativeMapPoint>> = emptyList(),
    val trafficSegments: List<List<NativeMapPoint>> = emptyList(),
    val destinationPoint: NativeMapPoint? = null,
) {
    companion object {
        fun empty(
            accentArgb: Long,
            destinationPoint: NativeMapPoint? = null,
        ): NativeRouteOverlaySnapshot =
            NativeRouteOverlaySnapshot(
                activeRuns = emptyList(),
                completedPoints = emptyList(),
                accentArgb = accentArgb,
                destinationPoint = destinationPoint,
            )
    }
}

data class NativeRouteOverlayPayload(
    val activeGeoJson: String,
    val completedGeoJson: String,
    val alternativesGeoJson: String,
    val trafficGeoJson: String,
    val activeFeatureCount: Int,
    val alternativeFeatureCount: Int,
    val trafficFeatureCount: Int,
    val pointCount: Int,
    val accentArgb: Long,
)

/** Pure, bounded GeoJSON compiler for MapLibre route sources. */
object NativeRouteOverlayCompiler {
    const val MAX_ROUTE_POINTS = 250_000
    const val MAX_ROUTE_RUNS = 4_096
    const val MAX_ROUTE_ALTERNATIVES = 8
    const val MAX_TRAFFIC_SEGMENTS = 4_096
    private const val EMPTY_FEATURE_COLLECTION =
        "{\"type\":\"FeatureCollection\",\"features\":[]}"

    fun compile(snapshot: NativeRouteOverlaySnapshot): NativeRouteOverlayPayload {
        val pointCount = validate(snapshot)
        return NativeRouteOverlayPayload(
            activeGeoJson = featureCollection(snapshot.activeRuns),
            completedGeoJson = completedFeatureCollection(snapshot.completedPoints),
            alternativesGeoJson = alternativesFeatureCollection(snapshot.alternativeRoutes),
            trafficGeoJson = lineFeatureCollection(snapshot.trafficSegments),
            activeFeatureCount = snapshot.activeRuns.size,
            alternativeFeatureCount = snapshot.alternativeRoutes.size,
            trafficFeatureCount = snapshot.trafficSegments.size,
            pointCount = pointCount,
            accentArgb = snapshot.accentArgb,
        )
    }

    internal fun validate(snapshot: NativeRouteOverlaySnapshot): Int {
        require(snapshot.accentArgb in 0L..0xFFFF_FFFFL) {
            "Route accent must be a 32-bit ARGB value"
        }
        require(snapshot.activeRuns.size <= MAX_ROUTE_RUNS) {
            "Route has too many classified runs"
        }
        require(snapshot.alternativeRoutes.size <= MAX_ROUTE_ALTERNATIVES) {
            "Route has too many alternatives"
        }
        require(snapshot.trafficSegments.size <= MAX_TRAFFIC_SEGMENTS) {
            "Route has too many traffic segments"
        }
        require(snapshot.completedPoints.isEmpty() || snapshot.completedPoints.size >= 2) {
            "Completed route must be empty or drawable"
        }

        var pointCount = snapshot.completedPoints.size.toLong()
        require(pointCount <= MAX_ROUTE_POINTS.toLong()) { "Route has too many overlay points" }
        snapshot.activeRuns.forEach { run ->
            require(run.points.size >= 2) { "Every active route run must be drawable" }
            pointCount += run.points.size.toLong()
            require(pointCount <= MAX_ROUTE_POINTS.toLong()) { "Route has too many overlay points" }
        }
        snapshot.alternativeRoutes.forEach { alternative ->
            require(alternative.size >= 2) { "Every alternative route must be drawable" }
            pointCount += alternative.size.toLong()
            require(pointCount <= MAX_ROUTE_POINTS.toLong()) { "Route has too many overlay points" }
        }
        snapshot.trafficSegments.forEach { segment ->
            require(segment.size >= 2) { "Every traffic segment must be drawable" }
            pointCount += segment.size.toLong()
            require(pointCount <= MAX_ROUTE_POINTS.toLong()) { "Route has too many overlay points" }
        }

        snapshot.completedPoints.forEach(::requireValidPoint)
        snapshot.activeRuns.forEach { run -> run.points.forEach(::requireValidPoint) }
        snapshot.alternativeRoutes.forEach { route -> route.forEach(::requireValidPoint) }
        snapshot.trafficSegments.forEach { segment -> segment.forEach(::requireValidPoint) }

        return pointCount.toInt()
    }

    private fun featureCollection(runs: List<NativeRouteRun>): String {
        if (runs.isEmpty()) return EMPTY_FEATURE_COLLECTION
        return buildString {
            append("{\"type\":\"FeatureCollection\",\"features\":[")
            runs.forEachIndexed { index, run ->
                if (index > 0) append(',')
                append("{\"type\":\"Feature\",\"properties\":{\"restricted\":")
                append(run.restricted)
                append("},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[")
                appendCoordinates(run.points)
                append("]}}")
            }
            append("]}")
        }
    }

    private fun completedFeatureCollection(points: List<NativeMapPoint>): String {
        if (points.isEmpty()) return EMPTY_FEATURE_COLLECTION
        return buildString {
            append(
                "{\"type\":\"FeatureCollection\",\"features\":[" +
                    "{\"type\":\"Feature\",\"properties\":{}," +
                    "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[",
            )
            appendCoordinates(points)
            append("]}}]}")
        }
    }

    private fun alternativesFeatureCollection(routes: List<List<NativeMapPoint>>): String {
        return lineFeatureCollection(routes)
    }

    private fun lineFeatureCollection(lines: List<List<NativeMapPoint>>): String {
        if (lines.isEmpty()) return EMPTY_FEATURE_COLLECTION
        return buildString {
            append("{\"type\":\"FeatureCollection\",\"features\":[")
            lines.forEachIndexed { index, points ->
                if (index > 0) append(',')
                append(
                    "{\"type\":\"Feature\",\"properties\":{}," +
                        "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[",
                )
                appendCoordinates(points)
                append("]}}")
            }
            append("]}")
        }
    }

    private fun StringBuilder.appendCoordinates(points: List<NativeMapPoint>) {
        points.forEachIndexed { index, point ->
            if (index > 0) append(',')
            append('[')
            append(canonicalNumber(point.longitude))
            append(',')
            append(canonicalNumber(point.latitude))
            append(']')
        }
    }

    private fun requireValidPoint(point: NativeMapPoint) {
        require(point.latitude.isFinite() && point.latitude in -90.0..90.0) {
            "Route latitude is outside the WGS84 range"
        }
        require(point.longitude.isFinite() && point.longitude in -180.0..180.0) {
            "Route longitude is outside the WGS84 range"
        }
    }

    private fun canonicalNumber(value: Double): String =
        if (value == 0.0) "0" else value.toString()
}

/** Flutter MapLibre's physical-pixel correction for route line widths. */
object NativeRouteLayerMetrics {
    const val HALO_LOGICAL_WIDTH = 18.0
    const val CORE_LOGICAL_WIDTH = 9.0
    const val COMPLETED_LOGICAL_WIDTH = 9.0
    const val ALTERNATIVE_LOGICAL_WIDTH = 7.0
    const val TRAFFIC_LOGICAL_WIDTH = 9.0

    /** The route family is drawn 20% wider than the corrected Flutter width, so it stays readable on a road. */
    const val ROUTE_WIDTH_SCALE = 1.2f

    /** Width for the route layers: the corrected whole-pixel width, then [ROUTE_WIDTH_SCALE], so it is exactly +20%. */
    fun routeWidthPixels(logicalWidth: Double, displayDensity: Float): Float =
        widthPixels(logicalWidth, displayDensity) * ROUTE_WIDTH_SCALE

    fun widthPixels(logicalWidth: Double, displayDensity: Float): Float {
        require(logicalWidth.isFinite() && logicalWidth > 0.0) {
            "Logical line width must be finite and positive"
        }
        require(displayDensity.isFinite() && displayDensity > 0f) {
            "Display density must be finite and positive"
        }
        return (logicalWidth / displayDensity)
            .roundToInt()
            .coerceIn(1, 999)
            .toFloat()
    }
}

/** Rejects stale asynchronous style callbacks after reload or disposal. */
internal class NativeMapStyleGenerationGate {
    private var generation = 0L
    private var active = true

    fun next(): Long {
        check(active) { "Style gate is disposed" }
        generation += 1
        return generation
    }

    fun accepts(candidate: Long): Boolean = active && candidate == generation

    fun dispose() {
        active = false
    }
}
