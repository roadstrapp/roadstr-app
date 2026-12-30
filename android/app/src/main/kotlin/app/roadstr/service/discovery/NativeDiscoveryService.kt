package app.roadstr.service.discovery

import app.roadstr.core.discovery.AreaGeocoding
import app.roadstr.core.discovery.CategoryGroup
import app.roadstr.core.discovery.Cuisine
import app.roadstr.core.discovery.DiscoveryNotice
import app.roadstr.core.discovery.DiscoveryOutcome
import app.roadstr.core.discovery.DiscoveryDeduplicator
import app.roadstr.core.discovery.DiscoveryRanking
import app.roadstr.core.discovery.DiscoveryRequest
import app.roadstr.core.discovery.DiscoveryUnavailableReason
import app.roadstr.core.discovery.GeocodedArea
import app.roadstr.core.discovery.LocationConstraint
import app.roadstr.core.discovery.NaturalPlaceQuery
import app.roadstr.core.discovery.OverpassDiscoveryQuery
import app.roadstr.core.discovery.OverpassPlaceParser
import app.roadstr.core.discovery.PlaceAttribute
import app.roadstr.core.discovery.PlaceCategory
import app.roadstr.core.discovery.PlaceDiscovery
import app.roadstr.core.discovery.QueryIntent
import app.roadstr.core.discovery.RoadstrPlace
import app.roadstr.core.discovery.RouteCorridor
import app.roadstr.core.discovery.SearchArea
import app.roadstr.core.discovery.TextNormalizer
import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.network.NetworkResponseLimit
import app.roadstr.core.network.SearchProviderProtocol
import app.roadstr.core.network.SearchResponseProtocol
import app.roadstr.service.network.NativeHttpRequestLimits
import app.roadstr.service.network.NativeSearchHttpTransport
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves the search area with Nominatim and fetches matching OpenStreetMap places from
 * Overpass. Optional follow-up queries can widen the search while retaining earlier results.
 */
