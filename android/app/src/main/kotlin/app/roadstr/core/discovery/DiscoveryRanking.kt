package app.roadstr.core.discovery

import app.roadstr.core.geo.GeoMath
import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.time.OpenState
import app.roadstr.core.time.OpeningHours
import java.time.LocalDateTime

/** Something worth telling the user about how complete the answer is. */
enum class DiscoveryNotice {
    /** The tag filter matched only a few places: OpenStreetMap is sparse for it here. */
    FEW_TAGGED,

    /** Nothing was close, so the search was widened. */
    WIDENED,

    /** The named place could not be located exactly; a circle around it was used. */
    AREA_FALLBACK,

    /** Along-the-route search is not available; the search ran around the position instead. */
    ROUTE_UNSUPPORTED,
    ROUTE_AHEAD,

    /** "Open now" was asked but some places give no usable hours. */
    OPEN_HOURS_UNKNOWN,
}

/**
 * "Open now" is only trusted near the device: the evaluator reads a local time with
 * no time zone, so far from here a place would be judged by the wrong clock.
 */
object OpenNowPolicy {
    const val TRUSTED_RADIUS_METERS = 100_000.0

    fun state(openingHours: String?, now: LocalDateTime, distanceFromDevice: Double?): OpenState {
        if (openingHours.isNullOrBlank()) return OpenState.UNKNOWN
        if (distanceFromDevice == null || distanceFromDevice > TRUSTED_RADIUS_METERS) return OpenState.UNKNOWN
        return OpeningHours.evaluate(openingHours, now).state
    }
}

/** What the list says about a place that will not be of use, instead of hiding it. */
enum class OpeningWarning {
    /** Closed when the driver gets there, or about to close. */
    CLOSED_ON_ARRIVAL,

    /** Closed at the time that was asked for. */
    CLOSED_THEN,
}

/**
 * Whether a place will be open when the driver gets there. The arrival is an estimate: the average
 * pace of the route up to the place, then a slower one for the straight side step, with no traffic.
 */
object ArrivalPolicy {
    /** A place that closes this soon after the arrival is as good as closed. */
    const val MIN_STAY_MINUTES = 15L

    /** 60 km/h, for a route whose duration is not known. */
    const val FALLBACK_SECONDS_PER_METER = 0.06

    /** A place further than this from the route is reached some other way. */
    const val BESIDE_ROUTE_METERS = 5_000.0

    /** 40 km/h, and roads that are 1.4 times longer than the straight line. */
    private const val LOCAL_SECONDS_PER_METER = 0.09
    private const val ROAD_FACTOR = 1.4

    fun travelSeconds(alongMeters: Double, asideMeters: Double, secondsPerMeter: Double?): Double {
        val pace = secondsPerMeter?.takeIf { it.isFinite() && it > 0.0 } ?: FALLBACK_SECONDS_PER_METER
        return alongMeters * pace + asideMeters * ROAD_FACTOR * maxOf(pace, LOCAL_SECONDS_PER_METER)
    }

    fun straightMetersIn(minutes: Double): Double = minutes * 60 / (ROAD_FACTOR * LOCAL_SECONDS_PER_METER)

    /**
     * The time to reach [place]: along the rest of the [trip] when it lies beside it, straight there
     * otherwise. Null when it is too far for the guess to mean anything.
     */
    fun travelSecondsTo(place: GeoPoint, device: GeoPoint?, trip: List<GeoPoint>?, secondsPerMeter: Double?): Double? {
        val onTrip = trip?.let { RouteCorridor.position(place, it) }
        if (onTrip != null && onTrip.offRouteMeters <= BESIDE_ROUTE_METERS) {
            return travelSeconds(onTrip.alongMeters, onTrip.offRouteMeters, secondsPerMeter)
        }
        val straight = device?.let { GeoMath.distanceMeters(it, place) } ?: return null
        return if (straight > OpenNowPolicy.TRUSTED_RADIUS_METERS) null else travelSeconds(0.0, straight, null)
    }

    fun state(openingHours: String?, arrival: LocalDateTime, distanceFromDevice: Double?): OpenState {
        if (openingHours.isNullOrBlank() || distanceFromDevice == null) return OpenState.UNKNOWN
        if (distanceFromDevice <= OpenNowPolicy.TRUSTED_RADIUS_METERS) return stateAt(openingHours, arrival)
        // The place may be across a time zone border: an answer counts only if an hour either way agrees.
        val states = (-1L..1L).map { stateAt(openingHours, arrival.plusHours(it)) }.distinct()
        return states.singleOrNull() ?: OpenState.UNKNOWN
    }

