package org.andhole.android.core.dns.server

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.andhole.android.core.dns.codec.DnsCodec
import org.andhole.android.core.dns.codec.DnsConstants
import org.andhole.android.core.dns.upstream.DnsUpstream
import org.andhole.android.core.filter.rules.CompiledMatcher
import org.andhole.android.core.filter.rules.FilterDecision
import org.andhole.android.core.filter.rules.RuleKind
import java.net.InetAddress

class DnsServerController(
    private val scope: CoroutineScope,
    private val listenAddress: InetAddress = InetAddress.getByName("127.0.0.1"),
    private val matcher: CompiledMatcher? = null,
    private val upstream: DnsUpstream? = null,
    private val localRecords: List<StaticDnsRr> = emptyList(),
    private val onQueryLog: (suspend (DnsQueryLogEvent) -> Unit)? = null,
    private val blockingMode: BlockingMode = BlockingMode.NULL,
    private val blockingIpv4: ByteArray? = null,
    private val blockingIpv6: ByteArray? = null,
    cacheMaxEntries: Int = 256,
    cacheTtlMs: Long = 120_000L,
    /**
     * Returns the epoch-ms at which blocking resumes (or 0 if not paused). Evaluated on every
     * query so changes take effect without a controller rebuild. `Long.MAX_VALUE` = indefinite.
     */
    private val pauseUntilSupplier: () -> Long = { 0L },
    /**
     * Optional inbound rate cap evaluated on every query. When [QueryRateLimiter.tryAdmit] returns
     * false, the controller answers REFUSED (RCode 5) without consulting the matcher or the
     * upstream. Pi-hole default is 1000 queries / 60 s per client (here: global).
     */
    private val rateLimiter: QueryRateLimiter? = null,
    /**
     * Resolves the local UID + package label for a query origin. Returns null when the platform
     * can't supply attribution (API < 29) or the lookup fails; the controller stores nulls in the
     * log row in that case so the dashboard simply won't show that query in the per-app card.
     */
    private val originResolver: (QueryOrigin) -> Pair<Int?, String?> = { _ -> null to null },
) {
    private val bindLock = Any()

    private var udp: UdpDnsServer? = null
    private var tcp: TcpDnsServer? = null
    private val cache = SimpleDnsCache(cacheMaxEntries, cacheTtlMs)

    /** Drop every cached entry; used by Settings "Flush cache" action. */
    fun flushCache() {
        cache.clear()
    }

    var port: Int = 53_535
        private set

    /**
     * Binds UDP and TCP on [listenAddress]:[port] before returning, so clients (VPN forwarders,
     * sing-box) do not race a "listener running" state against an unbound socket.
     */
    suspend fun start(port: Int) {
        lateinit var udpBound: CompletableDeferred<Unit>
        lateinit var tcpBound: CompletableDeferred<Unit>
        lateinit var udpSrv: UdpDnsServer
        lateinit var tcpSrv: TcpDnsServer
        val handler: suspend (ByteArray, QueryOrigin?) -> ByteArray? = { packet, origin ->
            handleQuery(packet, origin)
        }
        synchronized(bindLock) {
            stop()
            this.port = port
            udpSrv = UdpDnsServer(scope, listenAddress, port, handler)
            tcpSrv = TcpDnsServer(scope, listenAddress, port, handler)
            udpBound = udpSrv.start()
            tcpBound = tcpSrv.start()
            udp = udpSrv
            tcp = tcpSrv
        }
        try {
            withTimeout(15_000L) {
                udpBound.await()
                tcpBound.await()
            }
        } catch (e: TimeoutCancellationException) {
            stop()
            throw IllegalStateException("DNS listener bind timed out after 15s", e)
        } catch (e: Throwable) {
            stop()
            throw e
        }
    }

    fun stop() {
        synchronized(bindLock) {
            udp?.stop()
            tcp?.stop()
            udp = null
            tcp = null
            // Brief yield so the OS releases loopback UDP/TCP sockets before the next bind
            // (instrumented suites restart the listener rapidly; EADDRINUSE otherwise).
            try {
                Thread.sleep(150L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private suspend fun handleQuery(packet: ByteArray, origin: QueryOrigin? = null): ByteArray? {
        val startedAt = System.currentTimeMillis()
        var responseCode = 0
        var decisionStr = "pass"
        var matchedRuleId: Long? = null
        var matchedSourceId: Long? = null
        val (originUid, originPackage) = origin?.let(originResolver) ?: (null to null)
        val (queryId, questions) = DnsCodec.parseQuestions(packet)
        if (questions.size != 1) return null
        val q = questions.first()
        val normalized = q.qname.trim().lowercase()

        if (normalized == "test.pi-hole.local." && q.qtype == DnsConstants.QTYPE_A) {
            val answer = DnsCodec.buildARecordAnswer(
                q.qname,
                60,
                DnsCodec.ipv4Bytes(192, 0, 2, 1),
            )
            decisionStr = "allowed"
            val resp = DnsCodec.buildResponseQuery(queryId, q, answer)
            emitQueryLogIfNeeded(
                startedAt,
                q.qname,
                q.qtype,
                decisionStr,
                matchedRuleId,
                matchedSourceId,
                responseCode,
                resp,
                fromCache = false,
                originUid = originUid,
                originPackage = originPackage,
            )
            return resp
        }

        StaticDnsResponder.buildAnswerPayloadIfHit(q.qname, q.qtype, localRecords)?.let { payload ->
            decisionStr = "allowed"
            val resp = DnsCodec.buildResponseQuery(queryId, q, payload)
            emitQueryLogIfNeeded(
                startedAt,
                q.qname,
                q.qtype,
                decisionStr,
                matchedRuleId,
                matchedSourceId,
                responseCode,
                resp,
                fromCache = false,
                originUid = originUid,
                originPackage = originPackage,
            )
            return resp
        }

        if (rateLimiter?.tryAdmit(startedAt) == false) {
            decisionStr = "rate_limited"
            val refused = buildRefusedResponse(queryId, q)
            responseCode = DNS_RCODE_REFUSED
            emitQueryLogIfNeeded(
                startedAt,
                q.qname,
                q.qtype,
                decisionStr,
                matchedRuleId,
                matchedSourceId,
                responseCode,
                refused,
                fromCache = false,
                originUid = originUid,
                originPackage = originPackage,
            )
            return refused
        }

        val pauseUntil = pauseUntilSupplier()
        val pausedNow = pauseUntil > 0L && startedAt < pauseUntil

        val m = matcher
        if (m != null && !pausedNow) {
            val matchDecision = m.match(q.qname)
            when (matchDecision) {
                is FilterDecision.Block -> {
                    decisionStr = "blocked"
                    when (matchDecision.reason) {
                        RuleKind.SUBSCRIBED_DENY ->
                            matchedSourceId = MATCHED_SUBSCRIBED_LIST_SENTINEL
                        RuleKind.EXACT_DENY,
                        RuleKind.REGEX_DENY,
                        ->
                            matchedRuleId = MATCHED_CUSTOM_RULE_SENTINEL
                        else -> Unit
                    }
                    val resp = BlockedResponseBuilder.build(
                        queryId,
                        q,
                        blockingMode,
                        configuredIpv4 = blockingIpv4,
                        configuredIpv6 = blockingIpv6,
                    ) ?: return null
                    responseCode = readRcode(resp)
                    emitQueryLogIfNeeded(
                        startedAt,
                        q.qname,
                        q.qtype,
                        decisionStr,
                        matchedRuleId,
                        matchedSourceId,
                        responseCode,
                        resp,
                        fromCache = false,
                    )
                    return resp
                }
                FilterDecision.Allow,
                FilterDecision.Pass,
                -> { /* continue */ }
            }
            if (matchDecision is FilterDecision.Allow) decisionStr = "allowed"
        }

        val u = upstream
        if (u != null) {
            cache.get(q.qname, q.qtype, startedAt)?.let { cached ->
                if (DnsCodec.isValidResponseForQuery(queryId, cached)) {
                    responseCode = readRcode(cached)
                    emitQueryLogIfNeeded(
                        startedAt,
                        q.qname,
                        q.qtype,
                        decisionStr,
                        matchedRuleId,
                        matchedSourceId,
                        responseCode,
                        cached,
                        fromCache = true,
                        originUid = originUid,
                        originPackage = originPackage,
                    )
                    return cached
                }
            }

            val resp = withContext(Dispatchers.IO) { u.forward(packet) }
            if (resp == null || !DnsCodec.isValidResponseForQuery(queryId, resp)) {
                Log.w(
                    "AndHoleDns",
                    "upstream: null or id mismatch for qname=${q.qname} qtype=${q.qtype} (see logcat AndHoleDns)",
                )
            }
            if (resp != null && DnsCodec.isValidResponseForQuery(queryId, resp)) {
                responseCode = readRcode(resp)
                if (m != null && !pausedNow && responseContainsBlockedCnameTarget(resp, m)) {
                    decisionStr = "blocked"
                    matchedSourceId = matchedSourceId ?: MATCHED_SUBSCRIBED_LIST_SENTINEL
                    val blockResp = BlockedResponseBuilder.build(
                        queryId,
                        q,
                        blockingMode,
                        configuredIpv4 = blockingIpv4,
                        configuredIpv6 = blockingIpv6,
                    )
                    if (blockResp != null) {
                        responseCode = readRcode(blockResp)
                        emitQueryLogIfNeeded(
                            startedAt,
                            q.qname,
                            q.qtype,
                            decisionStr,
                            matchedRuleId,
                            matchedSourceId,
                            responseCode,
                            blockResp,
                            fromCache = false,
                        )
                        return blockResp
                    }
                }
                cache.putIfNoError(q.qname, q.qtype, resp, startedAt)
                emitQueryLogIfNeeded(
                    startedAt,
                    q.qname,
                    q.qtype,
                    decisionStr,
                    matchedRuleId,
                    matchedSourceId,
                    responseCode,
                    resp,
                    fromCache = false,
                )
                return resp
            }
            val servfail = try {
                DnsCodec.buildServFailFromQuery(packet)
            } catch (_: IllegalArgumentException) {
                null
            }
            if (servfail != null) {
                responseCode = DnsConstants.RCODE_SERVFAIL
                emitQueryLogIfNeeded(
                    startedAt,
                    q.qname,
                    q.qtype,
                    decisionStr,
                    matchedRuleId,
                    matchedSourceId,
                    responseCode,
                    servfail,
                    fromCache = false,
                )
            }
            return servfail
        }

        emitQueryLogIfNeeded(
            startedAt,
            q.qname,
            q.qtype,
            decisionStr,
            matchedRuleId,
            matchedSourceId,
            responseCode,
            null,
            fromCache = false,
        )
        return null
    }

    private fun responseContainsBlockedCnameTarget(resp: ByteArray, m: CompiledMatcher): Boolean {
        var blocked = false
        DnsCodec.forEachCnameTargetInAnswers(resp) { target ->
            if (m.match(target) is FilterDecision.Block) blocked = true
        }
        return blocked
    }

    private fun readRcode(response: ByteArray): Int {
        if (response.size < 4) return 0
        val flags = ((response[2].toInt() and 0xFF) shl 8) or (response[3].toInt() and 0xFF)
        return flags and 0xF
    }

    private suspend fun emitQueryLogIfNeeded(
        startedAtEpochMs: Long,
        qname: String,
        qtype: Int,
        decision: String,
        matchedRuleId: Long?,
        matchedSourceId: Long?,
        responseCode: Int,
        response: ByteArray?,
        fromCache: Boolean,
        originUid: Int? = null,
        originPackage: String? = null,
    ) {
        val cb = onQueryLog ?: return
        val now = System.currentTimeMillis()
        val latency = (now - startedAtEpochMs).coerceAtLeast(0L)
        cb(
            DnsQueryLogEvent(
                timestampEpochMs = startedAtEpochMs,
                qname = qname,
                qtype = qtype,
                decision = decision,
                matchedRuleId = matchedRuleId,
                matchedSourceId = matchedSourceId,
                responseCode = responseCode,
                latencyMs = latency,
                answeredFromCache = fromCache,
                originUid = originUid,
                originPackage = originPackage,
            ),
        )
    }

    private fun buildRefusedResponse(queryId: Int, question: org.andhole.android.core.dns.codec.DnsQuestion): ByteArray {
        val qnameWire = DnsCodec.encodeName(question.qname)
        val total = 12 + qnameWire.size + 4
        val buf = java.nio.ByteBuffer.allocate(total).order(java.nio.ByteOrder.BIG_ENDIAN)
        buf.putShort(queryId.toShort())
        // QR=1, AA=0, RA=1, RCODE=REFUSED(5)
        val flags = 0x8080 or DNS_RCODE_REFUSED
        buf.putShort(flags.toShort())
        buf.putShort(1)
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        buf.put(qnameWire)
        buf.putShort(question.qtype.toShort())
        buf.putShort(question.qclass.toShort())
        return buf.array()
    }

    companion object {
        /**
         * Sentinel attribution values used when the matcher can classify source class but has no DB IDs.
         */
        const val MATCHED_SUBSCRIBED_LIST_SENTINEL: Long = -1L
        const val MATCHED_CUSTOM_RULE_SENTINEL: Long = -2L

        const val DNS_RCODE_REFUSED: Int = 5
    }
}
