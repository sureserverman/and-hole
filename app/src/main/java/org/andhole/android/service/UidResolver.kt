package org.andhole.android.service

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.system.OsConstants
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves the UID + package label of the local app that owns a loopback DNS query.
 *
 * Per Stage 7-heavy task 7.3, this is the on-device analog of Pi-hole's per-client identification.
 * Requires API 29+ (`ConnectivityManager.getConnectionOwnerUid`); below that, callers will see
 * null UIDs and the dashboard's Top Apps card will be empty. Many queries route through `netd`
 * (system UID 1000) — those are labeled `"system"` rather than as the requesting app, which is a
 * documented limitation (BL-coverage in docs/backlog.md).
 *
 * Thread-safe. The package-label cache is unbounded but tiny in practice (~tens of apps).
 */
class UidResolver(private val context: Context) {

    private val pkgCache = ConcurrentHashMap<Int, String>()

    /**
     * Returns the UID that owns the inbound UDP/TCP connection from [remote] to [local], or null
     * when the platform can't resolve it (API < 29, query not in conntrack, or transient race).
     */
    fun ownerUid(protocol: Int, local: InetSocketAddress, remote: InetSocketAddress): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        return runCatching { cm.getConnectionOwnerUid(protocol, local, remote) }
            .getOrNull()
            ?.takeIf { it >= 0 && it != INVALID_UID }
    }

    /**
     * Returns a human-readable label for [uid]: the app's package name when resolvable,
     * `"system"` for UID 1000 (Android `netd`/system_server proxying queries), or `"uid:$uid"`
     * as a last resort.
     */
    fun packageLabel(uid: Int): String {
        pkgCache[uid]?.let { return it }
        val pm = context.packageManager
        val label = when {
            uid == SYSTEM_UID -> "system"
            else -> {
                val packages = runCatching { pm.getPackagesForUid(uid) }.getOrNull()
                packages?.firstOrNull() ?: "uid:$uid"
            }
        }
        pkgCache[uid] = label
        return label
    }

    companion object {
        private const val INVALID_UID = -1
        private const val SYSTEM_UID = 1000

        /** Pass-through constants for callers that don't want to depend on android.system.OsConstants directly. */
        val IPPROTO_UDP: Int get() = OsConstants.IPPROTO_UDP
        val IPPROTO_TCP: Int get() = OsConstants.IPPROTO_TCP
    }
}
