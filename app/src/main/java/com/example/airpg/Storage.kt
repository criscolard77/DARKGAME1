package com.example.airpg

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.Locale

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("airpg", Context.MODE_PRIVATE)
    fun load(): Settings = sp.getString("settings", null)
        ?.let { runCatching { AppJson.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
    fun save(s: Settings) { sp.edit().putString("settings", AppJson.encodeToString(s)).apply() }
}

class SaveStore(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "saves").apply { mkdirs() }

    fun list(): List<SaveGame> = dir.listFiles()
        ?.mapNotNull { f -> runCatching { AppJson.decodeFromString<SaveGame>(f.readText()) }.getOrNull() }
        ?.sortedByDescending { it.updated } ?: emptyList()

    fun save(g: SaveGame): SaveGame {
        val s = g.copy(updated = System.currentTimeMillis())
        File(dir, "${s.id}.json").writeText(AppJson.encodeToString(s))
        return s
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        File(ctx.filesDir, "images/$id").deleteRecursively()
        File(ctx.filesDir, "portraits/$id").deleteRecursively()
    }
}

class WorldStore(ctx: Context) {
    private val dir = File(ctx.filesDir, "worlds").apply { mkdirs() }

    fun list(): List<World> = dir.listFiles()
        ?.mapNotNull { f -> runCatching { AppJson.decodeFromString<World>(f.readText()) }.getOrNull() }
        ?.sortedBy { it.title.lowercase() } ?: emptyList()

    fun save(w: World) { File(dir, "${w.id}.json").writeText(AppJson.encodeToString(w)) }
    fun delete(id: String) { File(dir, "$id.json").delete() }
}

class Speaker(ctx: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(ctx, this)
    private var ready = false
    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) tts?.language = Locale.getDefault()
    }
    fun say(text: String) { if (ready && text.isNotBlank()) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "narration") }
    fun stop() { tts?.stop() }
    fun shutdown() { tts?.stop(); tts?.shutdown() }
}
