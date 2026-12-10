package com.example.airpg

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class GameApi {
    private val http = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    private fun buildPost(s: Settings, path: String, body: String) = Request.Builder()
        .url(s.proxyUrl.trimEnd('/') + path)
        .header("X-App-Token", s.appToken)
        .post(body.toRequestBody(jsonType))
        .build()

    private suspend fun postJson(s: Settings, path: String, body: String): String = withContext(Dispatchers.IO) {
        http.newCall(buildPost(s, path, body)).execute().use { r ->
            val text = r.body?.string().orEmpty()
            check(r.isSuccessful) { "Server error ${r.code}: ${text.take(160)}" }
            text
        }
    }

    suspend fun nextTurn(s: Settings, messages: List<Msg>): Turn =
        AppJson.decodeFromString<Turn>(postJson(s, "/turn", AppJson.encodeToString(mapOf("messages" to messages))))

    /**
     * Streaming version of nextTurn. Reads the proxy's server-sent events, calls onText with the full reply
     * text so far after each chunk, and returns the parsed Turn once the stream ends.
     */
    suspend fun streamTurn(s: Settings, messages: List<Msg>, onText: (String) -> Unit): Turn = withContext(Dispatchers.IO) {
        val body = AppJson.encodeToString(mapOf("messages" to messages))
        val acc = StringBuilder()
        http.newCall(buildPost(s, "/turn-stream", body)).execute().use { r ->
            check(r.isSuccessful) { "Server error ${r.code}: ${r.body?.string().orEmpty().take(160)}" }
            val src = r.body!!.source()
            while (true) {
                val line = src.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                val piece = runCatching {
                    AppJson.parseToJsonElement(data).jsonObject["choices"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("delta")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                }.getOrNull() ?: continue
                acc.append(piece)
                onText(acc.toString())
            }
        }
        AppJson.decodeFromString<Turn>(PartialJson.extractObject(acc.toString()))
    }

    /** Asks the model to draft a whole world from a one-line idea. Reuses the /turn endpoint (any JSON object). */
    suspend fun generateWorld(s: Settings, idea: String): WorldGen {
        val msgs = listOf(Msg("system", Prompts.worldGen(s.contentSetting)), Msg("user", idea))
        val raw = postJson(s, "/turn", AppJson.encodeToString(mapOf("messages" to msgs)))
        return try { AppJson.decodeFromString<WorldGen>(raw) }
        catch (e: Exception) { throw IllegalStateException("The AI returned an unexpected format. Try again.") }
    }

    /** Returns a URL or data: URI for the generated image, or null. */
    suspend fun sceneImage(s: Settings, prompt: String, size: String = "1536x1024"): String? = withContext(Dispatchers.IO) {
        runCatching {
            val body = AppJson.encodeToString(mapOf("prompt" to prompt, "size" to size))
            http.newCall(buildPost(s, "/image", body)).execute().use { r ->
                AppJson.parseToJsonElement(r.body?.string().orEmpty()).jsonObject["url"]?.jsonPrimitive?.contentOrNull
            }
        }.getOrNull()
    }

    suspend fun fetchBytes(ref: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            if (ref.startsWith("data:")) Base64.decode(ref.substringAfter(","), Base64.DEFAULT)
            else http.newCall(Request.Builder().url(ref).build()).execute().use { it.body?.bytes() }
        }.getOrNull()
    }
}
