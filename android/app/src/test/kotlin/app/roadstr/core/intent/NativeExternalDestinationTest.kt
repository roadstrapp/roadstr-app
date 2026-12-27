package app.roadstr.core.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeExternalDestinationTest {
    @Test
    fun `Tankful destination contract is accepted and normalized`() {
        val destination = NativeExternalDestinationProtocol.decode(
            action = NativeExternalDestinationProtocol.ACTION_SEND,
            mimeType = "application/json",
            payload = """{"label":"  Fuel Torino  ","lat":45.0703,"lon":7.6869}""",
        )

        assertEquals(
            NativeExternalDestination("Fuel Torino", 45.0703, 7.6869),
            destination,
        )
    }

    @Test
    fun `wrong action MIME malformed and open JSON objects are rejected`() {
        val valid = """{"label":"Fuel","lat":45.0,"lon":7.0}"""
        assertNull(NativeExternalDestinationProtocol.decode("android.intent.action.VIEW", "application/json", valid))
        assertNull(NativeExternalDestinationProtocol.decode(NativeExternalDestinationProtocol.ACTION_SEND, "text/plain", valid))
        assertNull(NativeExternalDestinationProtocol.decodePayload("not-json"))
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"Fuel","lat":45.0,"lon":7.0,"url":"https://example.com"}"""))
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"Fuel","label":"Other","lat":45.0,"lon":7.0}"""))
    }

    @Test
    fun `coordinates labels numeric types and payload size are bounded`() {
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"Fuel","lat":91,"lon":7}"""))
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"Fuel","lat":45,"lon":-181}"""))
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"Fuel","lat":"45","lon":7}"""))
        assertNull(NativeExternalDestinationProtocol.decodePayload("""{"label":"","lat":45,"lon":7}"""))
        assertNull(
            NativeExternalDestinationProtocol.decodePayload(
                """{"label":"${"x".repeat(NativeExternalDestinationProtocol.MAX_LABEL_CHARS + 1)}","lat":45,"lon":7}""",
            ),
        )
        assertNull(
            NativeExternalDestinationProtocol.decodePayload(
                " ".repeat(NativeExternalDestinationProtocol.MAX_PAYLOAD_BYTES + 1),
            ),
        )
        assertNull(
            NativeExternalDestinationProtocol.decodePayload(
                """{"label":"Fuel\u202ESpot","lat":45,"lon":7}""",
            ),
        )
        assertNull(
            NativeExternalDestinationProtocol.decodePayload(
                """{"label":"Fuel\u200BSpot","lat":45,"lon":7}""",
            ),
        )
    }

    @Test
    fun `inbox supports cold start singleTop replacement and exact consumption`() {
        val inbox = NativeExternalDestinationInbox()
        assertTrue(inbox.offer(
            NativeExternalDestinationProtocol.ACTION_SEND,
            NativeExternalDestinationProtocol.MIME_JSON,
            """{"label":"First","lat":45,"lon":7}""",
        ))
        val first = inbox.requests.value!!
        assertFalse(inbox.consume(first.revision + 1))
        assertEquals(first, inbox.requests.value)

        assertTrue(inbox.offer(
            NativeExternalDestinationProtocol.ACTION_SEND,
            "application/json; charset=utf-8",
            """{"label":"Second","lat":46,"lon":8}""",
        ))
        val second = inbox.requests.value!!
        assertTrue(second.revision > first.revision)
        assertEquals("Second", (second as NativeExternalDestinationRequest).destination.label)
        assertFalse(second.confirm)
        assertTrue(inbox.consume(second.revision))
        assertNull(inbox.requests.value)
    }

    @Test
    fun `a geo link waits for a confirmation and an address becomes a search`() {
        val inbox = NativeExternalDestinationInbox()
        assertTrue(inbox.offerGeoLink("geo:0,0?q=45.44,10.99(Verde)"))
        val place = inbox.requests.value as NativeExternalDestinationRequest
        assertEquals(NativeExternalDestination("Verde", 45.44, 10.99), place.destination)
        assertTrue(place.confirm)

        assertTrue(inbox.offerGeoLink("geo:45.44,10.99"))
        assertEquals("45.44000, 10.99000", (inbox.requests.value as NativeExternalDestinationRequest).destination.label)

        assertTrue(inbox.offerGeoLink("geo:0,0?q=Via%20Roma%205"))
        val search = inbox.requests.value as NativeExternalSearchRequest
        assertEquals("Via Roma 5", search.query)
        assertTrue(search.revision > place.revision)

        // What cannot be read leaves the last request as it is.
        assertFalse(inbox.offerGeoLink("geo:0,0"))
        assertFalse(inbox.offerGeoLink(null))
        assertEquals(search, inbox.requests.value)
    }
}
