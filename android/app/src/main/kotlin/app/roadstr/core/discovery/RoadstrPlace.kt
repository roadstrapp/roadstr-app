package app.roadstr.core.discovery

import app.roadstr.core.geo.GeoPoint
import java.net.URI

enum class OsmElementType(val letter: Char) {
    NODE('n'),
    WAY('w'),
    RELATION('r'),
}

data class OsmRef(val type: OsmElementType, val id: Long)

/** Where a fact about a place came from; the card shows it, never hides it. */
enum class PlaceSource {
    OPEN_STREET_MAP,
    GEOCODER,
    WEBSITE,
    SEARXNG,
}

/** A web result that backs up a place, kept as evidence and never as a location. */
data class WebEvidence(val title: String, val host: String, val url: URI, val snippet: String)

/**
 * A place Roadstr can pin, inspect and navigate to. Built from provider data
 * through adapters; it never carries a provider's raw JSON.
 */
data class RoadstrPlace(
    val id: String,
    val osm: OsmRef?,
    val name: String,
    val category: PlaceCategory?,
    val position: GeoPoint,
    val address: String?,
    val distanceMeters: Double?,
    val openingHours: String?,
    val phone: String?,
    val website: URI?,
    val cuisine: String?,
    val tags: Map<String, String>,
    val sources: Set<PlaceSource>,
    val webEvidence: List<WebEvidence> = emptyList(),
    val confidence: Double = 1.0,
) {
    // A place name and its position are what the user searched for.
    override fun toString(): String = "RoadstrPlace(id=$id)"

    companion object {
        fun idFor(osm: OsmRef?, name: String, position: GeoPoint): String =
            if (osm != null) {
                "osm:${osm.type.letter}:${osm.id}"
            } else {
                "geo:%.4f,%.4f:%08x".format(
                    java.util.Locale.ROOT,
                    position.latitude,
                    position.longitude,
                    name.hashCode(),
                )
            }
    }
}

/** Which OSM tags a place keeps, and how much of each. */
object PlaceTagPolicy {
    const val MAX_TAGS = 48
    internal const val MAX_LOCALIZED_NAMES = 12
    const val MAX_VALUE_CHARS = 160

    private val exact = setOf(
        "name", "brand", "operator", "opening_hours", "phone", "contact:phone", "website",
        "contact:website", "cuisine", "wheelchair", "outdoor_seating", "takeaway", "delivery",
        "drive_through", "internet_access", "capacity", "fee", "charge", "access", "description",
        "maxstay", "parking", "stars", "smoking", "dog", "currency:XBT", "payment:onchain",
        "payment:bitcoin", "payment:lightning",
        "amenity", "shop", "tourism", "leisure", "railway", "aeroway", "historic", "office",
        "craft", "healthcare", "natural",
    )
    private val prefixes = listOf("addr:", "diet:", "fuel:", "socket:", "name:", "description:")
    private val control = Regex("[\\u0000-\\u001f]")

    /**
     * Characters with no visible form that can scramble or disguise text on screen: DEL and the C1
     * controls, the zero width space, the word joiner, the byte order mark and the bidirectional
     * embeddings, overrides and isolates (U+202E can make a line read backwards). The joiners and
     * the left-to-right and right-to-left marks stay: scripts and mixed text need them.
     */
    private val invisible = Regex("[\\u007f-\\u009f\\u200b\\u2060\\u202a-\\u202e\\u2066-\\u2069\\ufeff]")

    fun keeps(key: String): Boolean = key in exact || prefixes.any { key.startsWith(it) }

    fun clamp(value: String): String? {
        val clean = value.replace(control, " ").replace(invisible, "").trim().take(MAX_VALUE_CHARS)
        return clean.ifEmpty { null }
    }

    fun filter(tags: Map<*, *>, language: String? = null): Map<String, String> {
        val kept = LinkedHashMap<String, String>()
        for (key in exact) {
            val value = tags[key] as? String ?: continue
            clamp(value)?.let { kept[key] = it }
        }
        val localizedKey = language?.let { "name:$it" }
        if (localizedKey != null) {
            (tags[localizedKey] as? String)?.let(::clamp)?.let { kept[localizedKey] = it }
        }
        var localizedNames = if (localizedKey != null && localizedKey in kept) 1 else 0
        for ((key, raw) in tags) {
            if (kept.size >= MAX_TAGS) break
            if (key !is String || raw !is String || key in exact || key == localizedKey || !keeps(key)) continue
            val localized = key.startsWith("name:")
            if (localized && localizedNames >= MAX_LOCALIZED_NAMES) continue
            val value = clamp(raw) ?: continue
            kept[key] = value
            if (localized) localizedNames++
        }
        return kept
    }
}
