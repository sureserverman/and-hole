package org.andhole.android.core.dns.server

import org.andhole.android.core.dns.codec.DnsCodec
import org.andhole.android.core.dns.codec.DnsConstants
import org.andhole.android.core.dns.codec.DnsQuestion
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Per the plan, Task 1.2: assert each of [BlockingMode] produces a response with
 * RFC-correct header flags and section counts. Shapes are checked against the
 * wire format; no Pi-hole instance required.
 */
class BlockedResponseBuilderTest {

    private val queryId = 0xABCD
    private val aQuestion =
        DnsQuestion("blocked.example.", DnsConstants.QTYPE_A, DnsConstants.QCLASS_IN)
    private val aaaaQuestion =
        DnsQuestion("blocked.example.", DnsConstants.QTYPE_AAAA, DnsConstants.QCLASS_IN)
    private val txtQuestion =
        DnsQuestion("blocked.example.", 16 /* TXT */, DnsConstants.QCLASS_IN)

    @Test
    fun nullMode_aQuery_returnsNoerrorWithZeroIpv4() {
        val resp = BlockedResponseBuilder.build(queryId, aQuestion, BlockingMode.NULL)
        assertNotNull(resp)
        resp!!
        assertHeader(resp, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 1)
        val rdata = lastNBytes(resp, 4)
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), rdata)
    }

    @Test
    fun nullMode_aaaaQuery_returnsNoerrorWithZeroIpv6() {
        val resp = BlockedResponseBuilder.build(queryId, aaaaQuestion, BlockingMode.NULL)
        assertNotNull(resp)
        resp!!
        assertHeader(resp, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 1)
        val rdata = lastNBytes(resp, 16)
        assertArrayEquals(ByteArray(16), rdata)
    }

    @Test
    fun nxdomainMode_anyQuery_returnsNxdomainNoAnswer() {
        val respA = BlockedResponseBuilder.build(queryId, aQuestion, BlockingMode.NXDOMAIN)
        val respAaaa = BlockedResponseBuilder.build(queryId, aaaaQuestion, BlockingMode.NXDOMAIN)
        assertNotNull(respA)
        assertNotNull(respAaaa)
        assertHeader(respA!!, expectedRcode = DnsConstants.RCODE_NXDOMAIN, expectedAnCount = 0)
        assertHeader(respAaaa!!, expectedRcode = DnsConstants.RCODE_NXDOMAIN, expectedAnCount = 0)
    }

    @Test
    fun nodataMode_anyQuery_returnsNoerrorNoAnswer() {
        val respA = BlockedResponseBuilder.build(queryId, aQuestion, BlockingMode.NODATA)
        val respAaaa = BlockedResponseBuilder.build(queryId, aaaaQuestion, BlockingMode.NODATA)
        assertNotNull(respA)
        assertNotNull(respAaaa)
        assertHeader(respA!!, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 0)
        assertHeader(respAaaa!!, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 0)
    }

    @Test
    fun ipMode_aQuery_returnsConfiguredIpv4Literal() {
        val literal = byteArrayOf(10, 0, 0, 5)
        val resp = BlockedResponseBuilder.build(
            queryId,
            aQuestion,
            BlockingMode.IP,
            configuredIpv4 = literal,
        )
        assertNotNull(resp)
        assertHeader(resp!!, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 1)
        assertArrayEquals(literal, lastNBytes(resp, 4))
    }

    @Test
    fun ipMode_aaaaQuery_withOnlyIpv4Configured_degradesToNodata() {
        val resp = BlockedResponseBuilder.build(
            queryId,
            aaaaQuestion,
            BlockingMode.IP,
            configuredIpv4 = byteArrayOf(10, 0, 0, 5),
            configuredIpv6 = null,
        )
        assertNotNull(resp)
        assertHeader(resp!!, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 0)
    }

    @Test
    fun nullMode_otherQtype_degradesToNodata() {
        val resp = BlockedResponseBuilder.build(queryId, txtQuestion, BlockingMode.NULL)
        assertNotNull(resp)
        assertHeader(resp!!, expectedRcode = DnsConstants.RCODE_NOERROR, expectedAnCount = 0)
    }

    @Test
    fun parseIpv4_acceptsDottedQuadOnly() {
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), BlockedResponseBuilder.parseIpv4("1.2.3.4"))
        assertEquals(null, BlockedResponseBuilder.parseIpv4("::1"))
        assertEquals(null, BlockedResponseBuilder.parseIpv4("not-an-ip"))
    }

    @Test
    fun parseIpv6_acceptsIpv6Only() {
        val parsed = BlockedResponseBuilder.parseIpv6("2001:db8::1")
        assertNotNull(parsed)
        assertEquals(16, parsed!!.size)
        assertEquals(null, BlockedResponseBuilder.parseIpv6("1.2.3.4"))
        assertEquals(null, BlockedResponseBuilder.parseIpv6("garbage"))
    }

    private fun assertHeader(resp: ByteArray, expectedRcode: Int, expectedAnCount: Int) {
        assertTrue("response too short", resp.size >= 12)
        // ID
        assertEquals(queryId, DnsCodec.readUInt16(resp, 0))
        // Flags
        val flags = DnsCodec.readUInt16(resp, 2)
        assertEquals("QR must be 1", 1, (flags shr 15) and 1)
        assertEquals("RA must be 1", 1, (flags shr 7) and 1)
        assertEquals("rcode", expectedRcode, flags and 0xF)
        // Counts
        assertEquals("QDCOUNT", 1, DnsCodec.readUInt16(resp, 4))
        assertEquals("ANCOUNT", expectedAnCount, DnsCodec.readUInt16(resp, 6))
        assertEquals("NSCOUNT", 0, DnsCodec.readUInt16(resp, 8))
        assertEquals("ARCOUNT", 0, DnsCodec.readUInt16(resp, 10))
    }

    private fun lastNBytes(resp: ByteArray, n: Int): ByteArray = resp.copyOfRange(resp.size - n, resp.size)
}
