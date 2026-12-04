package com.example.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FavoriteVideoEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.WatchHistoryEntity
import com.example.data.repository.BiliRepository
import com.example.domain.model.AspectRatioMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: BiliRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val favorites: StateFlow<List<FavoriteVideoEntity>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.observeWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun removeFavorite(bvid: String) {
        viewModelScope.launch { repository.removeFavorite(bvid) }
    }

    fun deleteHistoryItem(bvid: String) {
        viewModelScope.launch { repository.deleteHistoryItem(bvid) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAllHistory() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun cycleThemeMode() {
        val next = when (preferences.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { preferencesRepository.setDefaultPlaybackSpeed(speed) }
    }

    fun setDefaultAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { preferencesRepository.setDefaultAspectRatio(mode) }
    }

    fun setPreferredQualityQn(qn: Int) {
        viewModelScope.launch { preferencesRepository.setPreferredQualityQn(qn) }
    }

    fun setAutoResumePlayback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoResumePlayback(enabled) }
    }

    class Factory(
        private val repository: BiliRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProfileViewModel(repository, preferencesRepository) as T
        }
    }
}
