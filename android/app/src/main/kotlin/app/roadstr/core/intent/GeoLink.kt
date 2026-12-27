package app.roadstr.core.intent

import app.roadstr.core.web.PercentEncoding

/**
 * What a `geo:` link (RFC 5870, plus the `q` parameter Android added) asks for: a point, or an
 * address that still has to be searched. The text comes from another app or a web page, so labels
 * and addresses are cleaned of control and invisible characters and cut to a bounded length.
 */
sealed interface GeoLink {
    data class Point(val latitude: Double, val longitude: Double, val label: String?) : GeoLink

    data class Address(val text: String) : GeoLink

    companion object {
        const val MAX_LINK_CHARS = 2_048
        const val MAX_TEXT_CHARS = 200
        private const val SCHEME = "geo:"

        // The whole value must be a point: "12, 34 Main Street" is an address, not 12°N 34°E.
        private val namedPoint =
            Regex("^(-?\\d{1,3}(?:\\.\\d+)?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d+)?)\\s*(?:\\((.*?)\\)?)?$")

        /** The link still encoded, as it was received; null when it names neither a point nor an address. */
        fun parse(raw: String?): GeoLink? {
            val link = raw?.trim() ?: return null
            if (link.length > MAX_LINK_CHARS || !link.startsWith(SCHEME, ignoreCase = true)) return null
            val rest = link.substring(SCHEME.length)
            val path = PercentEncoding.decode(rest.substringBefore('?').substringBefore(';')) ?: return null
            val query = query(rest.substringAfter('?', ""))
            val named = query?.let(namedPoint::find)

            // `geo:0,0?q=…` (or no numbers at all) means that only the query counts.
            if (path.isNotBlank()) {
                val parts = path.split(',')
                if (parts.size !in 2..3) return null
                val latitude = parts[0].trim().toDoubleOrNull() ?: return null
                val longitude = parts[1].trim().toDoubleOrNull() ?: return null
                if (latitude != 0.0 || longitude != 0.0) {
                    return point(latitude, longitude, if (named != null) named.groupValues[3] else query)
                }
            }
            if (query == null) return null
            if (named == null) return Address(query)
            return point(named.groupValues[1].toDouble(), named.groupValues[2].toDouble(), named.groupValues[3])
        }

        private fun point(latitude: Double, longitude: Double, label: String?): Point? {
            if (!latitude.isFinite() || !longitude.isFinite()) return null
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
            return Point(latitude, longitude, label?.trim()?.ifEmpty { null })
        }

        /** A `+` is a space here, as in a form; a `%` that encodes nothing is kept as it was written. */
        private fun query(parameters: String): String? {
            val value = parameters.split('&').firstOrNull { it.startsWith("q=") }?.removePrefix("q=") ?: return null
            val spaced = value.replace('+', ' ')
            return clean(PercentEncoding.decode(spaced) ?: spaced)
        }

        private fun clean(text: String): String? {
            val visible = text.filterNot { Character.getType(it) == Character.FORMAT.toInt() }
                .map { if (it.isISOControl() || it.isWhitespace()) ' ' else it }
                .joinToString("")
                .replace(Regex(" {2,}"), " ")
                .trim()
            val cut = visible.take(MAX_TEXT_CHARS)
            return (if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut).trim().ifEmpty { null }
        }
    }
}
