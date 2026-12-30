package org.andhole.android.core.upstream.doh

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * RFC 8484 DNS-over-HTTPS client. POSTs the raw wire-format DNS query as the body with
 * `Content-Type: application/dns-message`; response body is the raw wire-format reply. Uses
 * `HttpsURLConnection` for connection reuse, TLS, and HTTP/1.1 — no third-party HTTP library.
 *
 * Stateless: one connection per query. Connection pooling is handled by the JDK via the global
 * `sun.net.www.protocol.http.KeepAliveCache`. For high-RPS use we'd swap to OkHttp; today the
 * single-device app is well under that bar.
 *
 * TLS uses the platform default [HttpsURLConnection] setup (named groups, trust store, and
 * hostname verification).
 */
class DohClient(
    private val host: String,
    private val port: Int,
    private val path: String = "/dns-query",
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 5_000,
) {
    val endpoint: String = "https://$host${if (port == 443) "" else ":$port"}$path"

    /**
     * Sends [query] (raw wire-format DNS, no TCP length prefix), returns the raw response bytes.
     * Throws [IOException] on transport failure or non-200 HTTP status.
     */
    fun exchange(query: ByteArray): ByteArray {
        val url = URL(endpoint)
        val conn = (url.openConnection() as HttpsURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/dns-message")
            setRequestProperty("Accept", "application/dns-message")
            setFixedLengthStreamingMode(query.size)
        }
        try {
            conn.outputStream.use { it.write(query) }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("DoH HTTP $code from $endpoint")
            }
            return conn.inputStream.use { it.readAllBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
