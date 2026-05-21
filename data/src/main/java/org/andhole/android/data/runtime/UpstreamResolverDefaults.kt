package org.andhole.android.data.runtime

import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.entity.UpstreamResolverEntity

object UpstreamResolverDefaults {
    private val defaults: List<UpstreamResolverEntity> =
        listOf(
            UpstreamResolverEntity(
                label = "Cloudflare DoT",
                host = "1.1.1.1",
                port = 853,
                tlsServerName = "cloudflare-dns.com",
                enabled = true,
                sortOrder = 0,
            ),
            UpstreamResolverEntity(
                label = "Quad9 DoT",
                host = "9.9.9.9",
                port = 853,
                tlsServerName = "dns.quad9.net",
                enabled = true,
                sortOrder = 1,
            ),
        )

    suspend fun seedIfEmpty(db: AppDatabase) {
        if (db.upstreamResolverDao().getAllOrdered().isNotEmpty()) return
        defaults.forEach { db.upstreamResolverDao().insert(it) }
    }
}
