package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AspectRatioMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ciliDataStore: DataStore<Preferences> by preferencesDataStore(name = "cilicili_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val DEFAULT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val PREFERRED_QN = intPreferencesKey("preferred_quality_qn")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume_playback")
    }

    val preferencesFlow: Flow<UserPreferences> = context.ciliDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            defaultAspectRatio = AspectRatioMode.fromKey(prefs[Keys.DEFAULT_RATIO]),
            preferredQualityQn = prefs[Keys.PREFERRED_QN] ?: 64,
            autoResumePlayback = prefs[Keys.AUTO_RESUME] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ciliDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.ciliDataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
    }

    suspend fun setDefaultAspectRatio(mode: AspectRatioMode) {
        context.ciliDataStore.edit { it[Keys.DEFAULT_RATIO] = mode.key }
    }

    suspend fun setPreferredQualityQn(qn: Int) {
        context.ciliDataStore.edit { it[Keys.PREFERRED_QN] = qn }
    }

    suspend fun setAutoResumePlayback(enabled: Boolean) {
        context.ciliDataStore.edit { it[Keys.AUTO_RESUME] = enabled }
    }
}
