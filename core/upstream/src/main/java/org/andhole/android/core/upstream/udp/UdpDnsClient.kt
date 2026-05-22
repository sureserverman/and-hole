package org.andhole.android.core.upstream.udp

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

/**
 * Plain UDP DNS upstream — RFC 1035 §4.2.1. No TLS, no Tor, no DoH. Use only on a trusted
 * network; the surrounding Settings UI red-cards adding one. Sends a single datagram and reads
 * the reply; falls back to TCP is intentionally NOT implemented here (callers can chain a DoT
 * resolver after the UDP one if they need truncation handling).
 */
class UdpDnsClient(
    private val host: String,
    private val port: Int,
    private val readTimeoutMs: Int = 4_000,
) {
    /**
     * Sends [query] (wire-format DNS, no TCP length prefix) and returns the response bytes.
     * Throws on socket timeout or I/O error so the caller can fail over.
     */
    fun exchange(query: ByteArray): ByteArray {
        DatagramSocket().use { socket ->
            socket.soTimeout = readTimeoutMs
            socket.connect(InetSocketAddress(host, port))
            socket.send(DatagramPacket(query, query.size))
            val buf = ByteArray(MAX_UDP_PAYLOAD)
            val pkt = DatagramPacket(buf, buf.size)
            socket.receive(pkt)
            return buf.copyOf(pkt.length)
        }
    }

    private companion object {
        // RFC 6891 EDNS0 default buffer size; larger than RFC 1035 512 to avoid truncation on
        // common responses.
        const val MAX_UDP_PAYLOAD = 4_096
    }
}
