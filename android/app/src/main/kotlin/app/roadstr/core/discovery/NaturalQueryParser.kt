package app.roadstr.core.discovery

import app.roadstr.core.discovery.lexicon.Lexicon
import app.roadstr.core.discovery.lexicon.LexiconKind
import app.roadstr.core.discovery.lexicon.LexiconRegistry
import java.time.DayOfWeek

/**
 * Rule-based interpreter: finds the vocabulary phrases of a typed query, splits
 * off a location clause, and says whether the rest is a place search.
 *
 * It decides nothing about the network. When it does not recognise a category,
 * an attribute or a cuisine the query is returned as a name or address and the
 * existing search runs unchanged.
 */
class NaturalQueryParser(
    private val lexicons: (String) -> Lexicon = LexiconRegistry::forLocale,
) : QueryInterpreter {
    override fun interpret(rawText: String, locale: String): NaturalPlaceQuery {
        val text = rawText.trim().take(MAX_QUERY_CHARS)
        val tokens = TextNormalizer.tokenize(text)
        val lexicon = lexicons(locale)
        val marks = withoutStreetNames(tokens, scan(tokens, lexicon))
        return QueryAnalysis(text, locale, tokens, marks, lexicon.scriptless).build()
    }

    private fun scan(tokens: List<TextToken>, lexicon: Lexicon): List<Mark> {
        val words = tokens.map { it.text }
        val marks = ArrayList<Mark>()
        var index = 0
        while (index < words.size) {
            val match = lexicon.longestMatch(words, index)
            if (match == null) {
                index++
            } else {
                marks += Mark(index, index + match.length, match.entry.kind, match.entry.id)
                index += match.length
            }
        }
        return marks
    }

    /** "Via del Forno 8", "Station Road": a kind of place inside a street's name is not asked for. */
    private fun withoutStreetNames(tokens: List<TextToken>, marks: List<Mark>): List<Mark> {
        fun isPlain(index: Int) = index in tokens.indices && marks.none { index in it.start until it.end }
        return marks.filterNot { mark ->
            if (mark.kind != LexiconKind.CATEGORY || mark.id == PlaceCategory.PARKING.name) return@filterNot false
            if (isPlain(mark.end) && tokens[mark.end].text in streetEndings) return@filterNot true
            var before = mark.start - 1
            while (before >= 0 && tokens[before].text in streetLinks) before--
            isPlain(before) && tokens[before].text in streetBeginnings
        }
    }

    companion object {
        const val MAX_QUERY_CHARS = 200
    }
}

private data class Mark(val start: Int, val end: Int, val kind: LexiconKind, val id: String?)

private val connectorKinds = setOf(
    LexiconKind.NEAR_ME,
    LexiconKind.HERE,
    LexiconKind.OPEN_NOW,
    LexiconKind.OPEN_ON_ARRIVAL,
    LexiconKind.ARRIVAL,
    LexiconKind.BEFORE_ARRIVAL,
    LexiconKind.NEAR_DESTINATION,
    LexiconKind.ROUTE,
)
private val placeStopKinds = setOf(
    LexiconKind.CATEGORY,
    LexiconKind.GROUP,
    LexiconKind.ATTRIBUTE,
    LexiconKind.CUISINE,
)
private val openKinds = setOf(LexiconKind.OPEN_NOW, LexiconKind.OPEN, LexiconKind.OPEN_ON_ARRIVAL)
private val commandKinds = setOf(LexiconKind.COMMAND, LexiconKind.STOP)
private val clauseKinds = setOf(
    LexiconKind.IN,
    LexiconKind.IN_AFTER,
    LexiconKind.NEAR,
    LexiconKind.NEAR_AFTER,
    LexiconKind.NEAR_BOTH,
)
private val referenceKinds = setOf(
    LexiconKind.NEAR,
    LexiconKind.NEAR_AFTER,
    LexiconKind.NEAR_BOTH,
)

private fun wordSet(list: String): Set<String> = list.split(' ', '\n').filter { it.isNotBlank() }
    .mapTo(HashSet()) { TextNormalizer.normalize(it) }