    /** The warning for one place, for lists and cards that are not ranked here. */
    fun warning(
        openingHours: String?,
        place: GeoPoint,
        device: GeoPoint?,
        trip: List<GeoPoint>?,
        secondsPerMeter: Double?,
        now: LocalDateTime,
    ): OpeningWarning? {
        if (openingHours.isNullOrBlank() || device == null) return null
        val seconds = travelSecondsTo(place, device, trip, secondsPerMeter) ?: return null
        val state = state(openingHours, now.plusSeconds(seconds.toLong()), GeoMath.distanceMeters(device, place))
        return OpeningWarning.CLOSED_ON_ARRIVAL.takeIf { state == OpenState.CLOSED }
    }

    private fun stateAt(openingHours: String, arrival: LocalDateTime): OpenState {
        val state = OpeningHours.evaluate(openingHours, arrival).state
        if (state != OpenState.OPEN) return state
        return OpeningHours.evaluate(openingHours, arrival.plusMinutes(MIN_STAY_MINUTES)).state
    }
}

enum class DiscoveryBand {
    BEST_LOCAL,
    OTHER_LOCAL,
    EXTERNAL,
}

enum class DiscoverySort {
    RELEVANCE,
    DISTANCE,
    ALPHABETICAL,
}

data class RankedPlace(
    val place: RoadstrPlace,
    val score: Double,
    val open: OpenState,
    val band: DiscoveryBand = DiscoveryBand.BEST_LOCAL,
    val verifiedAttributes: Boolean = false,
    val warning: OpeningWarning? = null,
)

/** Deterministic, testable ranking: near, open, well described and matching the leftover words. */
object DiscoveryRanking {
    private const val DISTANCE_SCALE_METERS = 2_000.0
    private const val MIN_TERM_CHARS = 3

    fun rank(
        places: List<RoadstrPlace>,
        query: NaturalPlaceQuery,
        anchor: GeoPoint?,
        device: GeoPoint?,
        now: LocalDateTime,
        limit: Int = 25,
        /** For an "along my route" search: places are judged by the detour they cost, not by distance. */
        route: List<GeoPoint>? = null,
        /** The rest of the trip under way, whatever the search; the hours are read at the arrival. */
        trip: List<GeoPoint>? = route,
        routeSecondsPerMeter: Double? = null,
        /** IDs returned by the strict geographic query. Null means every result is local. */
        localIds: Set<String>? = null,
        /** IDs returned by the fully constrained query. Null means no loose second pass ran. */
        exactIds: Set<String>? = null,
        sort: DiscoverySort = DiscoverySort.RELEVANCE,
    ): List<RankedPlace> {
        val scored = places.mapNotNull { place ->
            score(place, query, anchor, device, now, route, trip, routeSecondsPerMeter, localIds, exactIds)
        }
        val withinBand = when (sort) {
            DiscoverySort.RELEVANCE -> compareBy<RankedPlace> { if (query.wantsOpen) openRank(it.open) else 0 }
                .thenByDescending { it.score }
                .thenBy { it.place.distanceMeters ?: Double.MAX_VALUE }
                .thenBy { it.place.id }
            DiscoverySort.DISTANCE -> compareBy<RankedPlace> { it.place.distanceMeters ?: Double.MAX_VALUE }
                .thenByDescending { it.score }
                .thenBy { it.place.id }
            DiscoverySort.ALPHABETICAL -> compareBy<RankedPlace> {
                TextNormalizer.normalize(it.place.name)
            }.thenBy { it.place.id }
        }
        val limited = query.limit?.let { limit -> scored.filter { within(limit, it, anchor, device, route) } }
        // A limit nothing meets is better answered with what there is; the row shows the distance.
        return limited.orEmpty().ifEmpty { scored }
            // Geography is deliberately compared before semantics: an excellent
            // result outside an explicit city never jumps above a local result.
            .sortedWith(compareBy<RankedPlace> { it.band.ordinal }.then(withinBand))
            .take(limit)
    }

    /** Asked for an open place: known to be open, then not known, then closed and labelled as such. */
    private fun openRank(open: OpenState): Int = when (open) {
        OpenState.OPEN -> 0
        OpenState.UNKNOWN -> 1
        OpenState.CLOSED -> 2
    }

    private fun within(
        limit: ReachLimit,
        ranked: RankedPlace,
        anchor: GeoPoint?,
        device: GeoPoint?,
        route: List<GeoPoint>?,
    ): Boolean {
        val position = ranked.place.position
        val distance = route?.let { RouteCorridor.position(position, it)?.detourMeters }
            ?: (anchor ?: device)?.let { GeoMath.distanceMeters(it, position) }
            ?: return true
        return distance <= limit.reachMeters
    }

