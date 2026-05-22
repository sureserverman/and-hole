package org.andhole.android.resolver

import android.util.Log
import java.io.Closeable
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.andhole.android.core.dns.upstream.DnsUpstream
import org.andhole.android.core.upstream.doh.DohClient
import org.andhole.android.core.upstream.dot.DotClient
import org.andhole.android.core.upstream.transport.StreamDialer
import org.andhole.android.core.upstream.udp.UdpDnsClient
import org.andhole.android.data.runtime.DnsUpstreamDebugStatus
import org.andhole.android.data.runtime.DnsUpstreamStatus
import org.andhole.android.data.runtime.UpstreamResolver

/**
 * Multi-transport fanout: walks enabled resolvers in [sortOrder] and dispatches each query through
 * the resolver's chosen kind (DOT / DOH / UDP). Retries each endpoint up to [PER_ENDPOINT_ATTEMPTS]
 * with exponential backoff on transient failures; fails over to the next resolver on persistent
 * error.
 *
 * Stage 6 replacement for the DoT-only [DotDnsUpstream]; that class is kept for now to keep the
 * service's startup path unchanged when no DoH/UDP resolvers are configured, but new wiring should
 * point here.
 */
class MultiUpstreamFanout(
    private val resolvers: List<UpstreamResolver>,
    private val directDialer: () -> StreamDialer,
) : DnsUpstream, Closeable {

    private data class Endpoint(
        val resolver: UpstreamResolver,
        val display: String,
        val send: suspend () -> Unit, // dummy slot — clients hold their own state
        val exchange: suspend (ByteArray) -> ByteArray,
        val closeable: Closeable?,
    )

    private val endpoints: List<Endpoint> = resolvers
        .filter { it.enabled }
        .sortedBy { it.sortOrder }
        .map { r ->
            val display = "${r.label} [${r.kind}] (${r.host}:${r.port})"
            when (r.kind) {
                "DOH" -> {
                    val client = DohClient(host = r.host, port = r.port, path = r.dohPath)
                    Endpoint(
                        resolver = r,
                        display = display,
                        send = {},
                        exchange = { q -> withContext(Dispatchers.IO) { client.exchange(q) } },
                        closeable = null,
                    )
                }
                "UDP" -> {
                    val client = UdpDnsClient(host = r.host, port = r.port)
                    Endpoint(
                        resolver = r,
                        display = display,
                        send = {},
                        exchange = { q -> withContext(Dispatchers.IO) { client.exchange(q) } },
                        closeable = null,
                    )
                }
                else /* DOT default */ -> {
                    val client = DotClient(
                        upstreamHost = r.host,
                        upstreamPort = r.port,
                        tlsServerNameOverride = r.tlsServerName,
                    )
                    Endpoint(
                        resolver = r,
                        display = display,
                        send = {},
                        exchange = { q -> client.exchange(directDialer(), q) },
                        closeable = client,
                    )
                }
            }
        }

    override suspend fun forward(query: ByteArray): ByteArray? = withContext(Dispatchers.IO) {
        if (endpoints.isEmpty()) {
            DnsUpstreamStatus.status =
                DnsUpstreamDebugStatus(lastFailureMessage = "No enabled upstream resolvers configured")
            return@withContext null
        }
        var failoverCount = 0L
        var lastFailedResolver: String? = null
        var lastFailureMessage: String? = null
        for ((index, ep) in endpoints.withIndex()) {
            repeat(PER_ENDPOINT_ATTEMPTS) { attempt ->
                try {
                    Log.d(TAG, "upstream ${ep.display} attempt ${attempt + 1}/$PER_ENDPOINT_ATTEMPTS")
                    val reply = ep.exchange(query)
                    DnsUpstreamStatus.status =
                        DnsUpstreamDebugStatus(
                            activeResolver = ep.display,
                            lastFailedResolver = lastFailedResolver,
                            lastFailureMessage = lastFailureMessage,
                            failoverCount = failoverCount,
                            lastFailoverEvent = if (failoverCount > 0) "$lastFailedResolver -> ${ep.display}" else null,
                        )
                    return@withContext reply
                } catch (e: Exception) {
                    lastFailedResolver = ep.display
                    lastFailureMessage = "${ep.display} ${e.javaClass.simpleName}: ${e.message}"
                    Log.w(TAG, "upstream fail ${ep.display} ${e.javaClass.simpleName}: ${e.message}")
                    if (attempt < PER_ENDPOINT_ATTEMPTS - 1 && isTransientUpstreamFailure(e)) {
                        delay(RETRY_BACKOFF_MS * (attempt + 1))
                    } else if (attempt == PER_ENDPOINT_ATTEMPTS - 1 && index < endpoints.lastIndex) {
                        failoverCount += 1
                    }
                }
            }
        }
        Log.e(TAG, "upstream exhausted all endpoints")
        DnsUpstreamStatus.status =
            DnsUpstreamDebugStatus(
                lastFailedResolver = lastFailedResolver,
                lastFailureMessage = lastFailureMessage ?: "upstream exhausted all endpoints",
                failoverCount = failoverCount,
            )
        null
    }

    override fun close() {
        endpoints.forEach { runCatching { it.closeable?.close() } }
    }

    companion object {
        private const val TAG = "AndHoleDns"
        private const val PER_ENDPOINT_ATTEMPTS: Int = 3
        private const val RETRY_BACKOFF_MS: Long = 450L

        private fun isTransientUpstreamFailure(e: Throwable): Boolean = when (e) {
            is SocketTimeoutException,
            is SSLException,
            is IOException,
            -> true
            else -> e.cause?.let { isTransientUpstreamFailure(it) } == true
        }
    }
}
