package io.github.mrionator.trophytracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.data.settings.Settings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    val settings: StateFlow<Settings?> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setInterval(minutes: Int) = viewModelScope.launch { repo.setSyncInterval(minutes) }
    fun setNotify(enabled: Boolean) = viewModelScope.launch { repo.setNotifyUnlocks(enabled) }
    fun saveSteamKey(key: String) = viewModelScope.launch { repo.setSteamApiKey(key) }
    fun saveYouTubeKey(key: String) = viewModelScope.launch { repo.setYouTubeApiKey(key) }
    fun fullResync() = repo.syncNow(full = true)
    fun signOut() = viewModelScope.launch { repo.signOut() }
}
