package com.aibuilt.meera.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val apiKey: String = "",
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "gpt-4o-mini",
    val myName: String = "",
    val wakeWord: String = "meera",
    val wakeEnabled: Boolean = false,
    val voiceEnabled: Boolean = true,
    val modelFile: String = "european",
    val light: Boolean = false,
    val heat: String = "warm"
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "meera_settings")

class SettingsStore(private val context: Context) {

    private object K {
        val apiKey = stringPreferencesKey("api_key")
        val baseUrl = stringPreferencesKey("base_url")
        val model = stringPreferencesKey("model")
        val myName = stringPreferencesKey("my_name")
        val wakeWord = stringPreferencesKey("wake_word")
        val wakeEnabled = booleanPreferencesKey("wake_enabled")
        val voiceEnabled = booleanPreferencesKey("voice_enabled")
        val modelFile = stringPreferencesKey("model_file")
        val light = booleanPreferencesKey("light")
        val heat = stringPreferencesKey("heat")
    }

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            apiKey = p[K.apiKey] ?: "",
            baseUrl = p[K.baseUrl] ?: "https://api.openai.com/v1",
            model = p[K.model] ?: "gpt-4o-mini",
            myName = p[K.myName] ?: "",
            wakeWord = p[K.wakeWord] ?: "meera",
            wakeEnabled = p[K.wakeEnabled] ?: false,
            voiceEnabled = p[K.voiceEnabled] ?: true,
            modelFile = p[K.modelFile] ?: "european",
            light = p[K.light] ?: false,
            heat = p[K.heat] ?: "warm"
        )
    }

    suspend fun setApiKey(v: String) = context.dataStore.edit { it[K.apiKey] = v.trim() }
    suspend fun setBaseUrl(v: String) = context.dataStore.edit { it[K.baseUrl] = v.trim() }
    suspend fun setModel(v: String) = context.dataStore.edit { it[K.model] = v.trim() }
    suspend fun setMyName(v: String) = context.dataStore.edit { it[K.myName] = v.trim() }
    suspend fun setWakeWord(v: String) = context.dataStore.edit { it[K.wakeWord] = v.trim().ifBlank { "meera" } }
    suspend fun setWakeEnabled(v: Boolean) = context.dataStore.edit { it[K.wakeEnabled] = v }
    suspend fun setVoiceEnabled(v: Boolean) = context.dataStore.edit { it[K.voiceEnabled] = v }
    suspend fun setModelFile(v: String) = context.dataStore.edit { it[K.modelFile] = v }
    suspend fun setLight(v: Boolean) = context.dataStore.edit { it[K.light] = v }
    suspend fun setHeat(v: String) = context.dataStore.edit { it[K.heat] = v }
}
