package org.andhole.android.service

import android.content.Context
import android.content.Intent
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.andhole.android.data.prefs.AppPreferences
import org.andhole.android.testutil.DnsServiceTestPrep

/**
 * TCP loopback: confirms the app's TcpDnsServer answers queries on the same port as UDP.
 * Pi-hole parity — TCP DNS is mandatory per RFC 7766 for queries with truncation or large responses.
 */
@RunWith(AndroidJUnit4::class)
class DnsTcpLoopbackInstrumentedTest {

    @Before
    fun ensureStopped() {
        DnsServiceTestPrep.stopAndSettle(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.stopService(Intent(context, DnsForegroundService::class.java))
    }

    @Test
    fun tcpDnsQuery_returnsNonEmptyResponse() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ContextCompat.startForegroundService(context, Intent(context, DnsForegroundService::class.java))

        val port = AppPreferences.DEFAULT_DNS_PORT
        val query =
            Base64.decode(
                "EjQBAAABAAAAAAAABHRlc3QHcGktaG9sZQVsb2NhbAAAAQAB",
                Base64.DEFAULT,
            )
        require(query.size == 36) { "embedded query must be 36 bytes" }

        val deadline = System.currentTimeMillis() + 30_000L
        var lastError: Throwable? = null
        var responseLen = 0
        while (System.currentTimeMillis() < deadline) {
            try {
                responseLen = tcpDnsExchange(query, port).size
                if (responseLen > 0) break
            } catch (e: Throwable) {
                lastError = e
            }
            Thread.sleep(100)
        }

        assertTrue(
            "Expected TCP DNS response after service start (lastError=$lastError)",
            responseLen > 0,
        )
    }

    private fun tcpDnsExchange(query: ByteArray, port: Int): ByteArray {
        Socket().use { socket ->
            socket.tcpNoDelay = true
            socket.soTimeout = 5_000
            socket.connect(InetSocketAddress("127.0.0.1", port), 5_000)
            val out = DataOutputStream(socket.getOutputStream())
            out.writeShort(query.size)
            out.write(query)
            out.flush()
            val input = DataInputStream(socket.getInputStream())
            val len = input.readUnsignedShort()
            require(len in 1..4096) { "TCP DNS response length out of range: $len" }
            val buf = ByteArray(len)
            input.readFully(buf)
            return buf
        }
    }
}
