package app.roadstr.core.web

/** `%XX` decoding only: unlike form decoding, a `+` stays a `+` (it starts a phone number). */
internal object PercentEncoding {
    /** Null when a `%` is not followed by two hexadecimal digits. */
    fun decode(text: String): String? {
        if ('%' !in text) return text
        val bytes = java.io.ByteArrayOutputStream(text.length)
        var i = 0
        while (i < text.length) {
            if (text[i] == '%') {
                val high = text.getOrNull(i + 1)?.digitToIntOrNull(16) ?: return null
                val low = text.getOrNull(i + 2)?.digitToIntOrNull(16) ?: return null
                bytes.write(high * 16 + low)
                i += 3
            } else {
                // A whole run, so that a surrogate pair is not encoded one half at a time.
                val end = text.indexOf('%', i).let { if (it < 0) text.length else it }
                bytes.write(text.substring(i, end).toByteArray(Charsets.UTF_8))
                i = end
            }
        }
        return bytes.toString(Charsets.UTF_8.name())
    }
}
