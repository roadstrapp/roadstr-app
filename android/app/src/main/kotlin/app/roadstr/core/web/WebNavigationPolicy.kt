package app.roadstr.core.web

import app.roadstr.core.discovery.web.SearxngEndpointPolicy
import app.roadstr.core.network.PublicAddressPolicy
import java.net.IDN
import java.net.URI
import java.util.Locale

/** Something outside the browser that a page may ask for; always confirmed, never started by the page. */
sealed interface ExternalAction {
    data class Dial(val number: String) : ExternalAction

    data class Mail(val address: String) : ExternalAction

    data class UseAsDestination(val latitude: Double, val longitude: Double) : ExternalAction
}

enum class BlockReason {
    EMPTY,
    TOO_LONG,
    MALFORMED,
    CREDENTIALS,
    UNSAFE_SCHEME,
    LOCAL_HOST,
}

sealed interface NavigationDecision {
    /** Load [url] in the browser. */
    data class Allow(val url: URI) : NavigationDecision

    /** The address was plain http: try [https] instead, and never fall back silently. */
    data class Upgrade(val https: URI) : NavigationDecision

    /** Ask the user, then hand [action] to the system. */
    data class Confirm(val action: ExternalAction) : NavigationDecision

    data class Block(val reason: BlockReason) : NavigationDecision
}

/**
 * The one place that decides what the in-app browser may open. A page can only ask: a web
 * address is loaded (https, or http upgraded), a phone, mail or map link is confirmed first
 * and handed to the system, and everything else (`intent:`, `javascript:`, `data:`, `file:`,
 * `content:`, `market:`, custom schemes) is refused. Pages here come from the public web, so
 * the device's own network and local names are never reachable, from a result, a link or a redirect.
 */
object WebNavigationPolicy {
    const val MAX_URL_CHARS = 2_048
    const val MAX_REDIRECTS = 10
    private const val MIN_PHONE_DIGITS = 3
    private const val MAX_PHONE_CHARS = 32
    private val phoneChars = Regex("[+0-9 ()\\-./]+")
    private val queryCoordinates = Regex("^\\s*(-?\\d{1,3}(?:\\.\\d+)?)\\s*,\\s*(-?\\d{1,3}(?:\\.\\d+)?)")
    private val mailbox = Regex("[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,190}\\.[A-Za-z]{2,24}")

    fun decide(raw: String): NavigationDecision {
        val text = raw.trim()
        if (text.isEmpty()) return block(BlockReason.EMPTY)
        if (text.length > MAX_URL_CHARS) return block(BlockReason.TOO_LONG)
        if (text.any { it.isISOControl() }) return block(BlockReason.MALFORMED)
        val colon = text.indexOf(':')
        if (colon <= 0) return block(BlockReason.MALFORMED)
        val scheme = text.substring(0, colon).lowercase(Locale.ROOT)
        // Spaces are never part of a web address, but they are normal in a phone link
        // ("tel:+39 045 123456"), and engines hand those links over percent-encoded.
        if ((scheme == "http" || scheme == "https") && text.any { it.isWhitespace() }) {
            return block(BlockReason.MALFORMED)
        }
        val rest by lazy { percentDecoded(text.substring(colon + 1)) }
        return when (scheme) {
            "https" -> web(text, upgrade = false)
            "http" -> web(text, upgrade = true)
            "tel" -> rest?.let(::dial) ?: block(BlockReason.MALFORMED)
            "mailto" -> rest?.let(::mail) ?: block(BlockReason.MALFORMED)
            "geo" -> rest?.let(::geo) ?: block(BlockReason.MALFORMED)
            else -> block(BlockReason.UNSAFE_SCHEME)
        }
    }

