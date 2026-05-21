package org.andhole.android.resolver

import android.util.Log
import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.andhole.android.core.dns.upstream.DnsUpstream
import org.andhole.android.core.upstream.dot.DotClient
import org.andhole.android.core.upstream.transport.StreamDialer
import org.andhole.android.data.runtime.DnsUpstreamDebugStatus
import org.andhole.android.data.runtime.DnsUpstreamStatus
import org.andhole.android.data.runtime.UpstreamResolver
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

/** Direct DNS-over-TLS upstream (no Tor). */
class DotDnsUpstream(
    private val resolvers: List<UpstreamResolver>,
    private val directDialer: () -> StreamDialer,
) : DnsUpstream, Closeable {
    private val dotClients: List<DotClient> =
        resolvers
            .filter { it.enabled }
            .sortedBy { it.sortOrder }
            .map { resolver ->
                DotClient(
                    upstreamHost = resolver.host,
                    upstreamPort = resolver.port,
                    tlsServerNameOverride = resolver.tlsServerName,
                )
            }
    private val resolverNames: List<String> =
        resolvers
            .filter { it.enabled }
            .sortedBy { it.sortOrder }
            .map { "${it.label} (${it.host}:${it.port})" }

    override suspend fun forward(query: ByteArray): ByteArray? =
        withContext(Dispatchers.IO) {
            if (dotClients.isEmpty()) {
                DnsUpstreamStatus.status =
                    DnsUpstreamDebugStatus(
                        lastFailureMessage = "No enabled upstream resolvers configured",
                    )
                return@withContext null
            }

            var failoverCount = 0L
            var lastFailedResolver: String? = null
            var lastFailureMessage: String? = null
            for ((index, client) in dotClients.withIndex()) {
                val resolverName = resolverNames[index]
                repeat(PER_ENDPOINT_ATTEMPTS) { attempt ->
                    try {
                        Log.d(TAG, "upstream ${client.host}:${client.port} attempt ${attempt + 1}/$PER_ENDPOINT_ATTEMPTS")
                        val reply = client.exchange(directDialer(), query)
                        Log.i(TAG, "upstream OK ${client.host}:${client.port} replyBytes=${reply.size}")
                        DnsUpstreamStatus.status =
                            DnsUpstreamDebugStatus(
                                activeResolver = resolverName,
                                lastFailedResolver = lastFailedResolver,
                                lastFailureMessage = lastFailureMessage,
                                failoverCount = failoverCount,
                                lastFailoverEvent = if (failoverCount > 0) "$lastFailedResolver -> $resolverName" else null,
                            )
                        return@withContext reply
                    } catch (e: Exception) {
                        lastFailedResolver = resolverName
                        lastFailureMessage = "${client.host}:${client.port} ${e.javaClass.simpleName}: ${e.message}"
                        Log.w(TAG, "upstream fail ${client.host}:${client.port} ${e.javaClass.simpleName}: ${e.message}")
                        if (attempt < PER_ENDPOINT_ATTEMPTS - 1 && isTransientUpstreamFailure(e)) {
                            val backoff = RETRY_BACKOFF_MS * (attempt + 1)
                            delay(backoff)
                        } else if (attempt == PER_ENDPOINT_ATTEMPTS - 1 && index < dotClients.lastIndex) {
                            failoverCount += 1
                        }
                    }
                }
            }
            Log.e(TAG, "upstream exhausted all DoT endpoints")
            DnsUpstreamStatus.status =
                DnsUpstreamDebugStatus(
                    lastFailedResolver = lastFailedResolver,
                    lastFailureMessage = lastFailureMessage ?: "upstream exhausted all DoT endpoints",
                    failoverCount = failoverCount,
                )
            null
        }

    suspend fun prewarm() {
        withContext(Dispatchers.IO) {
            for ((index, client) in dotClients.withIndex()) {
                repeat(PER_ENDPOINT_ATTEMPTS) { attempt ->
                    try {
                        client.ensureConnected(directDialer())
                        DnsUpstreamStatus.status =
                            DnsUpstreamDebugStatus(
                                activeResolver = resolverNames.getOrNull(index),
                            )
                        return@withContext
                    } catch (e: Exception) {
                        DnsUpstreamStatus.status =
                            DnsUpstreamDebugStatus(
                                lastFailedResolver = resolverNames.getOrNull(index),
                                lastFailureMessage = "${client.host}:${client.port} ${e.javaClass.simpleName}: ${e.message}",
                            )
                        if (attempt < PER_ENDPOINT_ATTEMPTS - 1 && isTransientUpstreamFailure(e)) {
                            delay(RETRY_BACKOFF_MS * (attempt + 1))
                        }
                    }
                }
            }
        }
    }

    override fun close() {
        dotClients.forEach { client ->
            runCatching { client.close() }
        }
    }

    companion object {
        private const val TAG = "AndHoleDns"
        private const val PER_ENDPOINT_ATTEMPTS: Int = 3
        private const val RETRY_BACKOFF_MS: Long = 450L

        private fun isTransientUpstreamFailure(e: Throwable): Boolean =
            when (e) {
                is SocketTimeoutException,
                is SSLException,
                is IOException,
                -> true
                else -> e.cause?.let { isTransientUpstreamFailure(it) } == true
            }
    }
}
