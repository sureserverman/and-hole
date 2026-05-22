package org.andhole.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.prefs.AppPreferences
import org.andhole.android.data.runtime.DefaultUpstreamPolicyRepository
import org.andhole.android.data.runtime.UpstreamPolicyRepository
import org.andhole.android.data.runtime.UpstreamResolver

data class UpstreamPolicyUiState(
    val resolvers: List<UpstreamResolver> = emptyList(),
)

class UpstreamPolicyViewModel(
    private val prefs: AppPreferences,
    private val repository: UpstreamPolicyRepository,
) : ViewModel() {
    val uiState: StateFlow<UpstreamPolicyUiState> =
        repository.resolvers.map { resolvers ->
            UpstreamPolicyUiState(resolvers = resolvers)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UpstreamPolicyUiState(),
        )

    fun setResolverEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setResolverEnabled(id, enabled) }
    }

    fun moveUp(id: Long) {
        viewModelScope.launch { repository.moveResolverUp(id) }
    }

    fun moveDown(id: Long) {
        viewModelScope.launch { repository.moveResolverDown(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteResolver(id) }
    }

    fun saveResolver(
        id: Long?,
        label: String,
        host: String,
        portText: String,
        tlsServerName: String,
        enabled: Boolean,
        kind: String = "DOT",
        dohPath: String = "/dns-query",
    ): String? {
        val normalizedLabel = label.trim()
        val normalizedHost = host.trim()
        val normalizedTls = tlsServerName.trim()
        val normalizedKind = kind.trim().uppercase().ifBlank { "DOT" }
        if (normalizedKind !in setOf("DOT", "DOH", "UDP")) return "Kind must be DOT / DOH / UDP"
        val normalizedDohPath = dohPath.trim().ifBlank { "/dns-query" }
        if (normalizedLabel.isEmpty()) return "Label is required"
        if (normalizedHost.isEmpty()) return "Host is required"
        val port = portText.toIntOrNull() ?: return "Port must be a number"
        if (port !in 1..65535) return "Port must be in range 1..65535"
        // TLS SNI only meaningful for DOT; for DOH/UDP it's ignored downstream but we keep the
        // stored value so the user doesn't lose it when toggling kinds.
        val tlsForStorage = if (normalizedKind == "DOT") {
            normalizedTls.ifBlank { normalizedHost }
        } else {
            normalizedTls.ifBlank { null }
        }
        viewModelScope.launch {
            if (id == null) {
                repository.addResolver(
                    label = normalizedLabel,
                    host = normalizedHost,
                    port = port,
                    tlsServerName = tlsForStorage,
                    enabled = enabled,
                    kind = normalizedKind,
                    dohPath = normalizedDohPath,
                )
            } else {
                repository.updateResolver(
                    id = id,
                    label = normalizedLabel,
                    host = normalizedHost,
                    port = port,
                    tlsServerName = tlsForStorage,
                    enabled = enabled,
                    kind = normalizedKind,
                    dohPath = normalizedDohPath,
                )
            }
        }
        return null
    }
}

class UpstreamPolicyViewModelFactory(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(UpstreamPolicyViewModel::class.java)) {
            return UpstreamPolicyViewModel(
                prefs = prefs,
                repository = DefaultUpstreamPolicyRepository(db),
            ) as T
        }
        error("Unknown ViewModel class")
    }
}
