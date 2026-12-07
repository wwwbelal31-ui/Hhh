package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zakiDataStore: DataStore<Preferences> by preferencesDataStore(name = "zaki_settings")

data class ZakiSettings(
    val wakeWord: String = "يا ذكي",
    val handsFreeServiceEnabled: Boolean = false,
    val autoAnnounceCaller: Boolean = true,
    val speakResponses: Boolean = true,
    val offlineOnlyMode: Boolean = false
)

class ZakiPreferencesRepository(private val context: Context) {

    private object Keys {
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val HANDS_FREE_ENABLED = booleanPreferencesKey("hands_free_enabled")
        val AUTO_ANNOUNCE_CALLER = booleanPreferencesKey("auto_announce_caller")
        val SPEAK_RESPONSES = booleanPreferencesKey("speak_responses")
        val OFFLINE_ONLY_MODE = booleanPreferencesKey("offline_only_mode")
    }

    val settingsFlow: Flow<ZakiSettings> = context.zakiDataStore.data.map { prefs ->
        ZakiSettings(
            wakeWord = prefs[Keys.WAKE_WORD]?.takeIf { it.isNotBlank() } ?: "يا ذكي",
            handsFreeServiceEnabled = prefs[Keys.HANDS_FREE_ENABLED] ?: false,
            autoAnnounceCaller = prefs[Keys.AUTO_ANNOUNCE_CALLER] ?: true,
            speakResponses = prefs[Keys.SPEAK_RESPONSES] ?: true,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY_MODE] ?: false
        )
    }

    suspend fun setWakeWord(word: String) {
        val cleaned = word.trim().ifBlank { "يا ذكي" }
        context.zakiDataStore.edit { it[Keys.WAKE_WORD] = cleaned }
    }

    suspend fun setHandsFreeServiceEnabled(enabled: Boolean) {
        context.zakiDataStore.edit { it[Keys.HANDS_FREE_ENABLED] = enabled }
    }

    suspend fun setAutoAnnounceCaller(enabled: Boolean) {
        context.zakiDataStore.edit { it[Keys.AUTO_ANNOUNCE_CALLER] = enabled }
    }

    suspend fun setSpeakResponses(enabled: Boolean) {
        context.zakiDataStore.edit { it[Keys.SPEAK_RESPONSES] = enabled }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        context.zakiDataStore.edit { it[Keys.OFFLINE_ONLY_MODE] = enabled }
    }
}
