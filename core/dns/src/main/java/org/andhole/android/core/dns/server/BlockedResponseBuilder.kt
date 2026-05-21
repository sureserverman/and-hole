package org.andhole.android.core.dns.server

import org.andhole.android.core.dns.codec.DnsCodec
import org.andhole.android.core.dns.codec.DnsConstants
import org.andhole.android.core.dns.codec.DnsQuestion
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Wire-format builder for blocked-query responses across the four Pi-hole-aligned
 * blocking modes ([BlockingMode]). Per-question, single-answer envelopes only —
 * mirrors what the runtime emits when [CompiledMatcher] says block.
 *
 * Returns `null` when a mode cannot answer this qtype (e.g. IP mode with AAAA
 * but the user only configured an A literal). Callers should fall through to
 * NODATA in that case; the controller passes the policy down explicitly.
 */
object BlockedResponseBuilder {
    private const val BLOCKED_TTL_SECONDS = 60

    fun build(
        queryId: Int,
        question: DnsQuestion,
        mode: BlockingMode,
        configuredIpv4: ByteArray? = null,
        configuredIpv6: ByteArray? = null,
    ): ByteArray? {
        return when (mode) {
            BlockingMode.NULL -> buildNullAnswer(queryId, question)
            BlockingMode.NXDOMAIN -> buildNxdomain(queryId, question)
            BlockingMode.NODATA -> buildNodata(queryId, question)
            BlockingMode.IP -> buildIpAnswer(queryId, question, configuredIpv4, configuredIpv6)
        }
    }

    private fun buildNullAnswer(queryId: Int, question: DnsQuestion): ByteArray? {
        val answer = when (question.qtype) {
            DnsConstants.QTYPE_A ->
                DnsCodec.buildARecordAnswer(question.qname, BLOCKED_TTL_SECONDS, DnsCodec.nullIpv4())
            DnsConstants.QTYPE_AAAA ->
                DnsCodec.buildAaaaRecordAnswer(question.qname, BLOCKED_TTL_SECONDS, DnsCodec.nullIpv6())
            else -> return buildNodata(queryId, question)
        }
        return DnsCodec.buildResponseQuery(queryId, question, answer)
    }

    private fun buildIpAnswer(
        queryId: Int,
        question: DnsQuestion,
        configuredIpv4: ByteArray?,
        configuredIpv6: ByteArray?,
    ): ByteArray? {
        return when (question.qtype) {
            DnsConstants.QTYPE_A -> {
                val rdata = configuredIpv4?.takeIf { it.size == 4 }
                    ?: return buildNodata(queryId, question)
                val answer = DnsCodec.buildARecordAnswer(question.qname, BLOCKED_TTL_SECONDS, rdata)
                DnsCodec.buildResponseQuery(queryId, question, answer)
            }
            DnsConstants.QTYPE_AAAA -> {
                val rdata = configuredIpv6?.takeIf { it.size == 16 }
                    ?: return buildNodata(queryId, question)
                val answer = DnsCodec.buildAaaaRecordAnswer(question.qname, BLOCKED_TTL_SECONDS, rdata)
                DnsCodec.buildResponseQuery(queryId, question, answer)
            }
            else -> buildNodata(queryId, question)
        }
    }

    private fun buildNodata(queryId: Int, question: DnsQuestion): ByteArray =
        buildHeaderOnlyResponse(queryId, question, DnsConstants.RCODE_NOERROR)

    private fun buildNxdomain(queryId: Int, question: DnsQuestion): ByteArray =
        buildHeaderOnlyResponse(queryId, question, DnsConstants.RCODE_NXDOMAIN)

    /**
     * Header + echoed question, ANCOUNT=NSCOUNT=ARCOUNT=0, given rcode.
     * Flags: QR=1, AA=1, RA=1, rcode.
     */
    private fun buildHeaderOnlyResponse(queryId: Int, question: DnsQuestion, rcode: Int): ByteArray {
        val qnameWire = DnsCodec.encodeName(question.qname)
        val total = 12 + qnameWire.size + 4
        val buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(queryId.toShort())
        val flags = 0x8580 or (rcode and 0xF) // QR=1, AA=1, RA=1, rcode
        buf.putShort(flags.toShort())
        buf.putShort(1) // QDCOUNT
        buf.putShort(0) // ANCOUNT
        buf.putShort(0) // NSCOUNT
        buf.putShort(0) // ARCOUNT
        buf.put(qnameWire)
        buf.putShort(question.qtype.toShort())
        buf.putShort(question.qclass.toShort())
        return buf.array()
    }

    /**
     * Parses an IPv4 dotted-quad literal to 4 bytes; returns null on invalid input.
     * Convenience for plumbing user-configured `dnsBlockingIpv4` from preferences.
     */
    fun parseIpv4(literal: String): ByteArray? {
        val trimmed = literal.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val addr = InetAddress.getByName(trimmed)
            (addr as? Inet4Address)?.address
        }.getOrNull()
    }

    /** Parses an IPv6 literal to 16 bytes; returns null on invalid input. */
    fun parseIpv6(literal: String): ByteArray? {
        val trimmed = literal.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val addr = InetAddress.getByName(trimmed)
            (addr as? Inet6Address)?.address
        }.getOrNull()
    }
}
