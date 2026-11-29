package app.roadstr.service.network

import java.io.IOException
import java.net.InetAddress
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A local server stands in for a LAN or on-device service that a stranger's URL points at. */
class PublicNetworkGuardTest {
    private val server = MockWebServer()

    @Before
    fun start() {
        server.enqueue(MockResponse().setBody("secret"))
        server.start(InetAddress.getByName("127.0.0.1"), 0)
    }

    @After
    fun stop() = server.shutdown()

    private fun get(client: OkHttpClient, url: String) =
        client.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string() }

    @Test
    fun `an IP literal host is refused before any connection`() {
        val client = PublicNetworkGuard.install(OkHttpClient.Builder()).build()
        val error = assertThrows(IOException::class.java) {
            get(client, "http://127.0.0.1:${server.port}/")
        }
        assertTrue(error is NonPublicDestinationException)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a name resolving to loopback is refused by the resolver`() {
        val client = PublicNetworkGuard.install(OkHttpClient.Builder()).build()
        assertThrows(IOException::class.java) { get(client, "http://localhost:${server.port}/") }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `the connected address is checked even if a resolver lets loopback through`() {
        // Simulates DNS rebinding or a resolver that skips the policy.
        val leaky = object : Dns {
            override fun lookup(hostname: String) = listOf(InetAddress.getByName("127.0.0.1"))
        }
        val client = PublicNetworkGuard.install(OkHttpClient.Builder()).dns(leaky).build()
        assertThrows(NonPublicDestinationException::class.java) {
            get(client, "http://public.example:${server.port}/")
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `without the guard the same request reaches the local server`() {
        // Control: proves the tests above fail for the right reason.
        assertEquals("secret", get(OkHttpClient(), "http://127.0.0.1:${server.port}/"))
    }
}
