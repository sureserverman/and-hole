package org.andhole.android.core.upstream.udp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors

class UdpDnsClientTest {

    @Test
    fun exchange_echoesRequest_andReturnsServerBytes() {
        val server = DatagramSocket(0)
        val port = server.localPort
        val executor = Executors.newSingleThreadExecutor()
        try {
            executor.submit {
                val buf = ByteArray(4096)
                val pkt = DatagramPacket(buf, buf.size)
                server.receive(pkt)
                val reply = "REPLY".toByteArray()
                server.send(DatagramPacket(reply, reply.size, pkt.socketAddress))
            }
            val client = UdpDnsClient(host = "127.0.0.1", port = port, readTimeoutMs = 2_000)
            val response = client.exchange("QUERY".toByteArray())
            assertArrayEquals("REPLY".toByteArray(), response)
        } finally {
            server.close()
            executor.shutdown()
        }
    }

    @Test(expected = SocketTimeoutException::class)
    fun exchange_timesOut_whenNoReply() {
        val server = DatagramSocket(0)
        val port = server.localPort
        try {
            val client = UdpDnsClient(host = "127.0.0.1", port = port, readTimeoutMs = 250)
            client.exchange("QUERY".toByteArray())
            assertEquals("should not reach", 1, 0)
        } finally {
            server.close()
        }
    }
}
