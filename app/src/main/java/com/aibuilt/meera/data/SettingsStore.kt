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
    val provider: String = "custom",
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "gpt-4o-mini",
    val myName: String = "",
    val wakeWord: String = "meera",
    val wakeEnabled: Boolean = false,
    val voiceEnabled: Boolean = true,
    val modelFile: String = "european",
    val dark: Int = 0,
    val heat: String = "warm",
    val ttsFallback: Boolean = true
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "meera_settings")

class SettingsStore(private val context: Context) {

    private object K {
        val apiKey = stringPreferencesKey("api_key")
        val provider = stringPreferencesKey("provider")
        val baseUrl = stringPreferencesKey("base_url")
        val model = stringPreferencesKey("model")
        val myName = stringPreferencesKey("my_name")
        val wakeWord = stringPreferencesKey("wake_word")
        val wakeEnabled = booleanPreferencesKey("wake_enabled")
        val voiceEnabled = booleanPreferencesKey("voice_enabled")
        val modelFile = stringPreferencesKey("model_file")
        val dark = stringPreferencesKey("dark")
        val heat = stringPreferencesKey("heat")
        val tts = booleanPreferencesKey("tts_fallback")
    }

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            apiKey = Secure.decrypt(p[K.apiKey] ?: ""),
            provider = p[K.provider] ?: "custom",
            baseUrl = p[K.baseUrl] ?: "https://api.openai.com/v1",
            model = p[K.model] ?: "gpt-4o-mini",
            myName = p[K.myName] ?: "",
            wakeWord = p[K.wakeWord] ?: "meera",
            wakeEnabled = p[K.wakeEnabled] ?: false,
            voiceEnabled = p[K.voiceEnabled] ?: true,
            modelFile = p[K.modelFile] ?: "european",
            dark = (p[K.dark] ?: "0").toIntOrNull() ?: 0,
            heat = p[K.heat] ?: "warm",
            ttsFallback = p[K.tts] ?: true
        )
    }

    suspend fun setApiKey(v: String) = context.dataStore.edit { it[K.apiKey] = Secure.encrypt(v.trim()) }
    suspend fun setProvider(v: String) = context.dataStore.edit { it[K.provider] = v }
    suspend fun setBaseUrl(v: String) = context.dataStore.edit { it[K.baseUrl] = v.trim() }
    suspend fun setModel(v: String) = context.dataStore.edit { it[K.model] = v.trim() }
    suspend fun setMyName(v: String) = context.dataStore.edit { it[K.myName] = v.trim() }
    suspend fun setWakeWord(v: String) = context.dataStore.edit { it[K.wakeWord] = v.trim().ifBlank { "meera" } }
    suspend fun setWakeEnabled(v: Boolean) = context.dataStore.edit { it[K.wakeEnabled] = v }
    suspend fun setVoiceEnabled(v: Boolean) = context.dataStore.edit { it[K.voiceEnabled] = v }
    suspend fun setModelFile(v: String) = context.dataStore.edit { it[K.modelFile] = v }
    suspend fun setDark(v: Int) = context.dataStore.edit { it[K.dark] = v.toString() }
    suspend fun setHeat(v: String) = context.dataStore.edit { it[K.heat] = v }
    suspend fun setTtsFallback(v: Boolean) = context.dataStore.edit { it[K.tts] = v }
}
