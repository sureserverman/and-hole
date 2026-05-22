package org.andhole.android.core.dns.server

import java.net.InetSocketAddress

/**
 * Identifies the local connection that produced a DNS query so the controller can resolve the
 * owning UID via Android's `ConnectivityManager.getConnectionOwnerUid`. Origin is best-effort and
 * may be null when the platform can't supply it (e.g. test harness, server bound to 0.0.0.0).
 */
data class QueryOrigin(
    val protocol: Int,
    val local: InetSocketAddress,
    val remote: InetSocketAddress,
)
