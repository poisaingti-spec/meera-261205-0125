package com.aibuilt.meera.data

import android.content.Context
import com.aibuilt.meera.model.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class ChatStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file = File(context.filesDir, "meera_chat.json")

    suspend fun load(): List<Message> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) emptyList()
            else json.decodeFromString<List<Message>>(file.readText()).takeLast(200)
        }.getOrDefault(emptyList())
    }

    suspend fun save(messages: List<Message>) = withContext(Dispatchers.IO) {
        runCatching { file.writeText(json.encodeToString(messages.takeLast(200))) }
    }

    suspend fun clear() = withContext(Dispatchers.IO) { runCatching { file.delete() } }
}