class NativeDiscoveryService(
    private val transport: NativeSearchHttpTransport,
    private val networkAvailable: () -> Boolean = { true },
    private val overpassMirrors: List<String> = SearchProviderProtocol.overpassMirrors,
    private val nominatimPacer: HostPacer = HostPacer(NOMINATIM_SPACING_MILLIS),
    private val areaCache: TtlCache<String, List<GeocodedArea>> = TtlCache(32, AREA_TTL_MILLIS),
    private val overpassCache: TtlCache<String, List<Map<String, Any?>>> = TtlCache(16, OVERPASS_TTL_MILLIS),
) : PlaceDiscovery {
    private val preferredMirror = AtomicInteger(0)

    init {
        require(overpassMirrors.isNotEmpty()) { "At least one Overpass mirror is required" }
    }

    override suspend fun discover(request: DiscoveryRequest): DiscoveryOutcome {
        if (request.query.intent != QueryIntent.FIND_PLACE) return DiscoveryOutcome.NotApplicable
        if (!networkAvailable()) {
            return DiscoveryOutcome.Unavailable(DiscoveryUnavailableReason.OFFLINE_NO_INDEX)
        }
        return try {
            val notices = LinkedHashSet<DiscoveryNotice>()
            val area = resolveArea(request, notices) ?: return DiscoveryOutcome.NotApplicable
            search(request, area, notices)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (unavailable: DiscoveryProviderUnavailable) {
            DiscoveryOutcome.Unavailable(unavailable.reason)
        } catch (_: Exception) {
            DiscoveryOutcome.Unavailable(DiscoveryUnavailableReason.NETWORK_ERROR)
        }
    }

    private suspend fun search(
        request: DiscoveryRequest,
        start: SearchArea,
        notices: MutableSet<DiscoveryNotice>,
    ): DiscoveryOutcome {
        val exact = exactTerms(request.query)
        val loose = looseTerms(request.query)
        val exactLocal = fetch(request, start, exact)
        val needsLoosePass = loose != exact
        val looseLocal = if (needsLoosePass) {
            optionalFetch(request, start, loose).orEmpty()
        } else {
            emptyList()
        }
        val local = DiscoveryDeduplicator.merge(exactLocal + looseLocal)

        // An administrative relation is the one area type whose membership is
        // proven by Overpass. A bounded fallback pass supplies a clearly
        // separated external band; it never replaces or outranks local POIs.
        val external = if (start is SearchArea.AdminArea && local.size < EXTERNAL_LOOKUP_BELOW) {
            optionalFetch(request, start.fallback, loose).orEmpty()
        } else {
            emptyList()
        }
        var area = start
        var combined = DiscoveryDeduplicator.merge(local + external)

        // Automatic widening remains only for implicit proximity searches.
        // Explicit map/city contexts keep the exact area the person selected.
        val circle = start as? SearchArea.Circle
        val wideRadius = if (request.query.payments.isEmpty()) WIDE_RADIUS_METERS else SPARSE_RADIUS_METERS
        if (
            combined.size < MIN_RESULTS &&
            circle != null &&
            request.query.limit == null &&
            (
                !request.query.locationExplicit ||
                    request.query.location == LocationConstraint.CurrentLocation
            ) &&
            circle.radiusMeters < wideRadius
        ) {
            val widerArea = SearchArea.Circle(circle.center, wideRadius)
            optionalFetch(request, widerArea, loose)?.let { wider ->
                area = widerArea
                notices += DiscoveryNotice.WIDENED
                combined = DiscoveryDeduplicator.merge(combined + wider)
            }
        }
        if (local.isEmpty() && external.isNotEmpty()) notices += DiscoveryNotice.AREA_FALLBACK
        return outcome(
            request = request,
            area = area,
            places = combined,
            notices = notices,
            localIds = local.mapTo(hashSetOf()) { it.id },
            exactIds = exactLocal.mapTo(hashSetOf()) { it.id }.takeIf { needsLoosePass },
        )
    }

    private suspend fun outcome(
        request: DiscoveryRequest,
        area: SearchArea,
        places: List<RoadstrPlace>,
        notices: MutableSet<DiscoveryNotice>,
        localIds: Set<String>?,
        exactIds: Set<String>?,
    ): DiscoveryOutcome {
        val query = request.query
        val ranked = withContext(Dispatchers.Default) {
            DiscoveryRanking.rank(
                places = places,
                query = query,
                anchor = area.center,
                device = request.device,
                now = request.now,
                route = (area as? SearchArea.Corridor)?.let { rankingRoute(request, aheadMeters(request)) ?: it.points },
                trip = rankingRoute(request, RouteCorridor.SPARSE_AHEAD_METERS),
                routeSecondsPerMeter = request.routeSecondsPerMeter,
                localIds = localIds,
                exactIds = exactIds,
            )
        }
        if (query.attributes.isNotEmpty() && ranked.size < FEW_TAGGED_BELOW) {
            notices += DiscoveryNotice.FEW_TAGGED
        }
        if (query.wantsOpen && ranked.any { it.open == app.roadstr.core.time.OpenState.UNKNOWN }) {
            notices += DiscoveryNotice.OPEN_HOURS_UNKNOWN
        }
        return if (ranked.isEmpty()) {
            DiscoveryOutcome.Empty(notices)
        } else {
            DiscoveryOutcome.Found(ranked, notices, area)
        }
    }

    private suspend fun resolveArea(
        request: DiscoveryRequest,
        notices: MutableSet<DiscoveryNotice>,
    ): SearchArea? {
        val query = request.query
        val guess = query.residualPlaceGuess
        if (!query.locationExplicit && guess != null) {
            guarded { geocodeNamed(request, guess, emptyList(), strict = true) }?.let { return it }
        }
        // "Open when I get there" or "add a stop" during a trip, with no other place named, means on the way.
        if ((query.openOnArrival || query.onTheWay) && !query.locationExplicit) {
            routeCorridor(request)?.let {
                notices += DiscoveryNotice.ROUTE_AHEAD
                return it
            }
        }
        return when (val location = query.location) {
            LocationConstraint.CurrentLocation -> around(request.device ?: request.mapCenter, radius(query))
            LocationConstraint.MapCenter -> around(request.mapCenter ?: request.device)
            LocationConstraint.Destination -> around(request.destination ?: request.device)
            LocationConstraint.RouteCorridor -> routeArea(request, notices)
            is LocationConstraint.NamedPlace ->
                geocodeNamed(request, location.text, location.alternatives, strict = false)
            is LocationConstraint.NearReference -> referenceArea(request, location)
        }
    }

    /** The stretch of the route still ahead; without a usable route the search stays around the user and says so. */
    private suspend fun routeArea(request: DiscoveryRequest, notices: MutableSet<DiscoveryNotice>): SearchArea? {
        val corridor = routeCorridor(request)
        if (corridor != null) {
            notices += DiscoveryNotice.ROUTE_AHEAD
            return corridor
        }
        notices += DiscoveryNotice.ROUTE_UNSUPPORTED
        return around(request.device ?: request.mapCenter)
    }

    private suspend fun routeCorridor(request: DiscoveryRequest): SearchArea.Corridor? {
        val from = request.device ?: request.mapCenter ?: return null
        val sparse = request.query.payments.isNotEmpty()
        return withContext(Dispatchers.Default) {
            RouteCorridor.ahead(
                route = request.route,
                from = from,
                aheadMeters = aheadMeters(request),
                bufferMeters = bufferMeters(request.query),
                maxVertices = if (sparse) RouteCorridor.SPARSE_VERTICES else RouteCorridor.DEFAULT_VERTICES,
            )
        }
    }

    private fun aheadMeters(request: DiscoveryRequest): Double =
        if (request.query.payments.isEmpty()) RouteCorridor.DEFAULT_AHEAD_METERS else RouteCorridor.SPARSE_AHEAD_METERS

    /** The query line is coarse on a long trip; distances and arrival times need a finer one. */
    private fun rankingRoute(request: DiscoveryRequest, aheadMeters: Double): List<GeoPoint>? {
        val from = request.device ?: request.mapCenter ?: return null
        val line = RouteCorridor.lineAhead(request.route, from, aheadMeters)
        return line?.let { RouteCorridor.simplify(it, RANKING_VERTICES).points }
    }

    private fun around(point: GeoPoint?, radiusMeters: Int = DEFAULT_RADIUS_METERS): SearchArea? =
        point?.let { SearchArea.Circle(it, radiusMeters) }

    /** "Within 20 km" looks that far; a shorter limit only filters, so that something near can still be shown. */
    private fun radius(query: NaturalPlaceQuery): Int =
        query.limit?.reachMeters?.coerceIn(DEFAULT_RADIUS_METERS.toDouble(), SearchArea.MAX_RADIUS_METERS.toDouble())
            ?.toInt() ?: DEFAULT_RADIUS_METERS

    /** A detour is out and back, so half of it is the distance to the side. */
    private fun bufferMeters(query: NaturalPlaceQuery): Int {
        if (query.payments.isNotEmpty()) return RouteCorridor.SPARSE_BUFFER_METERS
        val wanted = (query.limit?.reachMeters ?: 0.0) / 2
        return wanted.coerceIn(RouteCorridor.DEFAULT_BUFFER_METERS.toDouble(), SearchArea.MAX_BUFFER_METERS.toDouble()).toInt()
    }

    private suspend fun geocodeNamed(
        request: DiscoveryRequest,
        text: String,
        alternatives: List<String>,
        strict: Boolean,
    ): SearchArea? {
        for (candidate in listOf(text) + alternatives) {
            val areas = geocode(request, candidate)
            val chosen = AreaGeocoding.choose(areas, candidate, strict) ?: continue
            return AreaGeocoding.toSearchArea(chosen)
        }
        return null
    }

    private suspend fun referenceArea(
        request: DiscoveryRequest,
        reference: LocationConstraint.NearReference,
    ): SearchArea? {
        val point = if (reference.generic && reference.category != null) {
            nearestOfCategory(request, reference)
        } else {
            geocode(request, reference.text).let { AreaGeocoding.chooseAny(it, reference.text)?.center }
        }
        return point?.let { SearchArea.Circle(it, REFERENCE_RADIUS_METERS) }
    }

    private suspend fun nearestOfCategory(
        request: DiscoveryRequest,
        reference: LocationConstraint.NearReference,
    ): GeoPoint? {
        val origin = request.device ?: request.mapCenter ?: return null
        val category = requireNotNull(reference.category)
        val elements = overpass(
            OverpassDiscoveryQuery.build(
                listOf(category), emptySet(), emptySet(),
                SearchArea.Circle(origin, DEFAULT_RADIUS_METERS), limit = REFERENCE_LIMIT,
            ),
        )
        val places = OverpassPlaceParser.parse(elements, origin, request.languageCode)
        return places.minByOrNull { it.distanceMeters ?: Double.MAX_VALUE }?.position
    }

    private suspend fun geocode(request: DiscoveryRequest, text: String): List<GeocodedArea> {
        val near = request.device ?: request.mapCenter
        val biasCell = near?.let {
            floor(it.latitude * 4).toInt().toString() + "," + floor(it.longitude * 4).toInt()
        }.orEmpty()
        val key = TextNormalizer.normalize(text) + "|" + request.languageCode + "|" + biasCell
        areaCache.get(key)?.let { return it }
        val call = AreaGeocoding.request(text, request.languageCode, near) ?: return emptyList()
        val response = guarded {
            nominatimPacer.paced { transport.execute(call, NOMINATIM_LIMITS) }
        }
        if (response == null) throw unavailableNow()
        if (response.statusCode != HTTP_OK) {
            throw DiscoveryProviderUnavailable(DiscoveryUnavailableReason.PROVIDER_UNAVAILABLE)
        }
        return AreaGeocoding.parse(response.bodyUtf8).also { areaCache.put(key, it) }
    }

    /** What one Overpass query asks for, apart from where. */
    private data class Terms(
        val categories: List<PlaceCategory>,
        val attributes: Set<PlaceAttribute>,
        val cuisines: Set<Cuisine>,
    )

    private fun exactTerms(query: NaturalPlaceQuery) = Terms(query.categories, query.attributes, query.cuisines)

    /**
     * The second, wider question. An untagged restaurant may well have vegan dishes, so those
     * conditions are dropped; an untagged café does not take Bitcoin, so a way of paying stays and
     * the kind of place is relaxed instead: another place to eat or drink that does take it.
     */
    private fun looseTerms(query: NaturalPlaceQuery): Terms {
        if (query.payments.isEmpty()) return Terms(query.categories, emptySet(), emptySet())
        val refreshments = PlaceCategory.members(CategoryGroup.EAT) + PlaceCategory.members(CategoryGroup.DRINK)
        val categories = if (query.categories.any { it in refreshments }) {
            (query.categories + refreshments).distinct().sorted()
        } else {
            query.categories
        }
        return Terms(categories, query.payments, emptySet())
    }

    private suspend fun fetch(
        request: DiscoveryRequest,
        area: SearchArea,
        terms: Terms,
    ): List<RoadstrPlace> {
        val text = OverpassDiscoveryQuery.build(
            categories = terms.categories,
            attributes = terms.attributes,
            cuisines = terms.cuisines,
            area = area,
            limit = if (request.query.payments.isEmpty()) DISCOVERY_RESULT_LIMIT else SPARSE_RESULT_LIMIT,
        )
        val elements = overpass(text)
        val origin = request.device ?: area.center
        return OverpassPlaceParser.parse(elements, origin, request.languageCode)
    }

    /** A widening/fallback pass may fail without hiding already verified local results. */
    private suspend fun optionalFetch(
        request: DiscoveryRequest,
        area: SearchArea,
        terms: Terms,
    ): List<RoadstrPlace>? = try {
        fetch(request, area, terms)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: DiscoveryProviderUnavailable) {
        null
    }

    /** One Overpass query through the mirrors, trying the next one when a mirror fails. */
    private suspend fun overpass(query: String): List<Map<String, Any?>> {
        overpassCache.get(query)?.let { return it }
        val first = Math.floorMod(preferredMirror.get(), overpassMirrors.size)
        for (offset in overpassMirrors.indices) {
            val index = (first + offset) % overpassMirrors.size
            val call = SearchProviderProtocol.overpass(overpassMirrors[index], query)
            val response = guarded { transport.execute(call, OVERPASS_LIMITS) }
            if (response?.statusCode == HTTP_OK) {
                val answer = guarded { SearchResponseProtocol.parseOverpassAnswer(response.bodyUtf8) }
                val elements = answer?.elements
                if (elements != null && (answer.remark == null || elements.isNotEmpty())) {
                    preferredMirror.set(index)
                    overpassCache.put(query, elements)
                    return elements
                }
            }
            preferredMirror.compareAndSet(index, (index + 1) % overpassMirrors.size)
        }
        throw unavailableNow()
    }

    private fun unavailableNow() = DiscoveryProviderUnavailable(
        if (networkAvailable()) DiscoveryUnavailableReason.PROVIDER_UNAVAILABLE
        else DiscoveryUnavailableReason.NETWORK_ERROR,
    )

    private suspend fun <T> guarded(block: suspend () -> T): T? = try {
        block()
    } catch (failure: CancellationException) {
        throw failure
    } catch (_: Exception) {
        null
    }

    companion object {
        const val NOMINATIM_SPACING_MILLIS = 1_100L
        const val AREA_TTL_MILLIS = 24L * 60 * 60 * 1000
        const val OVERPASS_TTL_MILLIS = 5L * 60 * 1000
        private const val DISCOVERY_RESULT_LIMIT = OverpassDiscoveryQuery.DEFAULT_LIMIT * 2
        const val DEFAULT_RADIUS_METERS = 5_000
        const val WIDE_RADIUS_METERS = 12_000

        /** Places that take Bitcoin are few: look as far as a deliberate drive. */
        const val SPARSE_RADIUS_METERS = 30_000
        private const val SPARSE_RESULT_LIMIT = 400
        private const val RANKING_VERTICES = 600
        const val REFERENCE_RADIUS_METERS = 1_500
        const val REFERENCE_LIMIT = 20
        const val MIN_RESULTS = 3
        const val EXTERNAL_LOOKUP_BELOW = 10
        const val FEW_TAGGED_BELOW = 3
        private const val HTTP_OK = 200

        val NOMINATIM_LIMITS = NativeHttpRequestLimits(
            timeoutMillis = 5_000L,
            maxResponseBytes = NetworkResponseLimit.Route.bytes,
        )
        val OVERPASS_LIMITS = NativeHttpRequestLimits(
            // The Overpass QL timeout is 12 s; leave time for the server to
            // return that answer instead of cutting the socket off first.
            timeoutMillis = 15_000L,
            maxResponseBytes = NetworkResponseLimit.AreaQuery.bytes,
        )
    }
}

private class DiscoveryProviderUnavailable(val reason: DiscoveryUnavailableReason) : RuntimeException()
