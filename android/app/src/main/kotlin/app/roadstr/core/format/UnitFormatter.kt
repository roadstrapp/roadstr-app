package app.roadstr.core.format

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Pure formatting counterpart of lib/utils/units.dart.
 *
 * The caller supplies the persisted unit preference. Keeping storage outside
 * this class makes the parity logic deterministic and usable from tests,
 * services and Compose without opening the legacy Hive box.
 */
class UnitFormatter(private val imperial: Boolean) {
    fun formatDistance(metres: Double, nowLabel: String = ""): String {
        if (metres < 50) {
            return if (nowLabel.isNotEmpty()) nowLabel else if (imperial) "0 ft" else "0 m"
        }
        if (imperial) {
            val roundedFeet = dartRound((metres / METRES_PER_FOOT) / 10.0) * 10
            if (roundedFeet < 500) return "$roundedFeet ft"
            val miles = metres / METRES_PER_MILE
            val roundedTenths = dartRound(miles * 10)
            return if (roundedTenths < 100) "${fixedOne(roundedTenths / 10.0)} mi" else "${dartRound(miles)} mi"
        }
        val roundedMetres = dartRound(metres)
        if (roundedMetres < 1000) return "$roundedMetres m"
        val km = metres / 1000.0
        val roundedTenths = dartRound(km * 10)
        return if (roundedTenths < 100) "${fixedOne(roundedTenths / 10.0)} km" else "${dartRound(km)} km"
    }

    /**
     * Countdown to the next manoeuvre or exit, in round numbers that tick over steadily:
     * 10 km, 2.5 km, 1.3 km, 900 m, 450 m, 150 m, 80 m. The farther away, the coarser the step,
     * so a motorway exit never reads 771 m or 349 m. Below 50 m it says [nowLabel] (or 0).
     */
    fun formatManeuverDistance(metres: Double, nowLabel: String = ""): String {
        if (metres < 50) {
            return if (nowLabel.isNotEmpty()) nowLabel else if (imperial) "0 ft" else "0 m"
        }
        if (imperial) {
            val miles = metres / METRES_PER_MILE
            return when {
                miles >= 10 -> "${trimmed(roundTo(miles, 1.0))} mi"
                miles >= 2 -> "${trimmed(roundTo(miles, 0.5))} mi"
                miles >= 0.5 -> "${trimmed(roundTo(miles, 0.1))} mi"
                else -> {
                    val feet = metres / METRES_PER_FOOT
                    val step = if (feet >= 300) 100.0 else 50.0
                    "${trimmed(roundTo(feet, step))} ft"
                }
            }
        }
        return when {
            metres >= 10_000 -> "${trimmed(roundTo(metres / 1000, 1.0))} km"
            metres >= 2_000 -> "${trimmed(roundTo(metres / 1000, 0.5))} km"
            metres >= 1_000 -> "${trimmed(roundTo(metres / 1000, 0.1))} km"
            metres >= 500 -> roundTo(metres, 100.0).let { rounded ->
                if (rounded >= 1_000) "1 km" else "${trimmed(rounded)} m"
            }
            metres >= 100 -> "${trimmed(roundTo(metres, 50.0))} m"
            else -> "${trimmed(roundTo(metres, 10.0))} m"
        }
    }

    /** Nearest multiple of [step]; whole numbers when the result is one. */
    private fun roundTo(value: Double, step: Double): Double {
        val multiples = floor(value / step + 0.5)
        return multiples * step
    }

    private fun trimmed(value: Double): String {
        val tenths = floor(value * 10 + 0.5) / 10
        return if (tenths == floor(tenths)) tenths.toLong().toString() else fixedOne(tenths)
    }

    fun toDisplaySpeed(kilometresPerHour: Double): Double =
        if (imperial) kilometresPerHour / 1.60934 else kilometresPerHour

    fun formatAltitude(metres: Double): String =
        if (imperial) "${dartRound(metres / METRES_PER_FOOT)} ft"
        else "${dartRound(metres)} m"

    val speedUnit: String get() = if (imperial) "mph" else "km/h"

