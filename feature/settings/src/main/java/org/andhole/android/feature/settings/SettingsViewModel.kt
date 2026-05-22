package org.andhole.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.andhole.android.data.prefs.AppPreferences

class SettingsViewModel(
    private val prefs: AppPreferences,
) : ViewModel() {
    val bindAllIfaces: StateFlow<Boolean> =
        prefs.dnsBindAllInterfaces.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val autoStart: StateFlow<Boolean> =
        prefs.autoStartEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val retentionDays: StateFlow<Int> =
        prefs.logRetentionDaysFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_LOG_RETENTION_DAYS,
        )
    val maxRows: StateFlow<Int> =
        prefs.logMaxRowsFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_LOG_MAX_ROWS,
        )

    val blockingMode: StateFlow<String> =
        prefs.blockingMode.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_BLOCKING_MODE,
        )

    val blockingIpv4: StateFlow<String> =
        prefs.blockingIpv4.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val blockingIpv6: StateFlow<String> =
        prefs.blockingIpv6.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val cacheMaxEntries: StateFlow<Int> =
        prefs.cacheMaxEntries.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_CACHE_MAX_ENTRIES,
        )

    val cacheTtlSeconds: StateFlow<Int> =
        prefs.cacheTtlSeconds.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_CACHE_TTL_SECONDS,
        )

    val dnssecEnabled: StateFlow<Boolean> =
        prefs.dnssecEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val privacyLevel: StateFlow<String> =
        prefs.privacyLevel.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_PRIVACY_LEVEL,
        )

    val rateLimitMax: StateFlow<Int> =
        prefs.rateLimitMax.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_RATE_LIMIT_MAX,
        )

    val rateLimitWindowSeconds: StateFlow<Int> =
        prefs.rateLimitWindowSeconds.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_RATE_LIMIT_WINDOW_SECONDS,
        )

    val appLockEnabled: StateFlow<Boolean> =
        prefs.appLockEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val themeMode: StateFlow<String> =
        prefs.themeMode.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AppPreferences.DEFAULT_THEME_MODE,
        )

    fun setBindAllInterfaces(enabled: Boolean) {
        viewModelScope.launch { prefs.setDnsBindAllInterfaces(enabled) }
    }

    fun setAutoStart(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoStartEnabled(enabled) }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch { prefs.setLogRetentionDays(days.coerceIn(0, 365)) }
    }

    fun setMaxRows(rows: Int) {
        viewModelScope.launch { prefs.setLogMaxRows(rows.coerceIn(0, 200_000)) }
    }

    fun setBlockingMode(mode: String) {
        viewModelScope.launch { prefs.setBlockingMode(mode) }
    }

    fun setBlockingIpv4(literal: String) {
        viewModelScope.launch { prefs.setBlockingIpv4(literal.trim()) }
    }

    fun setBlockingIpv6(literal: String) {
        viewModelScope.launch { prefs.setBlockingIpv6(literal.trim()) }
    }

    fun setCacheMaxEntries(entries: Int) {
        viewModelScope.launch { prefs.setCacheMaxEntries(entries) }
    }

    fun setCacheTtlSeconds(seconds: Int) {
        viewModelScope.launch { prefs.setCacheTtlSeconds(seconds) }
    }

    fun setDnssecEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setDnssecEnabled(enabled) }
    }

    fun setPrivacyLevel(level: String) {
        viewModelScope.launch { prefs.setPrivacyLevel(level) }
    }

    fun setRateLimitMax(max: Int) {
        viewModelScope.launch { prefs.setRateLimitMax(max) }
    }

    fun setRateLimitWindowSeconds(seconds: Int) {
        viewModelScope.launch { prefs.setRateLimitWindowSeconds(seconds) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setAppLockEnabled(enabled) }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }
}

class SettingsViewModelFactory(
    private val prefs: AppPreferences,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            return SettingsViewModel(prefs) as T
        }
        error("Unknown ViewModel class")
    }
}
