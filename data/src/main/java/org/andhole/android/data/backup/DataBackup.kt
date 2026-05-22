package org.andhole.android.data.backup

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.entity.AdlistSourceEntity
import org.andhole.android.data.db.entity.CustomRuleEntity
import org.andhole.android.data.db.entity.LocalDnsRecordEntity
import org.andhole.android.data.db.entity.ProfileEntity
import org.andhole.android.data.db.entity.UpstreamResolverEntity
import org.andhole.android.data.prefs.AppPreferences

/**
 * Explicit user-managed JSON backup of ad list sources, custom rules, local DNS records, upstream
 * resolvers, and AppPreferences. Runtime/volatile data (query logs, compiled snapshots, caches)
 * is intentionally excluded. Format version bumped to 2 when AppPreferences were added; v1
 * imports still work (preferences default to current values).
 */
object DataBackup {

    const val FORMAT_VERSION: Int = 3

    suspend fun exportJson(db: AppDatabase): String =
        exportJson(db, prefs = null)

    suspend fun exportJson(db: AppDatabase, prefs: AppPreferences?): String {
        val profiles = db.profileDao().listAll()
        val adlists = db.adlistSourceDao().getAll()
        val rules = db.customRuleDao().getAll()
        val locals = db.localDnsRecordDao().getAll()
        val upstreamResolvers = db.upstreamResolverDao().getAllOrdered()
        val root = JSONObject()
        root.put("formatVersion", FORMAT_VERSION)
        root.put(
            "adlist_sources",
            JSONArray().apply {
                for (a in adlists) {
                    put(
                        JSONObject().apply {
                            put("url", a.url)
                            put("enabled", a.enabled)
                            put("etag", a.etag ?: JSONObject.NULL)
                            put("lastModified", a.lastModified ?: JSONObject.NULL)
                            put("lastRefreshStartedAt", a.lastRefreshStartedAt ?: JSONObject.NULL)
                            put("lastSuccessAt", a.lastSuccessAt ?: JSONObject.NULL)
                            put("lastResult", a.lastResult ?: JSONObject.NULL)
                            put("lastError", a.lastError ?: JSONObject.NULL)
                            put("profileId", a.profileId ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
        root.put(
            "profiles",
            JSONArray().apply {
                for (p in profiles) {
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("createdAt", p.createdAt)
                        },
                    )
                }
            },
        )
        root.put(
            "custom_rules",
            JSONArray().apply {
                for (r in rules) {
                    put(
                        JSONObject().apply {
                            put("kind", r.kind)
                            put("value", r.value)
                            put("enabled", r.enabled)
                            put("comment", r.comment ?: JSONObject.NULL)
                            put("profileId", r.profileId ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
        root.put(
            "local_dns_records",
            JSONArray().apply {
                for (l in locals) {
                    put(
                        JSONObject().apply {
                            put("name", l.name)
                            put("type", l.type)
                            put("value", l.value)
                            put("ttl", l.ttl)
                            put("enabled", l.enabled)
                            put("profileId", l.profileId ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
        root.put(
            "upstream_resolvers",
            JSONArray().apply {
                for (u in upstreamResolvers) {
                    put(
                        JSONObject().apply {
                            put("label", u.label)
                            put("host", u.host)
                            put("port", u.port)
                            put("tlsServerName", u.tlsServerName ?: JSONObject.NULL)
                            put("enabled", u.enabled)
                            put("sortOrder", u.sortOrder)
                            put("kind", u.kind)
                            put("dohPath", u.dohPath)
                            put("profileId", u.profileId ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
        if (prefs != null) {
            root.put("preferences", buildPreferencesJson(prefs))
        }
        return root.toString(2)
    }

    private suspend fun buildPreferencesJson(prefs: AppPreferences): JSONObject = JSONObject().apply {
        put("dnsListenPort", prefs.dnsListenPort.first())
        put("logRetentionDays", prefs.logRetentionDaysFlow.first())
        put("logMaxRows", prefs.logMaxRowsFlow.first())
        put("autoStartEnabled", prefs.autoStartEnabled.first())
        put("dnsBindAllInterfaces", prefs.dnsBindAllInterfaces.first())
        put("blockingMode", prefs.blockingMode.first())
        put("blockingIpv4", prefs.blockingIpv4.first())
        put("blockingIpv6", prefs.blockingIpv6.first())
        put("cacheMaxEntries", prefs.cacheMaxEntries.first())
        put("cacheTtlSeconds", prefs.cacheTtlSeconds.first())
        put("dnssecEnabled", prefs.dnssecEnabled.first())
        put("privacyLevel", prefs.privacyLevel.first())
        put("rateLimitMax", prefs.rateLimitMax.first())
        put("rateLimitWindowSeconds", prefs.rateLimitWindowSeconds.first())
        put("themeMode", prefs.themeMode.first())
    }

    suspend fun importJson(db: AppDatabase, json: String): Result<Unit> =
        importJson(db, prefs = null, json = json)

    suspend fun importJson(db: AppDatabase, prefs: AppPreferences?, json: String): Result<Unit> =
        runCatching {
            val root = JSONObject(json)
            val version = root.optInt("formatVersion", 0)
            require(version in 1..3) { "Unsupported backup formatVersion: $version" }
            db.withTransaction {
                db.clearAllTables()
                // Restore profiles first so referential intent is clear; for v1/v2 inputs we
                // recreate the default profile so post-import behavior matches a fresh install.
                val profileArr = root.optJSONArray("profiles")
                if (profileArr != null && profileArr.length() > 0) {
                    for (i in 0 until profileArr.length()) {
                        val o = profileArr.getJSONObject(i)
                        db.profileDao().insert(
                            ProfileEntity(
                                id = o.optLong("id", 0L),
                                name = o.getString("name"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            ),
                        )
                    }
                } else {
                    db.profileDao().insert(
                        ProfileEntity(
                            id = AppPreferences.DEFAULT_PROFILE_ID,
                            name = "Default",
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
                val adArr = root.getJSONArray("adlist_sources")
                for (i in 0 until adArr.length()) {
                    val o = adArr.getJSONObject(i)
                    db.adlistSourceDao().insert(
                        AdlistSourceEntity(
                            id = 0,
                            url = o.getString("url"),
                            enabled = o.getBoolean("enabled"),
                            etag = if (o.isNull("etag")) null else o.getString("etag"),
                            lastModified = if (o.isNull("lastModified")) null else o.getString("lastModified"),
                            lastRefreshStartedAt = o.optLongOrNull("lastRefreshStartedAt"),
                            lastSuccessAt = o.optLongOrNull("lastSuccessAt"),
                            lastResult = if (o.isNull("lastResult")) null else o.getString("lastResult"),
                            lastError = if (o.isNull("lastError")) null else o.getString("lastError"),
                            profileId = o.optLongOrNull("profileId"),
                        ),
                    )
                }
                val ruleArr = root.getJSONArray("custom_rules")
                for (i in 0 until ruleArr.length()) {
                    val o = ruleArr.getJSONObject(i)
                    val now = System.currentTimeMillis()
                    db.customRuleDao().insert(
                        CustomRuleEntity(
                            id = 0,
                            kind = o.getString("kind"),
                            value = o.getString("value"),
                            enabled = o.getBoolean("enabled"),
                            comment = if (o.isNull("comment")) null else o.getString("comment"),
                            createdAt = now,
                            updatedAt = now,
                            profileId = o.optLongOrNull("profileId"),
                        ),
                    )
                }
                val locArr = root.getJSONArray("local_dns_records")
                for (i in 0 until locArr.length()) {
                    val o = locArr.getJSONObject(i)
                    db.localDnsRecordDao().insert(
                        LocalDnsRecordEntity(
                            id = 0,
                            name = o.getString("name"),
                            type = o.getInt("type"),
                            value = o.getString("value"),
                            ttl = o.getInt("ttl"),
                            enabled = o.getBoolean("enabled"),
                            profileId = o.optLongOrNull("profileId"),
                        ),
                    )
                }
                val upstreamArr = root.optJSONArray("upstream_resolvers") ?: JSONArray()
                for (i in 0 until upstreamArr.length()) {
                    val o = upstreamArr.getJSONObject(i)
                    db.upstreamResolverDao().insert(
                        UpstreamResolverEntity(
                            id = 0,
                            label = o.getString("label"),
                            host = o.getString("host"),
                            port = o.getInt("port"),
                            tlsServerName = if (o.isNull("tlsServerName")) null else o.getString("tlsServerName"),
                            enabled = o.optBoolean("enabled", true),
                            sortOrder = o.optInt("sortOrder", i),
                            kind = o.optString("kind", "DOT").ifBlank { "DOT" },
                            dohPath = o.optString("dohPath", "/dns-query").ifBlank { "/dns-query" },
                            profileId = o.optLongOrNull("profileId"),
                        ),
                    )
                }
            }
            if (prefs != null) {
                root.optJSONObject("preferences")?.let { applyPreferences(prefs, it) }
            }
        }

    private suspend fun applyPreferences(prefs: AppPreferences, o: JSONObject) {
        if (o.has("dnsListenPort")) prefs.setDnsListenPort(o.getInt("dnsListenPort"))
        if (o.has("logRetentionDays")) prefs.setLogRetentionDays(o.getInt("logRetentionDays"))
        if (o.has("logMaxRows")) prefs.setLogMaxRows(o.getInt("logMaxRows"))
        if (o.has("autoStartEnabled")) prefs.setAutoStartEnabled(o.getBoolean("autoStartEnabled"))
        if (o.has("dnsBindAllInterfaces")) prefs.setDnsBindAllInterfaces(o.getBoolean("dnsBindAllInterfaces"))
        if (o.has("blockingMode")) prefs.setBlockingMode(o.getString("blockingMode"))
        if (o.has("blockingIpv4")) prefs.setBlockingIpv4(o.getString("blockingIpv4"))
        if (o.has("blockingIpv6")) prefs.setBlockingIpv6(o.getString("blockingIpv6"))
        if (o.has("cacheMaxEntries")) prefs.setCacheMaxEntries(o.getInt("cacheMaxEntries"))
        if (o.has("cacheTtlSeconds")) prefs.setCacheTtlSeconds(o.getInt("cacheTtlSeconds"))
        if (o.has("dnssecEnabled")) prefs.setDnssecEnabled(o.getBoolean("dnssecEnabled"))
        if (o.has("privacyLevel")) prefs.setPrivacyLevel(o.getString("privacyLevel"))
        if (o.has("rateLimitMax")) prefs.setRateLimitMax(o.getInt("rateLimitMax"))
        if (o.has("rateLimitWindowSeconds")) prefs.setRateLimitWindowSeconds(o.getInt("rateLimitWindowSeconds"))
        if (o.has("themeMode")) prefs.setThemeMode(o.getString("themeMode"))
    }
}

private fun JSONObject.optLongOrNull(key: String): Long? =
    when {
        !has(key) || isNull(key) -> null
        else -> getLong(key)
    }
