package app.roadstr.core.discovery

import app.roadstr.core.discovery.lexicon.LexiconKind
import app.roadstr.core.discovery.lexicon.LexiconRegistry
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real requests, and what the parser makes of them; see `discovery/requests.tsv`. */
class RequestCorpusTest {
    private val parser = NaturalQueryParser()

    @Test
    fun `every collected request is understood`() {
        val rows = requireNotNull(javaClass.getResource("/discovery/requests.tsv")).readText().lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }
        assertTrue(rows.size > 100)
        val wrong = rows.mapNotNull { (locale, text, meaning) ->
            val understood = describe(parser.interpret(text, locale))
            if (understood == meaning) null else "[$locale] $text\n    wanted $meaning\n    got    $understood"
        }
        assertEquals("${wrong.size} of ${rows.size} requests\n" + wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test
    fun `no language is left behind`() {
        val kinds = listOf(
            LexiconKind.COMMAND, LexiconKind.STOP, LexiconKind.ARRIVAL, LexiconKind.BEFORE_ARRIVAL, LexiconKind.OPEN_ON_ARRIVAL,
            LexiconKind.NEAR_ME, LexiconKind.ROUTE, LexiconKind.NEAR_DESTINATION,
        )
        val needs = listOf(
            PlaceCategory.TOILETS, PlaceCategory.BAKERY, PlaceCategory.CAR_REPAIR, PlaceCategory.HAIRDRESSER,
            PlaceCategory.AIRPORT, PlaceCategory.TOBACCO, PlaceCategory.STATIONERY,
        ).map { it.name } + listOf(CategoryGroup.EAT.name, CategoryGroup.DRINK.name, PlaceAttribute.DOGS.name)
        val missing = LexiconRegistry.locales.flatMap { language ->
            val entries = LexiconRegistry.ownLexicon(language).entries
            val ids = entries.mapNotNullTo(HashSet()) { it.id }
            val has = entries.mapTo(HashSet()) { it.kind }
            (kinds.filter { it !in has }.map { it.name } +
                (needs + NamedDay.entries.map { it.name } + DayOfWeek.entries.map { it.name }).filter { it !in ids })
                .map { "$language $it" }
        }
        assertEquals(emptyList<String>(), missing)
        val tested = requireNotNull(javaClass.getResource("/discovery/requests.tsv")).readText().lines()
            .filter { '\t' in it }.groupingBy { it.substringBefore('\t') }.eachCount()
        assertEquals(emptyList<String>(), LexiconRegistry.locales.filter { (tested[it] ?: 0) < 8 })
    }

    private fun describe(query: NaturalPlaceQuery): String {
        if (query.intent == QueryIntent.NAME_OR_ADDRESS) return "name=${query.classicQuery}"
        return listOfNotNull(
            places(query.categories),
            query.attributes.sorted().joinToString(" ") { it.name }.ifEmpty { null },
            query.cuisines.sorted().joinToString(" ") { it.name }.ifEmpty { null },
            place(query),
            open(query),
            query.limit?.let { limit -> limit.meters?.let { "max=%.0fm".format(Locale.ROOT, it) } ?: "max=%.0fmin".format(Locale.ROOT, limit.minutes) },
            if (query.onTheWay) "stop" else null,
        ).joinToString(" ")
    }

    private fun places(categories: List<PlaceCategory>): String {
        if (categories.isEmpty()) return "ANY"
        val group = CategoryGroup.entries.firstOrNull { PlaceCategory.members(it).toSet() == categories.toSet() }
        return if (categories.size > 1 && group != null) group.name else categories.joinToString("+") { it.name }
    }

    private fun place(query: NaturalPlaceQuery): String? = when (val location = query.location) {
        LocationConstraint.CurrentLocation -> if (query.locationExplicit) "@me" else null
        LocationConstraint.RouteCorridor -> "@route"
        LocationConstraint.Destination -> "@dest"
        LocationConstraint.MapCenter -> "@map"
        is LocationConstraint.NamedPlace -> "@in:${location.text}"
        is LocationConstraint.NearReference -> "@near:${location.text}"
    }

    private fun open(query: NaturalPlaceQuery): String? {
        val at = query.openAt
        return when {
            at != null -> "open=" + listOfNotNull(
                at.weekday?.name,
                at.daysAhead?.let { "+$it" },
                at.time?.let { time: LocalTime -> (if (at.until) "<" else "") + time + (if (at.halfDayUnknown) "?" else "") },
            ).joinToString(",")
            query.openOnArrival -> "open=arrival"
            query.openNow -> "open"
            else -> null
        }
    }
}
