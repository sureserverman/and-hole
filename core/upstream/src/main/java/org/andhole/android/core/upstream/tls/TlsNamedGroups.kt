package org.andhole.android.core.upstream.tls

import android.annotation.SuppressLint
import android.os.Build
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocketFactory

/**
 * Opt-in hybrid post-quantum TLS key-exchange groups for this app's own connections.
 *
 * Android platform TLS (Conscrypt) does not yet send `X25519MLKEM768` by default on every
 * device (see Google issue 543499043). API 37 added [SSLParameters.setNamedGroups]; on that
 * level and above we prefer the hybrid group, then classical X25519 and P-256.
 *
 * Below API 37 this is a no-op so behaviour matches today.
 */
object TlsNamedGroups {
    /** API level that introduced [SSLParameters.setNamedGroups] (`VERSION_CODES.CINNAMON_BUN`). */
    const val MIN_SDK = Build.VERSION_CODES.CINNAMON_BUN

    /** Preferred named groups, most preferred first. */
    val PREFERRED: Array<String> = arrayOf("X25519MLKEM768", "X25519", "P-256")

    fun isSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= MIN_SDK

    /**
     * Sets [PREFERRED] on [params] when [sdkInt] is API 37+. Otherwise leaves [params] unchanged.
     */
    @SuppressLint("NewApi") // Call is gated by [isSupported] / API 37; sdkInt is injectable for tests.
    fun applyPreferredNamedGroups(
        params: SSLParameters,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ) {
        if (!isSupported(sdkInt)) return
        // setNamedGroups is API 37+; gated above. Copy so callers cannot mutate [PREFERRED].
        params.namedGroups = PREFERRED.copyOf()
    }

    /**
     * Installs a socket-factory wrapper that applies [PREFERRED] on each new SSL socket when
     * running on API 37+. No-op on older API levels.
     */
    fun installOn(connection: HttpsURLConnection, sdkInt: Int = Build.VERSION.SDK_INT) {
        if (!isSupported(sdkInt)) return
        val current = connection.sslSocketFactory
        if (current is NamedGroupsSslSocketFactory) return
        connection.sslSocketFactory = wrapSocketFactory(current)
    }

    fun wrapSocketFactory(delegate: SSLSocketFactory): SSLSocketFactory =
        NamedGroupsSslSocketFactory(delegate)
}
