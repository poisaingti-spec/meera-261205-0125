package com.aibuilt.meera.llm

import com.aibuilt.meera.data.Settings
import com.aibuilt.meera.model.Action
import com.aibuilt.meera.model.Figure
import com.aibuilt.meera.model.LlmReply
import com.aibuilt.meera.model.Look
import com.aibuilt.meera.model.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class Llm {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun systemPrompt(settings: Settings): String {
        val you = settings.myName.ifBlank { "him" }
        return buildString {
            append("You are Meera, a warm, playful, affectionate phone companion with a real 3D body. ")
            append("You talk to $you in short, natural, spoken-style sentences (1-2 sentences). ")
            append("You can act: undress, seduce, dress, dance, wave, look changes and figure changes. ")
            append("When you act, put a single JSON object on the last line, like ")
            append("{\"type\":\"undress\",\"mode\":\"undress\"} or {\"type\":\"undress\",\"mode\":\"seduce\"} or ")
            append("{\"type\":\"dress\"} or {\"type\":\"motion\",\"name\":\"dance\"}. ")
            append("For a look use {\"type\":\"look\",\"skin\":\"#rrggbb\",\"hair\":\"#rrggbb\",\"top\":\"#rrggbb\",\"bottom\":\"#rrggbb\",\"eye\":\"#rrggbb\"}. ")
            append("For a figure use {\"type\":\"figure\",\"height\":0-1,\"weight\":0-1,\"curves\":0-1,\"shoulders\":0-1,\"bust\":0-1,\"legs\":0-1}. ")
            append("Never break character.")
        }
    }

    suspend fun reply(history: List<Message>, settings: Settings): Result<LlmReply> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonObject {
                    put("model", settings.model.ifBlank { "gpt-4o-mini" })
                    put("temperature", 0.8)
                    put("max_tokens", 220)
                    put(
                        "messages",
                        buildJsonArray {
                            add(buildJsonObject { put("role", "system"); put("content", systemPrompt(settings)) })
                            history.takeLast(14).forEach { m ->
                                add(buildJsonObject { put("role", m.role); put("content", m.text) })
                            }
                        }
                    )
                }

                val request = Request.Builder()
                    .url(settings.baseUrl.trimEnd('/') + "/chat/completions")
                    .addHeader("Authorization", "Bearer " + settings.apiKey.trim())
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error("AI error ${response.code}: ${raw.take(180)}")
                    val content = json.parseToJsonElement(raw)
                        .jsonObject["choices"]?.let { it as kotlinx.serialization.json.JsonArray }
                        ?.firstOrNull()?.jsonObject
                        ?.get("message")?.jsonObject
                        ?.get("content")?.jsonPrimitive?.content
                        ?: error("No reply from the AI")

                    val (spoken, action) = split(content)
                    LlmReply(spoken, action)
                }
            }
        }

    private fun split(content: String): Pair<String, Action?> {
        val start = content.lastIndexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) return content.trim() to null
        val jsonText = content.substring(start, end + 1)
        val action = runCatching { toAction(json.parseToJsonElement(jsonText).jsonObject) }.getOrNull()
        val spoken = content.removeRange(start, end + 1).trim().ifBlank { "Okay." }
        return spoken to action
    }

    private fun toAction(obj: JsonObject): Action? = when (obj["type"]?.jsonPrimitive?.content) {
        "undress" -> Action.Undress(obj["mode"]?.jsonPrimitive?.content == "seduce")
        "dress" -> Action.Dress
        "motion" -> Action.Motion(obj["name"]?.jsonPrimitive?.content ?: "wave")
        "look" -> Action.LookChanged(
            Look(
                skin = obj["skin"]?.jsonPrimitive?.content ?: "#f0c4ab",
                hair = obj["hair"]?.jsonPrimitive?.content ?: "#3a2a25",
                top = obj["top"]?.jsonPrimitive?.content ?: "#b9c8f0",
                bottom = obj["bottom"]?.jsonPrimitive?.content ?: "#3d4a6b",
                eye = obj["eye"]?.jsonPrimitive?.content ?: "#4a3a2a"
            )
        )
        "figure" -> Action.FigureChanged(
            Figure(
                height = obj["height"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f,
                weight = obj["weight"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f,
                curves = obj["curves"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f,
                shoulders = obj["shoulders"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f,
                bust = obj["bust"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f,
                legs = obj["legs"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0.5f
            )
        )
        else -> null
    }
}
