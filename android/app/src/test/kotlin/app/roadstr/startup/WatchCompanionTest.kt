package app.roadstr.startup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WatchCompanionTest {
    @Test
    fun `the pinned digest is a whole SHA-256`() {
        val digest = WatchCompanion.digestBytes()
        assertEquals(32, digest.size)
        assertEquals(WatchCompanion.CERTIFICATE_SHA256, digest.joinToString("") { "%02x".format(it) })
    }

    @Test
    fun `no signer, another signer and several signers are all refused`() {
        val stranger = "another certificate".toByteArray()
        assertFalse(WatchCompanion.signedByAuthor(emptyList()))
        assertFalse(WatchCompanion.signedByAuthor(listOf(stranger)))
        assertFalse(WatchCompanion.signedByAuthor(listOf(stranger, stranger)))
        // The digest is public: presenting it in place of the certificate proves nothing.
        assertFalse(WatchCompanion.signedByAuthor(listOf(WatchCompanion.digestBytes())))
    }
}
