package org.andhole.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.entity.ProfileEntity
import org.andhole.android.data.prefs.AppPreferences

data class ProfilesUiState(
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfileId: Long = AppPreferences.DEFAULT_PROFILE_ID,
)

class ProfilesViewModel(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
) : ViewModel() {

    val uiState: StateFlow<ProfilesUiState> =
        combine(db.profileDao().observeAll(), prefs.activeProfileId) { profiles, activeId ->
            ProfilesUiState(profiles = profiles, activeProfileId = activeId)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ProfilesUiState(),
        )

    fun selectProfile(id: Long) {
        viewModelScope.launch { prefs.setActiveProfileId(id) }
    }

    fun createProfile(name: String) {
        viewModelScope.launch {
            db.profileDao().insert(
                ProfileEntity(name = name, createdAt = System.currentTimeMillis()),
            )
        }
    }
}

class ProfilesViewModelFactory(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfilesViewModel::class.java)) {
            return ProfilesViewModel(db, prefs) as T
        }
        error("Unknown ViewModel class")
    }
}
