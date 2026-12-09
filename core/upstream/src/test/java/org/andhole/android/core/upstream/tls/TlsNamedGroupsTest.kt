package org.andhole.android.core.upstream.tls

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import org.junit.Test

class TlsNamedGroupsTest {

    @Test
    fun preferred_listsHybridThenClassical() {
        assertThat(TlsNamedGroups.PREFERRED.toList())
            .containsExactly("X25519MLKEM768", "X25519", "P-256")
            .inOrder()
        assertThat(TlsNamedGroups.MIN_SDK).isEqualTo(37)
    }

    @Test
    fun applyPreferredNamedGroups_onApi37_setsGroups() {
        val params = SSLParameters()
        TlsNamedGroups.applyPreferredNamedGroups(params, sdkInt = 37)
        assertThat(params.namedGroups!!.toList())
            .containsExactly("X25519MLKEM768", "X25519", "P-256")
            .inOrder()
    }

    @Test
    fun applyPreferredNamedGroups_belowApi37_leavesGroupsUnset() {
        val params = SSLParameters()
        TlsNamedGroups.applyPreferredNamedGroups(params, sdkInt = 36)
        assertThat(params.namedGroups).isNull()
    }

    @Test
    fun applyPreferredNamedGroups_copiesPreferredArray() {
        val params = SSLParameters()
        TlsNamedGroups.applyPreferredNamedGroups(params, sdkInt = 37)
        params.namedGroups!![0] = "MUTATED"
        assertThat(TlsNamedGroups.PREFERRED[0]).isEqualTo("X25519MLKEM768")
    }

    @Test
    fun wrapSocketFactory_appliesNamedGroupsOnCreatedSockets() {
        TlsNamedGroups.clearWrapperCacheForTests()
        val fakeSocket = RecordingSslSocket()
        val factory = TlsNamedGroups.wrapSocketFactory(FixedSocketFactory(fakeSocket))

        val created = factory.createSocket("dns.example", 443) as RecordingSslSocket

        assertThat(created).isSameInstanceAs(fakeSocket)
        assertThat(created.sslParameters.namedGroups!!.toList())
            .containsExactly("X25519MLKEM768", "X25519", "P-256")
            .inOrder()
    }

    @Test
    fun wrapSocketFactory_reusesWrapperForSameDelegate() {
        TlsNamedGroups.clearWrapperCacheForTests()
        val delegate = FixedSocketFactory(RecordingSslSocket())
        val first = TlsNamedGroups.wrapSocketFactory(delegate)
        val second = TlsNamedGroups.wrapSocketFactory(delegate)
        assertThat(first).isSameInstanceAs(second)
    }

    @Test
    fun wrapSocketFactory_newWrapperWhenDelegateChanges() {
        TlsNamedGroups.clearWrapperCacheForTests()
        val first = TlsNamedGroups.wrapSocketFactory(FixedSocketFactory(RecordingSslSocket()))
        val second = TlsNamedGroups.wrapSocketFactory(FixedSocketFactory(RecordingSslSocket()))
        assertThat(first).isNotSameInstanceAs(second)
    }

    @Test
    fun isSupported_matchesApiGate() {
        assertThat(TlsNamedGroups.isSupported(37)).isTrue()
        assertThat(TlsNamedGroups.isSupported(36)).isFalse()
        assertThat(TlsNamedGroups.isSupported(26)).isFalse()
    }

    private class FixedSocketFactory(
        private val socket: SSLSocket,
    ) : SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = emptyArray()
        override fun getSupportedCipherSuites(): Array<String> = emptyArray()

        override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket = socket
        override fun createSocket(host: String?, port: Int): Socket = socket
        override fun createSocket(
            host: String?,
            port: Int,
            localHost: InetAddress?,
            localPort: Int,
        ): Socket = socket
        override fun createSocket(host: InetAddress?, port: Int): Socket = socket
        override fun createSocket(
            address: InetAddress?,
            port: Int,
            localAddress: InetAddress?,
            localPort: Int,
        ): Socket = socket
    }

    /**
     * Minimal SSLSocket that records [setSSLParameters] for assertions. Most abstract methods
     * throw; only the paths exercised by [NamedGroupsSslSocketFactory] are implemented.
     */
    private class RecordingSslSocket : SSLSocket() {
        private var params: SSLParameters = SSLParameters()

        override fun getSSLParameters(): SSLParameters = params

        override fun setSSLParameters(params: SSLParameters?) {
            this.params = params ?: SSLParameters()
        }

        override fun getSupportedCipherSuites(): Array<String> = emptyArray()
        override fun getEnabledCipherSuites(): Array<String> = emptyArray()
        override fun setEnabledCipherSuites(suites: Array<out String>?) = Unit
        override fun getSupportedProtocols(): Array<String> = emptyArray()
        override fun getEnabledProtocols(): Array<String> = emptyArray()
        override fun setEnabledProtocols(protocols: Array<out String>?) = Unit
        override fun getSession() = throw UnsupportedOperationException()
        override fun addHandshakeCompletedListener(listener: javax.net.ssl.HandshakeCompletedListener?) = Unit
        override fun removeHandshakeCompletedListener(listener: javax.net.ssl.HandshakeCompletedListener?) = Unit
        override fun startHandshake() = Unit
        override fun setUseClientMode(mode: Boolean) = Unit
        override fun getUseClientMode(): Boolean = true
        override fun setNeedClientAuth(need: Boolean) = Unit
        override fun getNeedClientAuth(): Boolean = false
        override fun setWantClientAuth(want: Boolean) = Unit
        override fun getWantClientAuth(): Boolean = false
        override fun setEnableSessionCreation(flag: Boolean) = Unit
        override fun getEnableSessionCreation(): Boolean = true
        override fun getInputStream() = throw IOException("unused")
        override fun getOutputStream() = throw IOException("unused")
    }
}