    private fun score(
        place: RoadstrPlace,
        query: NaturalPlaceQuery,
        anchor: GeoPoint?,
        device: GeoPoint?,
        now: LocalDateTime,
        route: List<GeoPoint>?,
        trip: List<GeoPoint>?,
        routeSecondsPerMeter: Double?,
        localIds: Set<String>?,
        exactIds: Set<String>?,
    ): RankedPlace? {
        if (hasNegativeAttribute(place, query)) return null
        val deviceDistance = device?.let { GeoMath.distanceMeters(it, place.position) }
        val onRoute = route?.let { RouteCorridor.position(place.position, it) }
        val travelSeconds = if (onRoute != null) {
            ArrivalPolicy.travelSeconds(onRoute.alongMeters, onRoute.offRouteMeters, routeSecondsPerMeter)
        } else {
            ArrivalPolicy.travelSecondsTo(place.position, device, trip, routeSecondsPerMeter)
        }
        val open = when {
            query.openAt != null -> query.openAt.state(place.openingHours, now)
            travelSeconds == null -> OpenNowPolicy.state(place.openingHours, now, deviceDistance)
            else -> ArrivalPolicy.state(place.openingHours, now.plusSeconds(travelSeconds.toLong()), deviceDistance)
        }
        val warning = when {
            open != OpenState.CLOSED -> null
            query.openAt != null -> OpeningWarning.CLOSED_THEN
            else -> OpeningWarning.CLOSED_ON_ARRIVAL
        }
        val distance = onRoute?.detourMeters ?: anchor?.let { GeoMath.distanceMeters(it, place.position) }
        val category = categoryMatch(place, query)
        val attributes = attributeMatch(place, query)
        val score = CATEGORY_WEIGHT * category +
            ATTRIBUTE_WEIGHT * attributes +
            DISTANCE_WEIGHT * nearness(distance) +
            OPEN_WEIGHT * openness(open) +
            COMPLETE_WEIGHT * completeness(place) +
            TERM_WEIGHT * termMatch(place, query.residualTerms)
        // Along a route what matters to the driver is how far ahead a place is.
        val shown = onRoute?.alongMeters ?: deviceDistance ?: distance
        val band = when {
            localIds != null && place.id !in localIds -> DiscoveryBand.EXTERNAL
            exactIds != null && place.id !in exactIds -> DiscoveryBand.OTHER_LOCAL
            else -> DiscoveryBand.BEST_LOCAL
        }
        return RankedPlace(
            place = place.copy(distanceMeters = shown),
            score = score,
            open = open,
            band = band,
            verifiedAttributes = query.attributes.isNotEmpty() && attributes == 1.0,
            warning = warning,
        )
    }

    private fun categoryMatch(place: RoadstrPlace, query: NaturalPlaceQuery): Double = when {
        place.category == null -> 0.0
        place.category in query.categories -> 1.0
        else -> 0.25
    }

    private fun attributeMatch(place: RoadstrPlace, query: NaturalPlaceQuery): Double {
        if (query.attributes.isEmpty()) return NEUTRAL
        return query.attributes.count { attribute ->
            place.tags[attribute.key] in attribute.values
        }.toDouble() / query.attributes.size
    }

    private fun hasNegativeAttribute(place: RoadstrPlace, query: NaturalPlaceQuery): Boolean =
        query.attributes.any { attribute -> place.tags[attribute.key] in attribute.negativeValues }

    private fun nearness(distance: Double?): Double =
        if (distance == null) NEUTRAL else 1.0 / (1.0 + distance / DISTANCE_SCALE_METERS)

    private fun openness(open: OpenState): Double = when (open) {
        OpenState.OPEN -> 1.0
        OpenState.UNKNOWN -> NEUTRAL
        OpenState.CLOSED -> 0.0
    }

    private fun completeness(place: RoadstrPlace): Double {
        val present = listOf(
            place.name.isNotEmpty(),
            place.openingHours != null,
            place.phone != null,
            place.website != null,
            place.address != null,
        ).count { it }
        return present / 5.0
    }

    private fun termMatch(place: RoadstrPlace, terms: List<String>): Double {
        val wanted = terms.map { TextNormalizer.normalize(it) }.filter { it.length >= MIN_TERM_CHARS }
        if (wanted.isEmpty()) return NEUTRAL
        val haystack = listOfNotNull(
            place.name, place.tags["brand"], place.tags["operator"], place.cuisine,
            place.tags["description"],
        ).joinToString(" ") { TextNormalizer.normalize(it) }
        return wanted.count { haystack.contains(it) }.toDouble() / wanted.size
    }

    private const val NEUTRAL = 0.5
    private const val CATEGORY_WEIGHT = 0.25
    private const val ATTRIBUTE_WEIGHT = 0.20
    private const val DISTANCE_WEIGHT = 0.30
    private const val OPEN_WEIGHT = 0.10
    private const val COMPLETE_WEIGHT = 0.05
    private const val TERM_WEIGHT = 0.10
}
