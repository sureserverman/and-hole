package org.andhole.android.feature.home

import org.andhole.android.data.runtime.DnsForegroundRuntimeState

data class HomeUiState(
    val listenerState: DnsForegroundRuntimeState = DnsForegroundRuntimeState.Idle,
    val listenerPort: Int = 53_535,
    val bindAllInterfaces: Boolean = false,
    val autoStart: Boolean = false,
    val dnsServiceDetail: String = "",
    val adlistCount: Int = 0,
    val customRuleCount: Int = 0,
    val localDnsCount: Int = 0,
    val recentBlockedDomains: List<String> = emptyList(),
    val refreshing: Boolean = false,
    val pauseUntilEpochMs: Long = 0L,
)
