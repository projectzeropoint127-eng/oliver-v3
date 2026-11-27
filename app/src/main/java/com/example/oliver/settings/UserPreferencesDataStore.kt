package com.example.oliver.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.oliverPrefsDataStore by preferencesDataStore(name = "oliver_local_prefs")

data class LocalUserPreferences(
    val onboardingCompleted: Boolean = false,
    val showLiveTranscription: Boolean = true,
    val darkStudioTheme: Boolean = true,
    val lastSessionId: String = "sess_studio_main"
)

class UserPreferencesDataStore(context: Context) {
    private val dataStore = context.applicationContext.oliverPrefsDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SHOW_LIVE_TRANSCRIPTION = booleanPreferencesKey("show_live_transcription")
        val DARK_STUDIO_THEME = booleanPreferencesKey("dark_studio_theme")
        val LAST_SESSION_ID = stringPreferencesKey("last_session_id")
    }

    val preferences: Flow<LocalUserPreferences> = dataStore.data.map { prefs ->
        LocalUserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            showLiveTranscription = prefs[Keys.SHOW_LIVE_TRANSCRIPTION] ?: true,
            darkStudioTheme = prefs[Keys.DARK_STUDIO_THEME] ?: true,
            lastSessionId = prefs[Keys.LAST_SESSION_ID] ?: "sess_studio_main"
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setShowLiveTranscription(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_LIVE_TRANSCRIPTION] = show }
    }

    suspend fun setDarkStudioTheme(dark: Boolean) {
        dataStore.edit { it[Keys.DARK_STUDIO_THEME] = dark }
    }

    suspend fun setLastSessionId(sessionId: String) {
        dataStore.edit { it[Keys.LAST_SESSION_ID] = sessionId }
    }
}
