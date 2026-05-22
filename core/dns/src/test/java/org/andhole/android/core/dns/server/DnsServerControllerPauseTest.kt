package org.andhole.android.core.dns.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.andhole.android.core.dns.codec.DnsCodec
import org.andhole.android.core.dns.codec.DnsConstants
import org.andhole.android.core.dns.codec.DnsQuestion
import org.andhole.android.core.dns.upstream.DnsUpstream
import org.andhole.android.core.filter.rules.CompiledMatcher
import org.andhole.android.core.filter.trie.SuffixTrie
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicLong

/**
 * Task 2.1: when [pauseUntilSupplier] returns a future epoch-ms, the matcher's Block decisions are
 * suppressed and the controller forwards as-if no rule matched. Resumed paused → blocking reapplies
 * without any rebuild. Stub upstream so the test stays JVM-only.
 */
class DnsServerControllerPauseTest {

    private class StubAnswerUpstream(private val answerIpv4: ByteArray) : DnsUpstream {
        override suspend fun forward(query: ByteArray): ByteArray? {
            val (queryId, questions) = DnsCodec.parseQuestions(query)
            val q = questions.first()
            val answer = DnsCodec.buildARecordAnswer(q.qname, 60, answerIpv4)
            return DnsCodec.buildResponseQuery(queryId, q, answer)
        }
    }

    @Test
    fun whenPaused_blockedQuery_isForwarded() = runBlocking {
        val trie = SuffixTrie()
        trie.insertReversedLabels(listOf("com", "blocked"))
        val matcher = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = trie,
            regexAllow = emptyList(),
            regexDeny = emptyList(),
        )
        val pauseUntil = AtomicLong(System.currentTimeMillis() + 60_000L)
        val upstreamAnswer = byteArrayOf(10, 0, 0, 7)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val port = ServerSocket(0).use { it.localPort }
        val controller = DnsServerController(
            scope,
            matcher = matcher,
            upstream = StubAnswerUpstream(upstreamAnswer),
            pauseUntilSupplier = { pauseUntil.get() },
        )
        try {
            controller.start(port)
            val response = exchangeAQuery("evil.blocked.com.", port)
            assertEquals(byteArrayOf(10, 0, 0, 7).toList(), lastNBytes(response, 4).toList())
        } finally {
            controller.stop()
        }
    }

    @Test
    fun whenResumed_blockedQuery_returnsNullAnswer() = runBlocking {
        val trie = SuffixTrie()
        trie.insertReversedLabels(listOf("com", "blocked"))
        val matcher = CompiledMatcher(
            exactAllow = emptySet(),
            exactDeny = emptySet(),
            subscribedTrie = trie,
            regexAllow = emptyList(),
            regexDeny = emptyList(),
        )
        val pauseUntil = AtomicLong(0L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val port = ServerSocket(0).use { it.localPort }
        val controller = DnsServerController(
            scope,
            matcher = matcher,
            pauseUntilSupplier = { pauseUntil.get() },
        )
        try {
            controller.start(port)
            val response = exchangeAQuery("evil.blocked.com.", port)
            assertEquals(byteArrayOf(0, 0, 0, 0).toList(), lastNBytes(response, 4).toList())
        } finally {
            controller.stop()
        }
    }

    private fun exchangeAQuery(qname: String, port: Int): ByteArray {
        val q = DnsQuestion(qname, DnsConstants.QTYPE_A, DnsConstants.QCLASS_IN)
        val query = buildQueryPacket(0x4242, q)
        DatagramSocket().use { socket ->
            socket.soTimeout = 5_000
            socket.send(DatagramPacket(query, query.size, InetAddress.getByName("127.0.0.1"), port))
            val buf = ByteArray(2048)
            val pkt = DatagramPacket(buf, buf.size)
            socket.receive(pkt)
            return buf.copyOf(pkt.length)
        }
    }

    private fun buildQueryPacket(id: Int, question: DnsQuestion): ByteArray {
        val buf = ByteBuffer.allocate(512).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(id.toShort())
        buf.putShort(0x0100) // RD=1
        buf.putShort(1)
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        buf.put(DnsCodec.encodeName(question.qname))
        buf.putShort(question.qtype.toShort())
        buf.putShort(question.qclass.toShort())
        return buf.array().copyOf(buf.position())
    }

    private fun lastNBytes(buf: ByteArray, n: Int): ByteArray =
        buf.copyOfRange(buf.size - n, buf.size)
}
