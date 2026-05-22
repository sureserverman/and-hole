package org.andhole.android.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

class AppPreferences(private val context: Context) {

    private val dnsPort = intPreferencesKey("dns_listen_port")
    private val logRetentionDays = intPreferencesKey("log_retention_days")
    private val logMaxRows = intPreferencesKey("log_max_rows")
    private val autoStart = booleanPreferencesKey("auto_start_service")
    /** When true, DNS binds 0.0.0.0 (all interfaces) so VPN/tun clients can reach the port; default loopback-only. */
    private val dnsBindAllInterfacesKey = booleanPreferencesKey("dns_bind_all_interfaces")
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed")
    private val setupClientModeKey = stringPreferencesKey("setup_client_mode")
    private val setupBindAllInterfacesDismissedKey = booleanPreferencesKey("setup_bind_all_interfaces_dismissed")
    private val blockingModeKey = stringPreferencesKey("dns_blocking_mode")
    private val blockingIpv4Key = stringPreferencesKey("dns_blocking_ipv4")
    private val blockingIpv6Key = stringPreferencesKey("dns_blocking_ipv6")
    private val cacheMaxEntriesKey = intPreferencesKey("dns_cache_max_entries")
    private val cacheTtlSecondsKey = intPreferencesKey("dns_cache_ttl_seconds")
    private val dnssecEnabledKey = booleanPreferencesKey("dns_dnssec_enabled")
    private val pauseUntilEpochMsKey = longPreferencesKey("dns_pause_until_epoch_ms")
    private val privacyLevelKey = stringPreferencesKey("privacy_level")
    private val rateLimitMaxKey = intPreferencesKey("rate_limit_max")
    private val rateLimitWindowSecondsKey = intPreferencesKey("rate_limit_window_seconds")
    private val appLockEnabledKey = booleanPreferencesKey("app_lock_enabled")
    private val activeProfileIdKey = longPreferencesKey("active_profile_id")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val dnsListenPort: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[dnsPort] ?: DEFAULT_DNS_PORT
    }

    val logRetentionDaysFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[logRetentionDays] ?: DEFAULT_LOG_RETENTION_DAYS
    }

    val logMaxRowsFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[logMaxRows] ?: DEFAULT_LOG_MAX_ROWS
    }

    val autoStartEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[autoStart] ?: false
    }

    val dnsBindAllInterfaces: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[dnsBindAllInterfacesKey] ?: false
    }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[onboardingCompletedKey] ?: false
    }

    val setupClientMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[setupClientModeKey] ?: ""
    }

    val setupBindAllInterfacesDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[setupBindAllInterfacesDismissedKey] ?: false
    }

    /** Pi-hole-aligned blocking mode: NULL (default) / NXDOMAIN / NODATA / IP. */
    val blockingMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[blockingModeKey] ?: DEFAULT_BLOCKING_MODE
    }

    /** Optional A literal used when [blockingMode] is `IP`; blank disables IPv4 IP-mode. */
    val blockingIpv4: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[blockingIpv4Key] ?: ""
    }

    /** Optional AAAA literal used when [blockingMode] is `IP`; blank disables IPv6 IP-mode. */
    val blockingIpv6: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[blockingIpv6Key] ?: ""
    }

    val cacheMaxEntries: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[cacheMaxEntriesKey] ?: DEFAULT_CACHE_MAX_ENTRIES
    }

    val cacheTtlSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[cacheTtlSecondsKey] ?: DEFAULT_CACHE_TTL_SECONDS
    }

    /** Opt-in DNSSEC flag; surfaced for parity with Pi-hole. Validation is best-effort. */
    val dnssecEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[dnssecEnabledKey] ?: false
    }

    /**
     * Epoch-ms at which blocking resumes. `0` (default) = not paused. `Long.MAX_VALUE` = paused
     * indefinitely. Any positive value in the future = paused with countdown. Persists across
     * restarts so a 30-min pause survives an OOM kill or reboot.
     */
    val pauseUntilEpochMs: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[pauseUntilEpochMsKey] ?: 0L
    }

    /**
     * Privacy level applied to the query log. One of `OFF` (default — record everything),
     * `HIDE_DOMAINS` (record qname masked as `***`), or `ANONYMOUS` (do not record at all).
     * Mirrors Pi-hole privacy levels 0 / 1 / 3 (level 2 hides clients — single-device app, moot).
     */
    val privacyLevel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[privacyLevelKey] ?: DEFAULT_PRIVACY_LEVEL
    }

    /** Pi-hole-style global query cap; 0 disables. */
    val rateLimitMax: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[rateLimitMaxKey] ?: DEFAULT_RATE_LIMIT_MAX
    }

    val rateLimitWindowSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[rateLimitWindowSecondsKey] ?: DEFAULT_RATE_LIMIT_WINDOW_SECONDS
    }

    /** Require biometric / device-credential auth before showing the app UI. Off by default. */
    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[appLockEnabledKey] ?: false
    }

    /** Currently active profile id; default 1 (the "Default" profile created by MIGRATION_6_7). */
    val activeProfileId: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[activeProfileIdKey] ?: DEFAULT_PROFILE_ID
    }

    /** Pi-hole-aligned theme picker. One of LIGHT / DARK / AUTO / HIGH_CONTRAST. */
    val themeMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[themeModeKey] ?: DEFAULT_THEME_MODE
    }

    suspend fun setDnsListenPort(port: Int) {
        context.dataStore.edit { it[dnsPort] = port }
    }

    suspend fun setLogRetentionDays(days: Int) {
        context.dataStore.edit { it[logRetentionDays] = days }
    }

    suspend fun setLogMaxRows(rows: Int) {
        context.dataStore.edit { it[logMaxRows] = rows }
    }

    suspend fun setAutoStartEnabled(enabled: Boolean) {
        context.dataStore.edit { it[autoStart] = enabled }
    }

    suspend fun setDnsBindAllInterfaces(enabled: Boolean) {
        context.dataStore.edit { it[dnsBindAllInterfacesKey] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[onboardingCompletedKey] = completed }
    }

    suspend fun setSetupClientMode(mode: String) {
        context.dataStore.edit { it[setupClientModeKey] = mode }
    }

    suspend fun setSetupBindAllInterfacesDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[setupBindAllInterfacesDismissedKey] = dismissed }
    }

    suspend fun setBlockingMode(mode: String) {
        context.dataStore.edit { it[blockingModeKey] = mode }
    }

    suspend fun setBlockingIpv4(literal: String) {
        context.dataStore.edit { it[blockingIpv4Key] = literal }
    }

    suspend fun setBlockingIpv6(literal: String) {
        context.dataStore.edit { it[blockingIpv6Key] = literal }
    }

    suspend fun setCacheMaxEntries(entries: Int) {
        context.dataStore.edit { it[cacheMaxEntriesKey] = entries.coerceIn(0, 100_000) }
    }

    suspend fun setCacheTtlSeconds(seconds: Int) {
        context.dataStore.edit { it[cacheTtlSecondsKey] = seconds.coerceIn(0, 86_400) }
    }

    suspend fun setDnssecEnabled(enabled: Boolean) {
        context.dataStore.edit { it[dnssecEnabledKey] = enabled }
    }

    suspend fun setPauseUntilEpochMs(epochMs: Long) {
        context.dataStore.edit { it[pauseUntilEpochMsKey] = epochMs.coerceAtLeast(0L) }
    }

    suspend fun setPrivacyLevel(level: String) {
        context.dataStore.edit { it[privacyLevelKey] = level }
    }

    suspend fun setRateLimitMax(max: Int) {
        context.dataStore.edit { it[rateLimitMaxKey] = max.coerceIn(0, 1_000_000) }
    }

    suspend fun setRateLimitWindowSeconds(seconds: Int) {
        context.dataStore.edit { it[rateLimitWindowSecondsKey] = seconds.coerceIn(0, 3_600) }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[appLockEnabledKey] = enabled }
    }

    suspend fun setActiveProfileId(id: Long) {
        context.dataStore.edit { it[activeProfileIdKey] = id.coerceAtLeast(1L) }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[themeModeKey] = mode }
    }

    companion object {
        const val DEFAULT_DNS_PORT: Int = 53_535
        const val DEFAULT_LOG_RETENTION_DAYS: Int = 7
        const val DEFAULT_LOG_MAX_ROWS: Int = 10_000
        const val DEFAULT_BLOCKING_MODE: String = "NULL"
        const val DEFAULT_CACHE_MAX_ENTRIES: Int = 256
        const val DEFAULT_CACHE_TTL_SECONDS: Int = 120
        const val DEFAULT_PRIVACY_LEVEL: String = "OFF"
        const val PRIVACY_OFF: String = "OFF"
        const val PRIVACY_HIDE_DOMAINS: String = "HIDE_DOMAINS"
        const val PRIVACY_ANONYMOUS: String = "ANONYMOUS"
        /** Off by default — single-device app rarely needs this; Pi-hole default 1000. */
        const val DEFAULT_RATE_LIMIT_MAX: Int = 0
        const val DEFAULT_RATE_LIMIT_WINDOW_SECONDS: Int = 60
        /** Matches the id inserted by MIGRATION_6_7. */
        const val DEFAULT_PROFILE_ID: Long = 1L
        const val DEFAULT_THEME_MODE: String = "AUTO"
    }
}
