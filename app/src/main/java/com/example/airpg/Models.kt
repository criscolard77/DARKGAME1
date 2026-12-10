package com.example.airpg

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

val AppJson = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; encodeDefaults = true }

/** One model reply. Mirrors the JSON schema in Prompts.kt. */
@Serializable
data class Turn(
    val narration: String = "",
    val speaker: String? = null,
    val dialogue: String? = null,
    val emotion: String = "neutral",
    val choices: List<String> = emptyList(),
    @SerialName("scene_prompt") val scenePrompt: String? = null,
    @SerialName("roll_required") val rollRequired: RollReq? = null,
    @SerialName("state_changes") val stateChanges: StateChanges = StateChanges(),
    @SerialName("summary_update") val summaryUpdate: String? = null,
    /** Visual description of the speaker, sent the first time a character speaks. Used to draw their portrait. */
    @SerialName("speaker_look") val speakerLook: String? = null,
    @SerialName("speaker_name") val speakerName: String? = null
)

@Serializable data class RollReq(val skill: String = "", val dc: Int = 12, val reason: String = "")

@Serializable
data class StateChanges(
    @SerialName("hp_delta") val hpDelta: Int = 0,
    @SerialName("items_gained") val itemsGained: List<String> = emptyList(),
    @SerialName("items_lost") val itemsLost: List<String> = emptyList(),
    val flags: Map<String, JsonElement> = emptyMap(),
    val relationships: Map<String, Double> = emptyMap(),
    val xp: Int = 0,
    @SerialName("mp_delta") val mpDelta: Int = 0,
    @SerialName("gold_delta") val goldDelta: Int = 0,
    @SerialName("skills_gained") val skillsGained: List<String> = emptyList(),
    val factions: Map<String, Double> = emptyMap()
)

@Serializable
data class Player(
    val name: String = "Hero",
    val backstory: String = "",
    val hp: Int = 20,
    val maxHp: Int = 20,
    val stats: Map<String, Int> = emptyMap(),
    val inventory: List<String> = emptyList(),
    val flags: Map<String, String> = emptyMap(),
    val relationships: Map<String, Int> = emptyMap(),
    val level: Int = 1,
    val xp: Int = 0,
    val mp: Int = 10,
    val maxMp: Int = 10,
    val gold: Int = 10,
    val skills: List<String> = emptyList(),
    val factions: Map<String, Int> = emptyMap()
)

fun xpToNext(level: Int) = level * 100

@Serializable data class Msg(val role: String, val content: String)

/** kind: narration | npc | player | roll | image | system */
@Serializable
data class LogEntry(val kind: String, val text: String, val speaker: String? = null, val emotion: String = "neutral")

@Serializable
data class SaveGame(
    val id: String,
    val worldId: String,
    val player: Player,
    val summary: String = "",
    val history: List<Msg> = emptyList(),
    val log: List<LogEntry> = emptyList(),
    val lastTurn: Turn? = null,
    val turns: Int = 0,
    val updated: Long = 0L,
    /** npc id -> visual description, so a character looks the same every time. */
    val looks: Map<String, String> = emptyMap(),
    /** npc id -> display name. */
    val names: Map<String, String> = emptyMap(),
    /** "id|emotion" -> generated portrait file path. */
    val portraits: Map<String, String> = emptyMap()
)

@Serializable
data class Settings(
    val proxyUrl: String = BuildConfig.PROXY_URL,
    val appToken: String = "",
    val contentSetting: String = "Mature, dark themes are allowed. Handle violence, cruelty and moral compromise with weight.",
    val textSize: Float = 17f,
    val tts: Boolean = false,
    val typewriter: Boolean = true,
    val streaming: Boolean = true,
    val portraits: Boolean = true,
    val emotionPortraits: Boolean = false,
    val sceneArt: Boolean = true,
    val artDirection: String = DEFAULT_ART_DIRECTION
)

const val DEFAULT_ART_DIRECTION = "All characters are adults. Women are drawn glamorous and alluring in a polished anime style: " +
    "attractive faces, confident poses, stylish fitted outfits. Tasteful and non-explicit, no nudity."

enum class Screen { HOME, WORLDS, WORLD_EDIT, CREATE, GAME, STATUS, GALLERY, SETTINGS }

/** What the AI returns when asked to draft a world from a one-line idea. */
@Serializable data class GenChar(val name: String = "", val description: String = "")

@Serializable
data class WorldGen(
    val title: String = "",
    val tagline: String = "",
    val setting: String = "",
    val characters: List<GenChar> = emptyList(),
    val stats: List<String> = emptyList(),
    @SerialName("art_style") val artStyle: String = "",
    val opening: String = ""
)