private val streetBeginnings = wordSet(
    """via viale vicolo piazza piazzale piazzetta corso rue avenue boulevard impasse calle avenida plaza paseo rua
    praça travessa ulica ulice ul улица ул площадь проспект переулок площад булевард strada bulevardul calea piața
    οδός πλατεία λεωφόρος trg náměstí námestie plac aleja triq sráid""",
)
private val streetLinks = wordSet("di del della dei delle degli dello dell al alla de la le les du des d l do da dos das el los las")
private val streetEndings = wordSet(
    """street st road rd lane ln avenue ave drive way square utca út útja tér katu gatan gata vägen väg vej gade
    straat laan plein strasse straße platz weg gasse gatvė iela tänav ulica""",
)

private class QueryAnalysis(
    private val text: String,
    private val locale: String,
    private val tokens: List<TextToken>,
    private val marks: List<Mark>,
    private val scriptless: Boolean,
) {
    private val maxPlaceTokens = if (scriptless) 12 else 6
    private val maxGuessTokens = if (scriptless) 6 else 3
    private val cover = arrayOfNulls<Mark>(tokens.size)
    private val taken = BooleanArray(tokens.size)
    private val strippedFromClassic = BooleanArray(tokens.size)
    private var nearMe = false
    private var openNow = false
    private var openOnArrival = false
    private var onTheWay = marks.any { it.kind == LexiconKind.STOP }
    private var weekday: DayOfWeek? = null
    private var namedDay: NamedDay? = null
    private var clock: QuantityReader.Clock? = null
    private var limit: ReachLimit? = null
    private val asksOpen = marks.any { it.kind in openKinds }
    private var nearDestination = false
    private var route = false
    private var clause: LocationConstraint? = null

    init {
        for (mark in marks) for (i in mark.start until mark.end) cover[i] = mark
    }

    fun build(): NaturalPlaceQuery {
        takeCommands()
        takeQuantities()
        takeConnectors()
        takeDays()
        takeLocationClause()
        val head = readHead()
        val categories = resolveCategories(head)
        val findable = categories.isNotEmpty() || asksOnlyForPayment(head)
        val intent = if (findable) QueryIntent.FIND_PLACE else QueryIntent.NAME_OR_ADDRESS
        val explicit = clause != null || route || nearDestination || nearMe
        return NaturalPlaceQuery(
            rawText = text,
            locale = locale,
            intent = intent,
            categories = categories,
            attributes = head.attributes,
            cuisines = head.cuisines,
            location = clause ?: defaultLocation(),
            locationExplicit = explicit,
            openNow = openNow,
            residualTerms = head.residual.map { spanText(it) },
            residualPlaceGuess = placeGuess(head, intent, clause),
            classicQuery = classicQuery(),
            openOnArrival = openOnArrival,
            openAt = openAt(),
            limit = limit,
            onTheWay = onTheWay,
        )
    }

    private fun defaultLocation(): LocationConstraint = when {
        route -> LocationConstraint.RouteCorridor
        nearDestination -> LocationConstraint.Destination
        else -> LocationConstraint.CurrentLocation
    }

    /** The commands and courtesies a query starts with: "please take me to the" leaves "the …". */
    private fun takeCommands() {
        var index = 0
        var end = 0
        while (index < tokens.size) {
            val mark = cover[index] ?: break
            if (mark.kind in commandKinds) end = mark.end else if (mark.kind != LexiconKind.FILLER) break
            index = mark.end
        }
        // Japanese says it last: "東京タワーまで案内して".
        var tail = tokens.size
        while (scriptless && tail > end) {
            val mark = cover[tail - 1]?.takeIf { it.kind in commandKinds || it.kind == LexiconKind.FILLER } ?: break
            tail = mark.start
        }
        while (tail < tokens.size && cover[tail]?.kind == LexiconKind.FILLER) tail++
        if (tail <= end) return
        for (i in (0 until end) + (tail until tokens.size)) {
            taken[i] = true
            strippedFromClassic[i] = true
        }
    }

    /** Hours count only next to a word for open; distances and durations only with their unit. */
    private fun takeQuantities() {
        // "24 hours" is an attribute, "10 minutes" is not one.
        val reader = QuantityReader(text, tokens, asksOpen) { cover[it]?.kind == LexiconKind.ATTRIBUTE }
        reader.limit()?.let {
            limit = it.limit
            for (i in it.range) taken[i] = true
        }
        if (!asksOpen) return
        reader.clock()?.takeIf { found -> found.range.none { taken[it] } }?.let {
            clock = it
            for (i in it.range) taken[i] = true
        }
    }

    /** A weekday is also a name ("Ruby Tuesday"), so it counts only when something should be open. */
    private fun takeDays() {
        for (mark in marks) {
            if (taken[mark.start]) continue
            when (mark.kind) {
                LexiconKind.WEEKDAY -> if (asksOpen) weekday = DayOfWeek.valueOf(requireNotNull(mark.id)) else continue
                LexiconKind.DAY -> namedDay = NamedDay.valueOf(requireNotNull(mark.id))
                LexiconKind.OPEN -> openNow = true
                else -> continue
            }
            take(mark)
        }
    }

    private fun openAt(): OpenAt? {
        val day = namedDay
        val hour = clock
        if (weekday == null && day == null && hour == null) return null
        // "Open today" with nothing else is what "open now" already answers better.
        if (weekday == null && hour == null && day == NamedDay.TODAY) return null
        val halfDay = hour?.halfDayUnknown == true
        val tonight = day == NamedDay.TONIGHT
        return OpenAt(
            weekday = weekday,
            daysAhead = day?.daysAhead,
            // "Tonight at 9" is 21:00 whatever the time is now.
            time = (hour?.time ?: day?.time)?.let { if (tonight && halfDay) it.plusHours(12) else it },
            halfDayUnknown = halfDay && !tonight,
            until = hour?.until == true,
        )
    }

    private fun takeConnectors() {
        for (mark in marks) {
            if (mark.kind !in connectorKinds || taken[mark.start]) continue
            when (mark.kind) {
                LexiconKind.NEAR_ME, LexiconKind.HERE -> nearMe = true
                LexiconKind.OPEN_NOW -> openNow = true
                LexiconKind.OPEN_ON_ARRIVAL -> {
                    openNow = true
                    openOnArrival = true
                }
                LexiconKind.ARRIVAL -> if (asksOpen) openOnArrival = true
                LexiconKind.BEFORE_ARRIVAL -> if (asksOpen) openOnArrival = true else onTheWay = true
                LexiconKind.NEAR_DESTINATION -> nearDestination = true
                else -> route = true
            }
            take(mark, strip = mark.kind != LexiconKind.HERE || mark.end == tokens.size)
        }
    }

    private fun take(mark: Mark, strip: Boolean = false) {
        for (i in mark.start until mark.end) {
            taken[i] = true
            if (strip) strippedFromClassic[i] = true
        }
    }

    private fun takeLocationClause() {
        val inMarks = marks.filter { it.kind == LexiconKind.IN }
        val nearKinds = setOf(LexiconKind.NEAR, LexiconKind.NEAR_BOTH)
        val nearMarks = marks.filter { it.kind in nearKinds }.asReversed()
        val suffixKinds = setOf(LexiconKind.IN_AFTER, LexiconKind.NEAR_AFTER)
        val suffix = marks.filter { it.kind in suffixKinds }
        for (mark in inMarks + nearMarks + suffix) {
            if (clause != null || taken[mark.start]) continue
            takeClauseAround(mark)
        }
        for (mark in marks) {
            if (mark.kind in clauseKinds && !taken[mark.start]) take(mark)
        }
    }

    private fun takeClauseAround(mark: Mark) {
        val reference = mark.kind in referenceKinds
        val range = clauseRange(mark, reference)
        // "Add a stop at a petrol station": the station is what is searched for, not a landmark.
        if (reference && onTheWay && range != null && !namesAnythingOutside(range)) {
            take(mark, strip = true)
            return
        }
        if (range == null || (reference && isOnlyTheHeadNoun(range, mark))) {
            if (reference) {
                nearMe = true
                take(mark, strip = true)
            }
            return
        }
        val placeText = spanText(range)
        clause = if (reference) {
            LocationConstraint.NearReference(placeText, referenceCategory(range), isGeneric(range))
        } else {
            LocationConstraint.NamedPlace(placeText, alternativeReadings(mark, range))
        }
        take(mark)
        for (i in range) taken[i] = true
    }

    /** Shorter readings of a place that holds more than one "in": the text after each later one. */
    private fun alternativeReadings(first: Mark, range: IntRange): List<String> {
        val placeText = spanText(range)
        val readings = LinkedHashSet<String>()
        for (other in marks) {
            if (other.kind != LexiconKind.IN || other.start <= first.end - 1) continue
            if (other.end > range.last) continue
            val tail = trimFillers(other.end..range.last) ?: continue
            readings += spanText(tail)
        }
        readings.remove(placeText)
        return readings.toList()
    }

    /**
     * "<thing> nearby" in a postposition language: when the words before the marker are only the
     * category being searched for, nothing else names a reference place, so it means "near me".
     */
    private fun isOnlyTheHeadNoun(range: IntRange, marker: Mark): Boolean {
        val before = marker.kind == LexiconKind.NEAR_AFTER || marker.kind == LexiconKind.NEAR_BOTH
        if (!before || range.last >= marker.start) return false
        return marks.any { it.kind in placeStopKinds && it.start in range } && !namesAnythingOutside(range)
    }

    private fun namesAnythingOutside(range: IntRange): Boolean =
        marks.any { it.kind in placeStopKinds && it.start !in range && !taken[it.start] }

    private fun clauseRange(mark: Mark, reference: Boolean): IntRange? = when (mark.kind) {
        LexiconKind.IN_AFTER, LexiconKind.NEAR_AFTER -> placeRange(mark, true, reference)
        LexiconKind.NEAR_BOTH -> placeRange(mark, false, true) ?: placeRange(mark, true, true)
        else -> placeRange(mark, false, reference)
    }

    /** The tokens that name the place next to a marker, trimmed of filler words. */
    private fun placeRange(mark: Mark, before: Boolean, reference: Boolean): IntRange? {
        val raw = if (before) {
            rangeBefore(mark.start, reference)
        } else {
            rangeAfter(mark.end, reference, allowIn = mark.kind == LexiconKind.IN)
        }
        val trimmed = trimFillers(raw) ?: return null
        return if (trimmed.count() > maxPlaceTokens) null else trimmed
    }

    private fun rangeAfter(from: Int, reference: Boolean, allowIn: Boolean): IntRange {
        var end = from
        while (end < tokens.size && !isStop(end, reference, allowIn)) end++
        return from until end
    }

    private fun rangeBefore(until: Int, reference: Boolean): IntRange {
        var start = until
        var collected = 0
        while (start > 0 && !isStop(start - 1, reference, false)) {
            val mark = cover[start - 1]
            val headNoun = mark != null && mark.kind in placeStopKinds
            if (collected > 0 && headNoun) break
            start = mark?.start ?: (start - 1)
            collected++
        }
        return start until until
    }

    private fun isStop(index: Int, reference: Boolean, allowIn: Boolean): Boolean {
        if (taken[index]) return true
        val mark = cover[index] ?: return false
        if (mark.kind == LexiconKind.IN && allowIn) return false
        if (mark.kind in clauseKinds) return true
        return !reference && mark.kind in placeStopKinds
    }

    private fun trimFillers(range: IntRange): IntRange? {
        var start = range.first
        var end = range.last
        while (start <= end && isFiller(start)) start++
        while (end >= start && isFiller(end)) end--
        return if (start > end) null else start..end
    }

    private fun isFiller(index: Int): Boolean = cover[index]?.kind == LexiconKind.FILLER

    /** True when every word of the range is a category or filler word. */
    private fun isGeneric(range: IntRange): Boolean = range.all { index ->
        val kind = cover[index]?.kind
        kind == LexiconKind.CATEGORY || kind == LexiconKind.FILLER
    }

    private fun referenceCategory(range: IntRange): PlaceCategory? {
        for (i in range) {
            val mark = cover[i] ?: continue
            if (mark.kind == LexiconKind.CATEGORY && mark.start == i) {
                return PlaceCategory.valueOf(requireNotNull(mark.id))
            }
        }
        return null
    }

    private class Head {
        val categories = LinkedHashSet<PlaceCategory>()
        val attributes = LinkedHashSet<PlaceAttribute>()
        val cuisines = LinkedHashSet<Cuisine>()
        val residual = ArrayList<IntRange>()
        var firstMarkStart = Int.MAX_VALUE
        var lastMarkEnd = 0
    }

    private fun readHead(): Head {
        val head = Head()
        var index = 0
        while (index < tokens.size) {
            val mark = cover[index]
            index = when {
                taken[index] -> index + 1
                mark == null -> {
                    head.residual += index..index
                    index + 1
                }
                mark.kind == LexiconKind.WEEKDAY -> {
                    head.residual += mark.start until mark.end
                    mark.end
                }
                else -> {
                    absorb(head, mark)
                    mark.end
                }
            }
        }
        return head
    }

    private fun absorb(head: Head, mark: Mark) {
        val id = mark.id
        when (mark.kind) {
            LexiconKind.CATEGORY -> head.categories += PlaceCategory.valueOf(requireNotNull(id))
            LexiconKind.GROUP -> head.categories += PlaceCategory.members(CategoryGroup.valueOf(requireNotNull(id)))
            LexiconKind.ATTRIBUTE -> head.attributes += PlaceAttribute.valueOf(requireNotNull(id))
            LexiconKind.CUISINE -> head.cuisines += Cuisine.valueOf(requireNotNull(id))
            else -> return
        }
        head.firstMarkStart = minOf(head.firstMarkStart, mark.start)
        head.lastMarkEnd = mark.end
    }

    private fun resolveCategories(head: Head): List<PlaceCategory> {
        val result = LinkedHashSet(head.categories)
        if (result.isEmpty()) {
            if (head.cuisines.isNotEmpty()) result += PlaceCategory.members(CategoryGroup.EAT)
            for (attribute in head.attributes) result += impliedBy(attribute)
        }
        return result.toList()
    }

    /**
     * "Bitcoin" on its own asks for any kind of place that takes it. The Lightning words are also
     * names and abbreviations ("Lightning Ridge", "12 Oak Ln"), so any other word leaves them alone.
     */
    private fun asksOnlyForPayment(head: Head): Boolean =
        PlaceAttribute.BITCOIN in head.attributes ||
            (PlaceAttribute.LIGHTNING in head.attributes && head.residual.isEmpty())

    private fun impliedBy(attribute: PlaceAttribute): List<PlaceCategory> {
        attribute.impliedCategory?.let { return listOf(it) }
        return attribute.impliedGroup?.let { PlaceCategory.members(it) } ?: emptyList()
    }

    private fun placeGuess(head: Head, intent: QueryIntent, clause: LocationConstraint?): String? {
        if (intent != QueryIntent.FIND_PLACE || clause != null) return null
        val trailing = head.residual.filter { it.first >= head.lastMarkEnd }
        val leading = head.residual.filter { it.last < head.firstMarkStart }
        val group = if (trailing.isNotEmpty()) trailing else leading
        if (group.isEmpty() || group.size > maxGuessTokens) return null
        val contiguous = group.zipWithNext().all { (a, b) -> b.first - a.last == 1 }
        return if (contiguous) spanText(group.first().first..group.last().last) else null
    }

    private fun spanText(range: IntRange): String =
        text.substring(tokens[range.first].rawStart, tokens[range.last].rawEnd).trim()

    private fun classicQuery(): String {
        val builder = StringBuilder()
        var cursor = 0
        for (i in tokens.indices) {
            if (!strippedFromClassic[i]) continue
            builder.append(text, cursor, tokens[i].rawStart)
            cursor = tokens[i].rawEnd
        }
        builder.append(text, cursor, text.length)
        val joined = builder.toString().replace(Regex("\\s+"), " ").trim()
        // "dov'è X?" leaves an apostrophe in front and a question mark behind.
        val cleaned = if (strippedFromClassic.none { it }) {
            joined
        } else {
            joined.trimStart { !it.isLetterOrDigit() }.trimEnd('?', '!', ' ')
        }
        return cleaned.ifEmpty { text }
    }

}
