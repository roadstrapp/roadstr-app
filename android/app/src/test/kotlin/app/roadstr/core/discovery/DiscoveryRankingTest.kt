package app.roadstr.core.discovery

import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.time.OpenState
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryRankingTest {
    private val device = GeoPoint(45.0, 9.0)
    private val noon = LocalDateTime.of(2026, 10, 5, 12, 0)
    private val night = LocalDateTime.of(2026, 10, 5, 3, 0)

    private fun place(
        id: String,
        dLat: Double = 0.0,
        hours: String? = null,
        name: String = "Place $id",
        tags: Map<String, String> = emptyMap(),
    ) = RoadstrPlace(
        id = id, osm = null, name = name, category = PlaceCategory.RESTAURANT,
        position = GeoPoint(device.latitude + dLat, device.longitude), address = null,
        distanceMeters = null, openingHours = hours, phone = null, website = null, cuisine = null,
        tags = tags, sources = setOf(PlaceSource.OPEN_STREET_MAP),
    )

    private fun query(
        openNow: Boolean = false,
        attributes: Set<PlaceAttribute> = emptySet(),
        terms: List<String> = emptyList(),
    ) = NaturalPlaceQuery(
        rawText = "x", locale = "en", intent = QueryIntent.FIND_PLACE,
        categories = listOf(PlaceCategory.RESTAURANT), attributes = attributes, cuisines = emptySet(),
        location = LocationConstraint.CurrentLocation, locationExplicit = false, openNow = openNow,
        residualTerms = terms, residualPlaceGuess = null, classicQuery = "x",
    )

    private fun rank(places: List<RoadstrPlace>, query: NaturalPlaceQuery, now: LocalDateTime = noon) =
        DiscoveryRanking.rank(places, query, anchor = device, device = device, now = now)

    @Test
    fun `along a route the place that costs the smaller detour comes first and shows how far ahead it is`() {
        // The road runs north from the device along the meridian; one place is far ahead on the road,
        // the other is close to the device but 3 km to the side.
        val road = (0..20).map { GeoPoint(45.0 + it * 0.01, 9.0) }
        val onRoad = place("ahead", dLat = 0.15)
        val aside = place("aside").copy(position = GeoPoint(45.0, 9.04))
        val ranked = DiscoveryRanking.rank(listOf(aside, onRoad), query(), anchor = road[10], device = device, now = noon, route = road)
        assertEquals(listOf("ahead", "aside"), ranked.map { it.place.id })
        assertEquals(16_700.0, ranked.first().place.distanceMeters!!, 100.0)
    }

    @Test
    fun `without a route nothing changes`() {
        val ranked = DiscoveryRanking.rank(listOf(place("far", 0.05), place("near", 0.001)), query(), device, device, noon, route = null)
        assertEquals(listOf("near", "far"), ranked.map { it.place.id })
    }

    @Test
    fun `nearer places come first`() {
        val ranked = rank(listOf(place("far", 0.05), place("near", 0.001), place("mid", 0.01)), query())
        assertEquals(listOf("near", "mid", "far"), ranked.map { it.place.id })
    }

    @Test
    fun `ties are broken the same way every time`() {
        val ranked = rank(listOf(place("b"), place("a"), place("c")), query())
        assertEquals(listOf("a", "b", "c"), ranked.map { it.place.id })
    }

    @Test
    fun `open now puts the open first and labels the closed instead of hiding them`() {
        val places = listOf(
            place("open", 0.003, "Mo-Su 08:00-20:00"),
            place("closed", 0.001, "Mo-Su 08:00-10:00"),
            place("unknown", 0.002),
        )
        val ranked = rank(places, query(openNow = true))
        assertEquals(listOf("open", "unknown", "closed"), ranked.map { it.place.id })
        assertEquals(listOf(null, null, OpeningWarning.CLOSED_ON_ARRIVAL), ranked.map { it.warning })
        assertEquals(OpenState.OPEN, ranked.first { it.place.id == "open" }.open)
        assertEquals(OpenState.UNKNOWN, ranked.first { it.place.id == "unknown" }.open)
    }

    @Test
    fun `without the open now ask a closed place is only ranked lower`() {
        val ranked = rank(listOf(place("closed", 0.0, "Mo-Su 08:00-10:00")), query())
        assertEquals(OpenState.CLOSED, ranked.single().open)
    }

    @Test
    fun `a place far from the device is never judged by this clock`() {
        val farAway = place("far", 3.0, "Mo-Su 08:00-10:00")
        val ranked = rank(listOf(farAway), query(openNow = true))
        assertEquals(OpenState.UNKNOWN, ranked.single().open)
    }

    @Test
    fun `an explicit no for a requested attribute excludes the place`() {
        val ranked = rank(
            listOf(
                place("yes", tags = mapOf("diet:vegan" to "yes")),
                place("no", tags = mapOf("diet:vegan" to "no")),
            ),
            query(attributes = setOf(PlaceAttribute.VEGAN)),
        )
        assertEquals(listOf("yes"), ranked.map { it.place.id })
    }

    @Test
    fun `leftover words raise a place that mentions them`() {
        val ranked = rank(
            listOf(place("a", name = "Steakhouse Manzo"), place("b", name = "Pizza Roma")),
            query(terms = listOf("manzo")),
        )
        assertEquals("a", ranked.first().place.id)
    }

    @Test
    fun `the list is capped`() {
        val many = (1..60).map { place("p$it", it * 0.0001) }
        assertEquals(25, rank(many, query()).size)
    }

    @Test
    fun `the device distance is reported even when the anchor is elsewhere`() {
        val ranked = DiscoveryRanking.rank(
            listOf(place("p", 0.01)), query(), anchor = GeoPoint(50.0, 9.0), device = device, now = noon,
        )
        assertTrue(ranked.single().place.distanceMeters!! in 1000.0..1200.0)
    }

    @Test
    fun `at night an evening only place is closed`() {
        val ranked = rank(listOf(place("p", 0.0, "Mo-Su 18:00-23:00")), query(), night)
        assertEquals(OpenState.CLOSED, ranked.single().open)
    }

    @Test
    fun `an external semantic match never outranks a local result`() {
        val local = place("local", dLat = 0.04, name = "Generic instruments")
        val external = place("external", dLat = 0.001, name = "Perfect piano shop")
        val ranked = DiscoveryRanking.rank(
            places = listOf(external, local),
            query = query(terms = listOf("piano")),
            anchor = device,
            device = device,
            now = noon,
            localIds = setOf(local.id),
        )
        assertEquals(listOf("local", "external"), ranked.map { it.place.id })
        assertEquals(DiscoveryBand.EXTERNAL, ranked.last().band)
    }

    @Test
    fun `distance and alphabetical sorting remain inside geographic bands`() {
        val alpha = place("z-local", dLat = 0.02, name = "Alpha")
        val near = place("b-local", dLat = 0.001, name = "Beta")
        val external = place("a-external", name = "Aardvark")
        val localIds = setOf(alpha.id, near.id)
        val byDistance = DiscoveryRanking.rank(
            listOf(external, alpha, near), query(), device, device, noon,
            localIds = localIds, sort = DiscoverySort.DISTANCE,
        )
        assertEquals(listOf("b-local", "z-local", "a-external"), byDistance.map { it.place.id })
        val byName = DiscoveryRanking.rank(
            listOf(external, alpha, near), query(), device, device, noon,
            localIds = localIds, sort = DiscoverySort.ALPHABETICAL,
        )
        assertEquals(listOf("z-local", "b-local", "a-external"), byName.map { it.place.id })
    }

    private val road = (0..100).map { GeoPoint(45.0 + it * 0.01, 9.0) }

    /** 0.05 s/m is 72 km/h: 0.5 degrees north, 55.7 km, is 46 minutes away. */
    private fun alongRoad(places: List<RoadstrPlace>, openNow: Boolean = true) = DiscoveryRanking.rank(
        places, query(openNow = openNow), road[50], device, noon, route = road, routeSecondsPerMeter = 0.05,
    )

    @Test
    fun `along a route the hours are read at the arrival`() {
        val ranked = alongRoad(
            listOf(
                place("shuts before", 0.5, "Mo-Su 08:00-12:44"),
                place("shuts as you sit", 0.5, "Mo-Su 08:00-12:55"),
                place("open", 0.6, "Mo-Su 08:00-20:00"),
                place("opens in time", 0.5, "Mo-Su 12:30-20:00"),
                place("no hours", 0.01),
            ),
        )
        assertEquals(setOf("open", "opens in time"), ranked.take(2).map { it.place.id }.toSet())
        assertEquals("no hours", ranked[2].place.id)
        assertEquals(setOf("shuts before", "shuts as you sit"), ranked.drop(3).map { it.place.id }.toSet())
        assertEquals(
            setOf("shuts before", "shuts as you sit"),
            ranked.filter { it.warning == OpeningWarning.CLOSED_ON_ARRIVAL }.map { it.place.id }.toSet(),
        )
    }

    @Test
    fun `a longer detour to an open place beats a near one that shuts first`() {
        val near = place("near", 0.5, "Mo-Su 08:00-12:44")
        val far = place("far", 0.5, "Mo-Su 08:00-20:00").copy(position = GeoPoint(45.5, 9.05))
        val ranked = alongRoad(listOf(near, far))
        assertEquals(listOf("far", "near"), ranked.map { it.place.id })
        assertEquals(listOf(null, OpeningWarning.CLOSED_ON_ARRIVAL), ranked.map { it.warning })
    }

    @Test
    fun `beyond the trusted radius an answer must hold in the next time zone too`() {
        // 0.95 degrees is 105.8 km, about 13:28.
        val ranked = alongRoad(
            listOf(place("all day", 0.95, "Mo-Su 08:00-20:00"), place("tight", 0.95, "Mo-Su 08:00-14:00"), place("shut", 0.95, "Mo-Su 18:00-23:00")),
        )
        assertEquals(listOf("all day", "tight", "shut"), ranked.map { it.place.id })
        assertEquals(listOf(OpenState.OPEN, OpenState.UNKNOWN, OpenState.CLOSED), ranked.map { it.open })
    }

    @Test
    fun `every search warns about a place that closes before the arrival`() {
        // 5.6 km away, about 12 minutes; it shuts at 12:20, less than a quarter of an hour later.
        val ranked = rank(listOf(place("p", 0.05, "Mo-Su 08:00-12:20"), place("near", 0.001, "Mo-Su 08:00-12:20")), query())
        assertEquals(listOf(null, OpeningWarning.CLOSED_ON_ARRIVAL), ranked.sortedBy { it.place.id }.map { it.warning })
        // During a trip, a place beside the road is reached along it, whatever was searched.
        val onTrip = DiscoveryRanking.rank(
            listOf(place("far", 0.5, "Mo-Su 08:00-12:44")), query(), device, device, noon, trip = road, routeSecondsPerMeter = 0.05,
        )
        assertEquals(OpeningWarning.CLOSED_ON_ARRIVAL, onTrip.single().warning)
    }

    @Test
    fun `a named time is what the hours are read at`() {
        val sunday = query(openNow = true).copy(openAt = OpenAt(weekday = java.time.DayOfWeek.SUNDAY))
        val ranked = rank(listOf(place("weekdays", 0.0, "Mo-Fr 08:00-20:00"), place("daily", 0.01, "Mo-Su 08:00-20:00")), sunday)
        assertEquals(listOf("daily", "weekdays"), ranked.map { it.place.id })
        assertEquals(OpeningWarning.CLOSED_THEN, ranked.last().warning)
        fun at(time: OpenAt, hours: String) = time.state(hours, noon)
        val ten = java.time.LocalTime.of(10, 0)
        assertEquals(OpenState.OPEN, at(OpenAt(time = java.time.LocalTime.of(22, 0), until = true), "Mo-Su 08:00-22:00"))
        assertEquals(OpenState.CLOSED, at(OpenAt(time = java.time.LocalTime.of(22, 0)), "Mo-Su 08:00-22:00"))
        val late = noon.withHour(22).withMinute(30)
        val tonight = OpenAt(daysAhead = 0, time = java.time.LocalTime.of(21, 0))
        assertEquals(OpenState.CLOSED, tonight.state("Mo-Su 08:00-22:00", late))
        assertEquals(OpenState.OPEN, tonight.state("Mo-Su 08:00-22:00", noon))
        val untilMidnight = OpenAt(daysAhead = 0, time = java.time.LocalTime.MIDNIGHT, until = true)
        assertEquals(OpenState.OPEN, untilMidnight.state("Mo-Su 08:00-24:00", noon))
        assertEquals(OpenState.CLOSED, untilMidnight.state("Mo-Su 08:00-22:00", noon))
        // At noon "at 10" is the evening; "tomorrow at 10" is the morning.
        assertEquals(OpenState.CLOSED, at(OpenAt(time = ten, halfDayUnknown = true), "Mo-Su 08:00-20:00"))
        assertEquals(OpenState.OPEN, at(OpenAt(daysAhead = 1, time = ten, halfDayUnknown = true), "Mo-Su 08:00-20:00"))
    }

    @Test
    fun `a limit filters unless nothing would be left`() {
        val near = place("near", 0.01)
        val far = place("far", 0.04)
        val twoKm = query().copy(limit = ReachLimit(meters = 2_000.0))
        assertEquals(listOf("near"), rank(listOf(far, near), twoKm).map { it.place.id })
        assertEquals(listOf("far"), rank(listOf(far), twoKm).map { it.place.id })
    }
}