    fun speedUnitForSpeech(language: String): String = when (language) {
        "it" -> if (imperial) "miglia orarie" else "chilometri orari"
        "en" -> if (imperial) "miles per hour" else "kilometres per hour"
        "de" -> if (imperial) "Meilen pro Stunde" else "Kilometer pro Stunde"
        "es" -> if (imperial) "millas por hora" else "kilómetros por hora"
        "fr" -> if (imperial) "miles par heure" else "kilomètres par heure"
        "pt" -> if (imperial) "milhas por hora" else "quilómetros por hora"
        "nl" -> if (imperial) "mijl per uur" else "kilometer per uur"
        "da" -> if (imperial) "mil i timen" else "kilometer i timen"
        "sv" -> if (imperial) "miles per hour" else "kilometer i timmen"
        "fi" -> if (imperial) "mailia tunnissa" else "kilometriä tunnissa"
        "pl" -> if (imperial) "mil na godzinę" else "kilometrów na godzinę"
        "cs" -> if (imperial) "mil za hodinu" else "kilometrů za hodinu"
        "sk" -> if (imperial) "míľ za hodinu" else "kilometrov za hodinu"
        "sl" -> if (imperial) "milj na uro" else "kilometrov na uro"
        "hr" -> if (imperial) "milja na sat" else "kilometara na sat"
        "hu" -> if (imperial) "mérföld per óra" else "kilométer per óra"
        "ro" -> if (imperial) "mile pe oră" else "kilometri pe oră"
        "bg" -> if (imperial) "мили в час" else "километра в час"
        "ru" -> if (imperial) "миль в час" else "километров в час"
        "uk" -> if (imperial) "миль на годину" else "кілометрів на годину"
        "el" -> if (imperial) "μίλια ανά ώρα" else "χιλιόμετρα ανά ώρα"
        "et" -> if (imperial) "miili tunnis" else "kilomeetrit tunnis"
        "lt" -> if (imperial) "mylių per valandą" else "kilometrų per valandą"
        "lv" -> if (imperial) "jūdzes stundā" else "kilometri stundā"
        "ga" -> if (imperial) "míle san uair" else "ciliméadar san uair"
        "mt" -> if (imperial) "mili fis-siegħa" else "kilometri fis-siegħa"
        "ja" -> if (imperial) "マイル毎時" else "キロ毎時"
        "zh" -> if (imperial) "英里每小时" else "公里每小时"
        else -> if (imperial) "miles per hour" else "kilometres per hour"
    }

    fun ttsDistancePrefix(metres: Int, language: String): String {
        if (metres <= 0) return ""
        if (!imperial) {
            if (metres >= 1000) {
                return inKilometres(decimal(metres / 1000.0, language), language)
            }
            return inMetres(metres, language)
        }
        val feet = dartRound(metres / METRES_PER_FOOT)
        if (feet < 500) return inFeet(dartRound(feet / 10.0) * 10, language)
        val miles = metres / METRES_PER_MILE
        return inMiles(decimal(miles, language), language)
    }

    fun ttsDistanceInline(metres: Int, language: String): String {
        val prefix = ttsDistancePrefix(metres, language).trimEnd()
        if (prefix.isEmpty()) return ""
        val withoutSeparator = if (prefix.last() in TRAILING_SEPARATORS) prefix.dropLast(1) else prefix
        return withoutSeparator.replaceFirstChar { it.lowercase(Locale.ROOT) }
    }

    fun usesWordSpacing(language: String): Boolean = language != "ja" && language != "zh"

    fun joinDistance(distance: String, instruction: String, language: String): String {
        if (distance.isEmpty()) return instruction
        return if (usesWordSpacing(language)) "$distance $instruction" else "$distance$instruction"
    }

    private fun decimal(value: Double, language: String): String {
        val text = if (value < 10) fixedOne(value) else dartRound(value).toString()
        return if (language in COMMA_DECIMAL_LANGUAGES) text.replace('.', ',') else text
    }

    private fun inMetres(value: Int, language: String): String = when (language) {
        "de" -> "In $value Metern, "
        "it" -> "Tra $value metri, "
        "es" -> "En $value metros, "
        "fr" -> "Dans $value mètres, "
        "ja" -> "${value}メートル先で、"
        "zh" -> "在${value}米后，"
        "pt" -> "Em $value metros, "
        else -> "In $value meters, "
    }

    private fun inFeet(value: Int, language: String): String = when (language) {
        "de" -> "In $value Fuß, "
        "it" -> "Tra $value piedi, "
        "es" -> "En $value pies, "
        "fr" -> "Dans $value pieds, "
        "ja" -> "${value}フィート先で、"
        "zh" -> "在${value}英尺后，"
        "pt" -> "Em $value pés, "
        else -> "In $value feet, "
    }

    private fun inKilometres(value: String, language: String): String = when (language) {
        "de" -> "In $value Kilometern, "
        "it" -> "Tra $value chilometri, "
        "es" -> "En $value kilómetros, "
        "fr" -> "Dans $value kilomètres, "
        "ja" -> "${value}キロ先で、"
        "zh" -> "在${value}公里后，"
        "pt" -> "Em $value quilómetros, "
        else -> "In $value kilometres, "
    }

    private fun inMiles(value: String, language: String): String = when (language) {
        "de" -> "In $value Meilen, "
        "it" -> "Tra $value miglia, "
        "es" -> "En $value millas, "
        "fr" -> "Dans $value miles, "
        "ja" -> "${value}マイル先で、"
        "zh" -> "在${value}英里后，"
        "pt" -> "Em $value milhas, "
        else -> "In $value miles, "
    }

    private fun fixedOne(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

    /** Dart rounds exact halves away from zero; Kotlin's roundToInt does not. */
    private fun dartRound(value: Double): Int {
        require(value.isFinite()) { "Cannot round a non-finite value" }
        return if (value >= 0) floor(value + 0.5).toInt() else ceil(value - 0.5).toInt()
    }

    private companion object {
        const val METRES_PER_FOOT = 0.3048
        const val METRES_PER_MILE = 1609.344
        val TRAILING_SEPARATORS = setOf(',', '、', '，')
        val COMMA_DECIMAL_LANGUAGES = setOf(
            "it", "es", "fr", "pt", "de", "nl", "pl", "ru", "cs", "sk", "hu",
            "ro", "bg", "hr", "lt", "lv", "et", "sl", "da", "fi", "sv", "el", "mt",
        )
    }
}
