package app.roadstr.service.network

import app.roadstr.core.network.PublicAddressPolicy
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/**
 * Keeps requests to URLs chosen by strangers (a Lightning address, a profile
 * picture, an offline package link) off the phone's own network.
 *
 * Three layers, because each one alone has a gap:
 * - an IP-literal host is refused before any connection, since OkHttp connects
 *   to literals without asking the [Dns];
 * - host names resolve through [dns], which only returns public addresses;
 * - a network interceptor checks the address the socket actually reached,
 *   which also covers redirects and any resolver that slips past [dns].
 *
 * With a proxy configured the proxy resolves names itself, so only the literal
 * check applies to the target; the user's proxy choice is kept.
 */
object PublicNetworkGuard {
    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            if (addresses.isEmpty() || addresses.any { !PublicAddressPolicy.isPublic(it.address) }) {
                throw UnknownHostException("Host did not resolve to a public address")
            }
            return addresses
        }
    }

    /** Application interceptor: refuses a non-public IP literal before connecting. */
    val literalHostCheck: Interceptor = Interceptor { chain ->
        val host = chain.request().url.host
        if (!PublicAddressPolicy.isAllowedHost(host)) {
            throw NonPublicDestinationException("Refused a non-public address: $host")
        }
        chain.proceed(chain.request())
    }

    /** Network interceptor: refuses when the open connection reached a non-public address. */
    val connectedAddressCheck: Interceptor = Interceptor { chain ->
        val route = chain.connection()?.route()
            ?: throw NonPublicDestinationException("No connection to check")
        if (route.proxy.type() == Proxy.Type.DIRECT) {
            val address = route.socketAddress.address
            if (address == null || !PublicAddressPolicy.isPublic(address.address)) {
                throw NonPublicDestinationException("Connected to a non-public address")
            }
        }
        chain.proceed(chain.request())
    }

    /** Adds all three layers to [builder]. */
    fun install(builder: OkHttpClient.Builder): OkHttpClient.Builder = builder
        .dns(dns)
        .addInterceptor(literalHostCheck)
        .addNetworkInterceptor(connectedAddressCheck)
}

class NonPublicDestinationException(message: String) : IOException(message)
