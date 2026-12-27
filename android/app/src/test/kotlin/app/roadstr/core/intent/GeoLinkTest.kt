package app.roadstr.core.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoLinkTest {
    private fun point(lat: Double, lon: Double, label: String? = null) = GeoLink.Point(lat, lon, label)

    @Test
    fun `a plain point is read with or without the optional parts`() {
        assertEquals(point(45.44, 10.99), GeoLink.parse("geo:45.44,10.99"))
        assertEquals(point(-33.9, 151.2), GeoLink.parse("GEO:-33.9,151.2,20;u=35"))
        assertEquals(point(45.44, 10.99), GeoLink.parse("geo:45.44,10.99?z=16"))
        assertEquals(point(45.44, 10.99), GeoLink.parse(" geo:45.44%2C10.99 "))
        assertEquals(point(0.0, 10.99), GeoLink.parse("geo:0,10.99"))
        assertEquals(point(0.00001, 0.0), GeoLink.parse("geo:1.0E-5,0"))
    }

    @Test
    fun `a point named by the query keeps its label`() {
        assertEquals(point(45.44, 10.99, "Verde"), GeoLink.parse("geo:0,0?q=45.44,10.99(Verde)&z=1"))
        assertEquals(point(45.44, 10.99, "Bar (centro)"), GeoLink.parse("geo:0,0?z=1&q=45.44%2C10.99%20(Bar%20(centro))"))
        assertEquals(point(45.44, 10.99, "Caffè"), GeoLink.parse("geo:45.44,10.99?q=45.44,10.99(Caff%C3%A8)"))
        assertEquals(point(45.44, 10.99, "Verde"), GeoLink.parse("geo:45.44,10.99?q=Verde"))
        assertEquals(point(45.44, 10.99), GeoLink.parse("geo:45.44,10.99?q=45.44%2C10.99&z=16"))
        assertEquals(point(45.44, 10.99), GeoLink.parse("geo:?q=45.44,10.99()"))
    }

    @Test
    fun `an address is what calendars send`() {
        assertEquals(GeoLink.Address("Via Roma 5, Verona"), GeoLink.parse("geo:0,0?q=Via%20Roma%205%2C%20Verona"))
        assertEquals(GeoLink.Address("Via Roma 5, Verona"), GeoLink.parse("geo:0,0?q=Via+Roma+5,+Verona"))
        assertEquals(GeoLink.Address("Via Roma 5 37100 Verona"), GeoLink.parse("geo:0,0?q=Via%20Roma%205%0A37100%20%20Verona"))
        assertEquals(GeoLink.Address("Fish & Chips"), GeoLink.parse("geo:0,0?q=Fish%20%26%20Chips"))
        assertEquals(GeoLink.Address("Main St #5"), GeoLink.parse("geo:0,0?q=Main St #5"))
        assertEquals(GeoLink.Address("100% Pizza"), GeoLink.parse("geo:0,0?q=100% Pizza"))
        // Numbers that begin an address are not coordinates.
        assertEquals(GeoLink.Address("12, 34 Main Street"), GeoLink.parse("geo:0,0?q=12, 34 Main Street"))
    }

    @Test
    fun `what names no place is refused`() {
        for (link in listOf(
            null, "", "geo:", "geo:0,0", "geo:0,0?z=3", "geo:0,0?q=", "geo:0,0?q=%20%0A", "geo:45", "geo:1,2,3,4",
            "geo:95,10", "geo:45,200", "geo:NaN,10", "geo:Infinity,10", "geo:a,b?q=Verona", "geo:0,0?q=95.0,10.0",
            "geo:%zz,1", "https://example.org/?q=45,10", "geo:0,0?q=" + "a".repeat(GeoLink.MAX_LINK_CHARS),
        )) {
            assertNull("$link", GeoLink.parse(link))
        }
    }

    @Test
    fun `text is bounded and cannot hide characters`() {
        assertEquals(GeoLink.Address("Via Roma"), GeoLink.parse("geo:0,0?q=Via%E2%80%AE%20Ro%E2%80%8Bma%00"))
        val long = GeoLink.parse("geo:0,0?q=" + "a".repeat(199) + "\uD83D\uDE97") as GeoLink.Address
        assertEquals("a".repeat(199), long.text)
        val label = (GeoLink.parse("geo:1,2?q=" + "b".repeat(900)) as GeoLink.Point).label
        assertTrue(label!!.length <= GeoLink.MAX_TEXT_CHARS)
    }
}
