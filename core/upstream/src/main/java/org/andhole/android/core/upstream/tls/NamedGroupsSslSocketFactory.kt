package org.andhole.android.core.upstream.tls

import android.annotation.SuppressLint
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Delegates to [delegate] and, on every created [SSLSocket], applies
 * [TlsNamedGroups.PREFERRED] via [SSLParameters.setNamedGroups].
 *
 * Used for [javax.net.ssl.HttpsURLConnection] (DoH), which has no direct SSLParameters API.
 */
internal class NamedGroupsSslSocketFactory(
    private val delegate: SSLSocketFactory,
) : SSLSocketFactory() {
    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket =
        configure(delegate.createSocket(s, host, port, autoClose))

    override fun createSocket(host: String?, port: Int): Socket =
        configure(delegate.createSocket(host, port))

    override fun createSocket(
        host: String?,
        port: Int,
        localHost: InetAddress?,
        localPort: Int,
    ): Socket = configure(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(host: InetAddress?, port: Int): Socket =
        configure(delegate.createSocket(host, port))

    override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int,
    ): Socket = configure(delegate.createSocket(address, port, localAddress, localPort))

    @SuppressLint("NewApi") // Factory is only installed on API 37+ (see TlsNamedGroups.installOn).
    private fun configure(socket: Socket): Socket {
        if (socket is SSLSocket) {
            // Unconditional: this factory is only installed on API 37+ (see TlsNamedGroups.installOn).
            val params = socket.sslParameters
            params.namedGroups = TlsNamedGroups.PREFERRED.copyOf()
            socket.sslParameters = params
        }
        return socket
    }
}
