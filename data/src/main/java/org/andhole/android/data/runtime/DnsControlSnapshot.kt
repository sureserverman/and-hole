package org.andhole.android.data.runtime

data class DnsControlSnapshot(
    val listenerState: DnsForegroundRuntimeState,
    val listenerPort: Int,
    val bindAllInterfaces: Boolean,
    val autoStart: Boolean,
    val dnsServiceDetail: String,
    val adlistCount: Int,
    val customRuleCount: Int,
    val localDnsCount: Int,
    val recentBlockedDomains: List<String>,
    /** Epoch-ms at which blocking resumes; 0 if not paused. `Long.MAX_VALUE` = indefinite. */
    val pauseUntilEpochMs: Long = 0L,
)
