package app.roadstr.core.discovery

import java.time.LocalTime

/**
 * Reads the numbers of a request: an hour ("alle 22", "10:30pm", "22時まで") or a limit ("within 2 miles").
 *
 * The words of all languages are in one table: they count only next to a number, where they do not clash.
 * [isTaken] says which words already mean something else, such as "24 hours".
 */
internal class QuantityReader(
    private val text: String,
    private val tokens: List<TextToken>,
    private val asksOpen: Boolean = false,
    private val isTaken: (Int) -> Boolean = { false },
) {
    data class Clock(val range: IntRange, val time: LocalTime, val halfDayUnknown: Boolean, val until: Boolean)

    data class Limit(val range: IntRange, val limit: ReachLimit)

    private enum class HalfDay { MORNING, EVENING }

    fun clock(): Clock? = tokens.indices.filterNot(isTaken).firstNotNullOfOrNull(::clockAt)

    fun limit(): Limit? = tokens.indices.filterNot(isTaken).firstNotNullOfOrNull(::limitAt)

    private fun clockAt(index: Int): Clock? {
        val match = HOUR.matchEntire(tokens[index].text) ?: return null
        var hour = match.groupValues[1].toInt()
        var suffix = match.groupValues[2]
        var end = index + 1
        var minute = 0
        if (suffix.isEmpty() && joinedByClockSign(index)) {
            val next = MINUTES.matchEntire(tokens[end].text) ?: return null
            minute = next.groupValues[1].toInt()
            suffix = next.groupValues[2]
            end++
        }
        var explicit = suffix.isNotEmpty() || end > index + 1
        if (suffix.isEmpty()) {
            val hourWord = lengthAt(end, hourWords)
            if (unitLength(end) > hourWord) return null
            if (hourWord > 0) {
                suffix = tokens[end].text
                explicit = true
                end += hourWord
            }
        }
        // "10 p.m." and "10 μ.μ." reach here as three tokens.
        if (suffix in halfLetters) {
            if (tokens.getOrNull(end)?.text !in setOf("m", "μ")) return null
            suffix = if (suffix == "a" || suffix == "π") "am" else "pm"
            end++
        }
        if (unitLength(end) > 0) return null
        val tail = tailEnd(end, clockTails)
        var first = leadStart(index, clockLeads)
        if (!explicit && first == index && tail == end) return null
        if (hour > 24 || minute > 59) return null

        var half = when (suffix) {
            "am" -> HalfDay.MORNING
            "pm" -> HalfDay.EVENING
            else -> null
        }
        var last = tail
        if (half == null) {
            val after = tailEnd(end, halfDayLinks)
            val before = lengthBefore(first, morningWords + eveningWords)
            when {
                lengthAt(after, morningWords) > 0 -> {
                    half = HalfDay.MORNING
                    last = after + lengthAt(after, morningWords)
                }
                lengthAt(after, eveningWords) > 0 -> {
                    half = HalfDay.EVENING
                    last = after + lengthAt(after, eveningWords)
                }
                before > 0 -> {
                    half = if (lengthBefore(first, morningWords) > 0) HalfDay.MORNING else HalfDay.EVENING
                    first = leadStart(first - before, clockLeads)
                }
            }
            last = tailEnd(last, clockTails)
        }
        if (half == HalfDay.EVENING && hour < 12) hour += 12
        if (half == HalfDay.MORNING && hour == 12) hour = 0
        val around = (first until index) + (end until last)
        return Clock(
            range = first until last,
            time = LocalTime.of(hour % 24, minute),
            halfDayUnknown = half == null && minute == 0 && hour in 1..11,
            until = around.any { lengthAt(it, untilWords) > 0 },
        )
    }

    private fun limitAt(index: Int): Limit? {
        val glued = GLUED.matchEntire(tokens[index].text)
        val amount: Double
        val unit: String
        var end: Int
        if (glued != null) {
            amount = decimal(index, glued.groupValues[1]) ?: return null
            unit = glued.groupValues[2]
            end = index + 1
        } else {
            val digits = tokens[index].text.takeIf { it.length <= 4 }?.toIntOrNull()
            if (digits != null && isDecimal(index)) {
                amount = decimal(index + 1, tokens[index + 1].text) ?: return null
                end = index + 2
            } else if (digits != null) {
                amount = digits.toDouble()
                end = index + 1
            } else {
                val length = lengthAt(index, numberWords.keys)
                if (length == 0) return null
                amount = numberWords.getValue(phrase(index, length))
                end = index + length
            }
            val unitStart = tailEnd(end, ofWords)
            val length = unitLength(unitStart)
            if (length == 0) return null
            unit = phrase(unitStart, length)
            end = unitStart + length
        }
        // "Open at 22 uur" is a time of day, "within 2 uur" a duration.
        if (asksOpen && unit in hourWords && amount >= FIRST_PLAIN_HOUR) return null
        val limit = when {
            amount <= 0.0 -> return null
            unit in kilometres -> ReachLimit(meters = amount * 1_000)
            unit in miles -> ReachLimit(meters = amount * METERS_PER_MILE)
            unit in metres && amount >= MIN_METERS -> ReachLimit(meters = amount)
            unit in minutes -> ReachLimit(minutes = amount)
            unit in hours -> ReachLimit(minutes = amount * 60)
            else -> return null
        }
        return Limit(leadStart(decimalStart(index), limitLeads) until tailEnd(end, limitTails), limit)
    }

    /** "2.5" and "2,5" are two tokens with one sign between them. */
    private fun isDecimal(index: Int): Boolean {
        val next = tokens.getOrNull(index + 1) ?: return false
        val between = text.substring(tokens[index].rawEnd, next.rawStart)
        return (between == "." || between == ",") && next.text.length <= 2 && next.text.all(Char::isDigit)
    }

    private fun decimal(index: Int, digits: String): Double? {
        val start = decimalStart(index)
        return if (start == index) digits.toDoubleOrNull() else "${tokens[start].text}.$digits".toDoubleOrNull()
    }

    private fun decimalStart(index: Int): Int {
        if (index == 0 || tokens[index - 1].text.any { !it.isDigit() }) return index
        val between = text.substring(tokens[index - 1].rawEnd, tokens[index].rawStart)
        return if (between == "." || between == ",") index - 1 else index
    }

    private fun joinedByClockSign(index: Int): Boolean {
        val next = tokens.getOrNull(index + 1) ?: return false
        val between = text.substring(tokens[index].rawEnd, next.rawStart)
        return (between == ":" || between == ".") && MINUTES.matches(next.text)
    }

    private fun leadStart(index: Int, words: Set<String>): Int {
        var start = index
        while (true) start -= lengthBefore(start, words).takeIf { it > 0 } ?: return start
    }

    private fun tailEnd(index: Int, words: Set<String>): Int {
        var end = index
        while (true) end += lengthAt(end, words).takeIf { it > 0 } ?: return end
    }

    private fun unitLength(index: Int): Int = lengthAt(index, units)

    /** How many tokens from [index] make one of [words]: Chinese and Japanese have one token per character. */
    private fun lengthAt(index: Int, words: Set<String>): Int =
        (minOf(MAX_WORD_TOKENS, tokens.size - index) downTo 1).firstOrNull { phrase(index, it) in words } ?: 0

    private fun lengthBefore(end: Int, words: Set<String>): Int =
        (minOf(MAX_WORD_TOKENS, end) downTo 1).firstOrNull { phrase(end - it, it) in words } ?: 0

    private fun phrase(start: Int, length: Int): String =
        if (length == 1) tokens[start].text else (start until start + length).joinToString(" ") { tokens[it].text }

    private companion object {
        const val METERS_PER_MILE = 1_609.344
        const val MIN_METERS = 50.0
        const val FIRST_PLAIN_HOUR = 5.0
        const val MAX_WORD_TOKENS = 4
        val HOUR = Regex("(\\d{1,2})(am|pm|a|p|h|uhr)?")
        val MINUTES = Regex("(\\d{2})(am|pm|h|uhr)?")
        val GLUED = Regex("(\\d{1,4})(km|kms|mi|m|mt|min|mins|км|м|мин|χλμ)")
        val halfLetters = setOf("a", "p", "π", "μ")

        fun words(list: String): Set<String> =
            list.split(' ', '\n').filter { it.isNotBlank() }.mapTo(HashSet()) { TextNormalizer.normalize(it) }

        val hourWords = words(
            """am pm a p h π μ uhr uur heures heure horas hrs час часа часов часът hodin hodiny hodinách hodině
            ώρα ur ure uri sati sata óra órakor óráig órától val valandą valandos valandų stundas stundām
            godzina godziny godzinie 時 点 點 点钟 點鐘""",
        )
        val untilWords = words(
            """until till til fino bis jusqu hasta até tot до do μέχρι έως ως kuni ni asti saakka dtí go ig óráig
            iki līdz sa sal până indtil まで 到""",
        )
        val clockLeads = untilWords + words(
            """at after past from by around about alle all le ore ora dopo oltre dalle verso um nach ab gegen
            à a après vers dès las la partir de después às as após depois das om na vanaf rond the
            в във след от около к после с v ve po od kolem okolo ob okoli u nakon oko poslije iza o godz godzinie godzinę
            kl klokken klockan efter fra från runt omkring στις στη μετά τις από γύρω κατά
            kell kella pärast alates klo kello jälkeen ag tar éis thart ar
            este után val apie nuo pulksten plkst pēc no ap fis wara mill xi dina după pe""",
        )
        /** The words some languages put after the hour: "22時まで", "22 óra után". */
        val clockTails = words("まで 以降 以降も に から 過ぎ 以后 以後 之后 之後 ig ni kor után jälkeen asti saakka pärast tól től")
        val halfDayLinks = words("in the di del della de la da do du of το της στις ta tal")
        val morningWords = words(
            """morning mattina mattino morgens vormittags matin mañana manhã ochtends утра сутринта ráno rano zjutraj
            ujutro πρωί hommikul aamulla maidin reggel délelőtt ryto rīta filgħodu dimineața morgenen morgonen
            午前 朝 早上 上午""",
        )
        val eveningWords = words(
            """evening night sera notte pomeriggio abends nachmittags nachts soir noche tarde noite avonds middags
            вечера дня вечерта večer navečer popoldne zvečer navečer βράδυ απόγευμα õhtul illalla tráthnóna
            este délután vakaro vakarā filgħaxija seara aftenen kvällen wieczorem 午後 夜 夜の 晚上 下午""",
        )
        val kilometres = words(
            """km kms kilometer kilometers kilometre kilometres chilometro chilometri kilometern kilomètre kilomètres
            kilómetro kilómetros quilómetro quilómetros quilômetro quilômetros км километра километров километр
            километри километър kilometr kilometru kilometry kilometrů kilometrech kilometrov kilometra kilometara
            kilometri kilometrih χλμ χιλιόμετρα χιλιόμετρο χιλιομέτρων kilomeetrit kilomeetri kilomeeter kilometriä
            kilometrin ciliméadar gciliméadar chiliméadar kilométer kilométeren kilométeres kilometrų kilometrus
            kilometrai kilometriem kilometrów 公里 千米 キロ キロメートル""",
        )
        val miles = words(
            """mi mile miles miglio miglia meile meilen milla millas milha milhas mijl mijlen míle mhíle míol
            миля мили миль mil mílí μίλια マイル 英里""",
        )
        val metres = words(
            """m mt meter meters metre metres metro metri metern mètre mètres metros м метр метра метров метри
            metr metrů metry metrech metrov metra metara metrih μέτρα μέτρων μ meetrit meetri metriä metrin méadar
            méter méteren metrų metrus metrai metru metriem metrów メートル 米 公尺""",
        )
        val minutes = words(
            """min mins minute minutes minuto minuti minuten minutos minuut minut minuty minutu minuta minutah
            минут минуты минуту мин минути минута minutter minutters minuter minuters λεπτά λεπτό λεπτών minutit minuuttia minuutin
            nóiméad nóiméid nóiméad perc percen percnél perces percet minučių minutes minutę minūtes minūšu minūtēm
            分 分钟 分鐘 分間""",
        )
        val hours = words(
            """hour hours ora stunde stunden heure heures hora horas uur час часа часов hodina hodiny hodin hodinu
            timer time timme timmar ώρα ώρες tund tundi tunni tunti tuntia tunnin uair sat sata sati ur uro ure uri
            óra órán valanda valandą valandas valandų stunda stundas stundu siegħa sigħat godzina godzinę godziny
            godzin oră ore 時間 小时 小時""",
        )
        val units = kilometres + miles + metres + minutes + hours
        val ofWords = words("of di de od ta 个 個")
        val limitTails = words(
            """以内 以内の 以內 之内 之內 内 內 内の belül en ig távolságra sisällä päässä säteellä kaugusel raadiuses
            jooksul kauem atstumu attālumā bogħod""",
        )
        val limitLeads = words(
            """within no not more less than under max maximum up to at most in about around just a an only by over
            entro massimo al non più meno di circa un raggio nel del da oltre solo
            innerhalb von höchstens maximal weniger als nicht mehr im umkreis
            moins de plus dans rayon à
            dentro máximo máxima menos más mas que radio até mais do não raio
            binnen minder dan niet meer straal van
            в във на до не повече от по малко рамките радиус максимум най много
            более больше чем менее меньше пределах радиусе расстоянии
            v ve do o od ne více než víc maximálně nejvýše méně okruhu okruhu vzdálenosti viac ako menej maximálne najviac
            inden for højst ikke mere end mindre under radius på
            σε το πολύ μέχρι έως όχι πάνω περισσότερο από λιγότερο ακτίνα μέσα εντός
            kuni mitte rohkem kui vähem alla maksimaalselt raadiuses
            enintään korkeintaan ei enempää kuin alle
            laistigh níos mó ná faoi lú suas le gan
            unutar najviše više manje krugu najdlje največ več kot manj znotraj krogu
            legfeljebb maximum nem több mint kevesebb
            ne daugiau kaip nei mažiau iki per spinduliu ne vairāk kā mazāk par līdz rādiusā
            mhux aktar minn inqas fi sa
            w promieniu nie więcej niż mniej najwyżej
            în maxim cel mult nu decât mai puțin raza raza pe
            inom högst inte mer än mindre
            不超过 不超過 最多 小于 少于 少於""",
        )
        val numberWords: Map<String, Double> = buildMap {
            fun put(value: Double, list: String) = words(list).forEach { put(it, value) }
            put(0.5, "half mezzo mezza mezz halbe halben demi media meia пол половин puoli pool fél")
            put(1.0, "one uno un una ein eine einem einer une um uma een один одну един една jeden jednu jedan en ett ένα üks yksi amháin egy vienas vieną viens wieħed una unu 一")
            put(2.0, "two couple due paio zwei paar deux dos par dois duas twee два две dva dvě dve dvije to två δύο δυο kaks kaksi dhá két kettő du dvi divi divas żewġ dwa dwie doi două 二 两 兩")
            put(3.0, "three few tre drei trois tres três drie три tři tri τρία kolm kolme trí három trys trīs tliet trzy trei 三")
            put(4.0, "four quattro vier quatre cuatro quatro четыре четири čtyři štyri četiri štiri fire fyra τέσσερα neli neljä ceithre négy keturi četri erba cztery patru 四")
            put(5.0, "five cinque fünf cinq cinco vijf пять пяти пети пет pět päť pet fem πέντε viis viie viisi viiden cúig öt penki penkias penkių pieci piecas piecām ħames pięć pięciu cinci 五")
            put(6.0, "six sei sechs seis zes")
            put(7.0, "seven sette sieben sept siete sete zeven")
            put(8.0, "eight otto acht huit ocho oito")
            put(9.0, "nine nove neun neuf nueve negen")
            put(10.0, "ten dieci zehn dix diez dez tien десять десяти десет deset desať ti tio δέκα kümme kümne kymmenen deich tíz dešimt dešimties desmit għaxar dziesięć dziesięciu zece 十")
            put(15.0, "fifteen quindici fünfzehn quinze quince vijftien пятнадцать петнадесет patnáct pätnásť petnaest petnajst femten femton δεκαπέντε viisteist viisitoista tizenöt penkiolika piecpadsmit ħmistax piętnaście cincisprezece 十五")
            put(20.0, "twenty venti zwanzig vingt veinte vinte twintig двадцать двадесет dvacet dvadsať dvadeset tyve tjugo είκοσι kakskümmend kaksikymmentä fiche húsz dvidešimt divdesmit għoxrin dwadzieścia douăzeci 二十")
            put(30.0, "thirty trenta dreißig trente treinta trinta dertig тридцать тридесет třicet tridsať trideset tredive trettio τριάντα kolmkümmend kolmekymmentä tríocha harminc trisdešimt trīsdesmit tletin trzydzieści treizeci 三十")
        }
    }
}