    /** `%XX` decoding only: unlike form decoding, a `+` stays a `+` (it starts a phone number). */
    private fun percentDecoded(text: String): String? {
        if ('%' !in text) return text
        val bytes = java.io.ByteArrayOutputStream(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '%') {
                if (i + 2 >= text.length) return null
                val value = text.substring(i + 1, i + 3).toIntOrNull(16) ?: return null
                bytes.write(value)
                i += 3
            } else {
                bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
            }
        }
        val decoded = bytes.toString(Charsets.UTF_8.name())
        return decoded.takeUnless { value -> value.any { it.isISOControl() } }
    }

    private fun web(text: String, upgrade: Boolean): NavigationDecision {
        val uri = try {
            URI(text)
        } catch (_: Exception) {
            return block(BlockReason.MALFORMED)
        }
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) {
            return block(BlockReason.CREDENTIALS)
        }
        val authority = asciiAuthority(uri) ?: return block(BlockReason.MALFORMED)
        if (isLocalHost(authority.host)) return block(BlockReason.LOCAL_HOST)
        // Rebuilt from the raw (still encoded) parts: decoding and re-encoding would turn
        // `?q=a%26b` into `?q=a&b`, a different address with different parameters.
        val port = when {
            authority.port < 0 -> ""
            upgrade && authority.port == HTTP_PORT -> ""
            else -> ":${authority.port}"
        }
        val hostPart = if (':' in authority.host) "[${authority.host}]" else authority.host
        val tail = uri.rawPath.orEmpty() +
            (uri.rawQuery?.let { "?$it" } ?: "") +
            (uri.rawFragment?.let { "#$it" } ?: "")
        val rebuilt = try {
            URI("${if (upgrade) "https" else uri.scheme.lowercase(Locale.ROOT)}://$hostPart$port$tail")
        } catch (_: Exception) {
            return block(BlockReason.MALFORMED)
        }
        return if (upgrade) NavigationDecision.Upgrade(rebuilt) else NavigationDecision.Allow(rebuilt)
    }

    private data class Authority(val host: String, val port: Int)

    /**
     * The host in ASCII form and the port. `java.net.URI` gives no host for an
     * internationalised name (`caffè-verona.it`) or one with an underscore, which are
     * real sites, so the raw authority is read here and converted with IDNA.
     */
    private fun asciiAuthority(uri: URI): Authority? {
        uri.host?.let { host ->
            val bare = host.removeSurrounding("[", "]").lowercase(Locale.ROOT)
            return Authority(bare, uri.port).takeIf { bare.isNotEmpty() }
        }
        val raw = uri.rawAuthority ?: return null
        val (hostText, portText) = when {
            raw.startsWith("[") -> return null // a bracketed literal URI would have parsed
            raw.count { it == ':' } == 1 -> raw.substringBefore(':') to raw.substringAfter(':')
            ':' in raw -> return null
            else -> raw to null
        }
        val port = when {
            portText == null -> -1
            portText.isEmpty() -> -1
            else -> portText.toIntOrNull()?.takeIf { it in 1..65_535 } ?: return null
        }
        val decoded = percentDecoded(hostText) ?: return null
        val ascii = try {
            IDN.toASCII(decoded, IDN.ALLOW_UNASSIGNED).lowercase(Locale.ROOT)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (ascii.isEmpty() || !ascii.all { it.isLetterOrDigit() || it in "-._" }) return null
        return Authority(ascii, port)
    }

    /**
     * The device itself, its network, an IPv6 literal or a name that only means something locally.
     * IPv4 is read the way browser engines read it (WHATWG): `127.1`, `0x7f.0.0.1`, `0177.0.0.1`
     * and `2130706433` all mean 127.0.0.1, so any number-shaped host is converted and then judged
     * by [PublicAddressPolicy].
     */
    fun isLocalHost(host: String): Boolean {
        val name = host.lowercase(Locale.ROOT).removeSurrounding("[", "]").trimEnd('.')
        if (name.isEmpty() || name.contains(':')) return true
        if (name == "localhost" || name.endsWith(".localhost")) return true
        whatwgIpv4(name)?.let { return !PublicAddressPolicy.isPublic(it) }
        return SearxngEndpointPolicy.isLoopback(name) || SearxngEndpointPolicy.isLocalNetwork(name)
    }

    /**
     * WHATWG IPv4 parsing: a host whose last label is a number is an IPv4 address, written in
     * 1 to 4 parts, each decimal, octal (leading 0) or hexadecimal (0x). Returns null for a
     * host name, and an empty array (never public) for a number-shaped host that is invalid.
     */
    internal fun whatwgIpv4(name: String): ByteArray? {
        val labels = name.split('.')
        val last = labels.last().ifEmpty { labels.getOrNull(labels.size - 2) ?: return null }
        if (parseIpv4Part(last) == null && !last.all { it.isDigit() }) return null
        val parts = (if (labels.last().isEmpty()) labels.dropLast(1) else labels)
        if (parts.size !in 1..4) return ByteArray(0)
        val values = parts.map { parseIpv4Part(it) ?: return ByteArray(0) }
        if (values.dropLast(1).any { it > 0xFF }) return ByteArray(0)
        val limit = 1L shl (8 * (5 - parts.size))
        if (values.last() >= limit) return ByteArray(0)
        var address = values.last()
        values.dropLast(1).forEachIndexed { index, value -> address += value shl (8 * (3 - index)) }
        return ByteArray(4) { ((address shr (8 * (3 - it))) and 0xFF).toByte() }
    }

    private fun parseIpv4Part(part: String): Long? {
        if (part.isEmpty()) return null
        val (digits, radix) = when {
            part.startsWith("0x") || part.startsWith("0X") -> part.substring(2) to 16
            part.length > 1 && part.startsWith("0") -> part.substring(1) to 8
            else -> part to 10
        }
        if (digits.isEmpty()) return 0L.takeIf { radix == 16 }
        if (digits.length > 12) return null
        return digits.toLongOrNull(radix)
    }

    private fun dial(rest: String): NavigationDecision {
        val number = rest.substringBefore('?').substringBefore(';').trim()
        if (number.isEmpty() || number.length > MAX_PHONE_CHARS || !phoneChars.matches(number)) {
            return block(BlockReason.MALFORMED)
        }
        if (number.count(Char::isDigit) < MIN_PHONE_DIGITS) return block(BlockReason.MALFORMED)
        return NavigationDecision.Confirm(ExternalAction.Dial(number))
    }

    /** Only the address is kept: a page does not get to write the subject, the body or other recipients. */
    private fun mail(rest: String): NavigationDecision {
        val address = rest.substringBefore('?').trim()
        if (!mailbox.matches(address)) return block(BlockReason.MALFORMED)
        return NavigationDecision.Confirm(ExternalAction.Mail(address))
    }

    private fun geo(rest: String): NavigationDecision {
        val parts = rest.substringBefore('?').substringBefore(';').split(',')
        if (parts.size !in 2..3) return block(BlockReason.MALFORMED)
        var latitude = parts[0].trim().toDoubleOrNull()
        var longitude = parts[1].trim().toDoubleOrNull()
        // `geo:0,0?q=lat,lon(label)` is the usual way to name a point by the query alone.
        if (latitude == 0.0 && longitude == 0.0) {
            val named = queryPoint(rest.substringAfter('?', ""))
            latitude = named?.first
            longitude = named?.second
        }
        val valid = latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        if (!valid) return block(BlockReason.MALFORMED)
        return NavigationDecision.Confirm(ExternalAction.UseAsDestination(latitude!!, longitude!!))
    }

    private fun queryPoint(query: String): Pair<Double, Double>? {
        val q = query.split('&').firstOrNull { it.startsWith("q=") }?.removePrefix("q=") ?: return null
        val match = queryCoordinates.find(q) ?: return null
        val latitude = match.groupValues[1].toDoubleOrNull() ?: return null
        val longitude = match.groupValues[2].toDoubleOrNull() ?: return null
        return latitude to longitude
    }

    private fun block(reason: BlockReason) = NavigationDecision.Block(reason)

    private const val HTTP_PORT = 80
}

/** Counts the hops of one navigation so that a redirect loop ends instead of spinning. */
class RedirectGuard(private val limit: Int = WebNavigationPolicy.MAX_REDIRECTS) {
    private var hops = 0

    /** True while another hop is still allowed. */
    fun allowNext(): Boolean = ++hops <= limit

    fun reset() {
        hops = 0
    }
}
