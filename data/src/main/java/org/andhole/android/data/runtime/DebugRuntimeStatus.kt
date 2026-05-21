package org.andhole.android.data.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide snapshot of DNS foreground service state and listener restarts.
 * Updated from [org.andhole.android.service.DnsForegroundService]; reset when that service is destroyed.
 */
enum class DnsForegroundRuntimeState {
    Idle,
    Running,
}

data class DebugRuntimeSnapshot(
    val dnsForegroundServiceState: DnsForegroundRuntimeState = DnsForegroundRuntimeState.Idle,
    val dnsServiceDetail: String = "",
    val dnsListenPort: Int? = null,
    val dnsListenerCycles: Long = 0L,
    val dnsLastListenerRestartEpochMs: Long? = null,
)

object DebugRuntimeStatus {

    private val _snapshot = MutableStateFlow(DebugRuntimeSnapshot())
    val snapshot: StateFlow<DebugRuntimeSnapshot> = _snapshot.asStateFlow()

    fun reset() {
        _snapshot.value = DebugRuntimeSnapshot()
    }

    fun updateDnsForegroundServiceState(state: DnsForegroundRuntimeState) {
        _snapshot.value = _snapshot.value.copy(dnsForegroundServiceState = state)
    }

    fun setDnsServiceDetail(detail: String) {
        _snapshot.value = _snapshot.value.copy(dnsServiceDetail = detail)
    }

    fun recordDnsListenerRestart(port: Int) {
        val cur = _snapshot.value
        _snapshot.value = cur.copy(
            dnsListenPort = port,
            dnsListenerCycles = cur.dnsListenerCycles + 1,
            dnsLastListenerRestartEpochMs = System.currentTimeMillis(),
        )
    }
}
