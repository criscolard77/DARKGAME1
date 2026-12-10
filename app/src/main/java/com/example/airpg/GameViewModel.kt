package com.example.airpg

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val prefs = Prefs(ctx)
    private val store = SaveStore(ctx)
    private val worldStore = WorldStore(ctx)
    private val api = GameApi()
    private val speaker = Speaker(ctx)
    private var pending: String? = null
    private val drawing = mutableSetOf<String>()

    var screen by mutableStateOf(Screen.HOME); private set
    var settings by mutableStateOf(prefs.load()); private set
    var saves by mutableStateOf(store.list()); private set
    var selectedWorld by mutableStateOf<World?>(null)
    var game by mutableStateOf<SaveGame?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var animateLast by mutableStateOf(false); private set
    var streamingText by mutableStateOf<String?>(null); private set
    var editingWorld by mutableStateOf<World?>(null); private set
    var generating by mutableStateOf(false); private set
    var genError by mutableStateOf<String?>(null); private set

    init { Worlds.custom = worldStore.list() }

    // ---- navigation ----
    fun go(s: Screen) { screen = s }
    fun back() {
        when (screen) {
            Screen.GAME -> toHome()
            Screen.STATUS, Screen.GALLERY -> screen = Screen.GAME
            Screen.CREATE, Screen.WORLD_EDIT -> screen = Screen.WORLDS
            else -> screen = Screen.HOME
        }
    }
    private fun toHome() { speaker.stop(); saves = store.list(); screen = Screen.HOME }

    // ---- world creator ----
    fun newWorld() { editingWorld = null; genError = null; screen = Screen.WORLD_EDIT }
    fun editWorld(w: World) { editingWorld = w; genError = null; screen = Screen.WORLD_EDIT }

    fun saveWorld(w: World) {
        val id = editingWorld?.id ?: ("custom_" + UUID.randomUUID().toString().take(8))
        worldStore.save(w.copy(id = id, custom = true))
        Worlds.custom = worldStore.list()
        screen = Screen.WORLDS
    }

    /** Returns false (and deletes nothing) if a saved game still uses this world. */
    fun deleteWorld(w: World): Boolean {
        if (saves.any { it.worldId == w.id }) return false
        worldStore.delete(w.id)
        Worlds.custom = worldStore.list()
        return true
    }

    fun generateWorld(idea: String, onDone: (WorldGen) -> Unit) {
        if (generating || idea.isBlank()) return
        generating = true; genError = null
        viewModelScope.launch {
            try { onDone(api.generateWorld(settings, idea.trim())) }
            catch (e: Exception) { genError = e.message ?: "Generation failed" }
            finally { generating = false }
        }
    }

    // ---- settings ----
    fun updateSettings(s: Settings) { settings = s; prefs.save(s) }

    // ---- saves ----
    fun openSave(s: SaveGame) { game = s; error = null; animateLast = false; screen = Screen.GAME }
    fun deleteSave(s: SaveGame) { store.delete(s.id); saves = store.list() }

    fun images(): List<File> =
        File(ctx.filesDir, "images/${game?.id}").listFiles()?.sortedByDescending { it.name } ?: emptyList()

    // ---- new game ----
    fun startNewGame(w: World, name: String, backstory: String, stats: Map<String, Int>) {
        val player = Player(name = name.trim(), backstory = backstory.trim(), stats = stats)
        game = SaveGame(id = UUID.randomUUID().toString().take(8), worldId = w.id, player = player)
        error = null; animateLast = false; screen = Screen.GAME
        send("${w.opening} Player name: ${player.name}. Backstory: ${player.backstory.ifBlank { "none given" }}.", null, "player")
    }

    // ---- gameplay ----
    fun choose(text: String) = send(text, text, "player")
    fun retry() { pending?.let { send(it, null, "player") } }

    fun rollDice() {
        val g = game ?: return
        val req = g.lastTurn?.rollRequired ?: return
        val mod = statFor(g.player, req.skill)
        val r = Dice.roll(mod, req.dc)
        val verdict = if (r.success) "SUCCESS" else "FAILURE"
        val shown = "🎲 ${req.skill.replaceFirstChar { it.uppercase() }}: d20 ${r.d20} + $mod = ${r.total} vs DC ${req.dc} - $verdict" +
            if (r.crit) (if (r.d20 == 20) " (natural 20!)" else " (natural 1!)") else ""
        send("[ROLL ${req.skill} ${r.total} vs ${req.dc}: $verdict${if (r.crit) " (natural ${r.d20})" else ""}]", shown, "roll")
    }

    private fun statFor(p: Player, skill: String): Int {
        val k = skill.lowercase()
        return p.stats.entries.firstOrNull { it.key == k }?.value
            ?: p.stats.entries.firstOrNull { k.startsWith(it.key.take(3)) || it.key.startsWith(k.take(3)) }?.value ?: 0
    }

    private fun send(userText: String, shown: String?, kind: String) {
        val base = game ?: return
        if (loading) return
        loading = true; error = null; animateLast = false; pending = userText
        var cur = base
        if (shown != null) cur = cur.copy(log = cur.log + LogEntry(kind, shown))
        cur = cur.copy(history = cur.history + Msg("user", userText))
        game = cur

        viewModelScope.launch {
            try {
                val world = Worlds.byId(cur.worldId)
                val msgs = buildList {
                    add(Msg("system", Prompts.system(world, settings.contentSetting)))
                    add(Msg("system", "STORY SO FAR: ${cur.summary.ifBlank { "(just begun)" }}\nPLAYER STATE: ${AppJson.encodeToString(cur.player)}"))
                    addAll(cur.history.takeLast(10))
                }
                var streamed = false
                val t: Turn = if (settings.streaming) {
                    try {
                        streamingText = ""
                        val result = api.streamTurn(settings, msgs) { partial ->
                            streamingText = PartialJson.field(partial, "narration")
                        }
                        streamed = true
                        result
                    } catch (e: Exception) {
                        // Proxy not updated, provider hiccup, or bad stream: fall back to a normal request.
                        streamingText = null
                        api.nextTurn(settings, msgs)
                    }
                } else api.nextTurn(settings, msgs)
                val g2 = store.save(applyTurn(game ?: cur, t))
                game = g2; streamingText = null; saves = store.list(); animateLast = !streamed; pending = null
                if (settings.tts) speaker.say(listOfNotNull(t.narration, t.dialogue).joinToString(" "))
                if (settings.sceneArt) t.scenePrompt?.takeIf { it.isNotBlank() }?.let { fetchScene(it, g2.id, world) }
                t.speaker?.takeIf { settings.portraits && !t.dialogue.isNullOrBlank() }?.let { sp ->
                    val id = sp.lowercase()
                    ensurePortrait(g2.id, world, id, "neutral")
                    if (settings.emotionPortraits && t.emotion != "neutral") ensurePortrait(g2.id, world, id, t.emotion)
                }
            } catch (e: Exception) {
                error = e.message ?: "Network error"
                game?.let { g -> game = g.copy(history = g.history.dropLast(1)) }
            } finally { loading = false; streamingText = null }
        }
    }

    private fun applyTurn(g: SaveGame, t: Turn): SaveGame {
        val c = t.stateChanges
        val rel = g.player.relationships.toMutableMap()
        c.relationships.forEach { (k, v) -> val key = k.lowercase(); rel[key] = ((rel[key] ?: 0) + v.roundToInt()).coerceIn(-5, 5) }
        val flags = g.player.flags.toMutableMap()
        c.flags.forEach { (k, v) -> flags[k] = (v as? JsonPrimitive)?.content ?: v.toString() }
        val fac = g.player.factions.toMutableMap()
        c.factions.forEach { (k, v) -> fac[k] = ((fac[k] ?: 0) + v.roundToInt().coerceIn(-2, 2)).coerceIn(-10, 10) }
        val system = mutableListOf<String>()
        val newSkills = c.skillsGained.map { it.trim() }.filter { it.isNotBlank() && it !in g.player.skills }
        newSkills.forEach { system += "New skill: $it" }
        var p = g.player.copy(
            hp = (g.player.hp + c.hpDelta).coerceIn(0, g.player.maxHp),
            mp = (g.player.mp + c.mpDelta).coerceIn(0, g.player.maxMp),
            gold = (g.player.gold + c.goldDelta).coerceAtLeast(0),
            xp = g.player.xp + c.xp.coerceIn(0, 500),
            inventory = (g.player.inventory + c.itemsGained).distinct() - c.itemsLost.toSet(),
            skills = g.player.skills + newSkills,
            flags = flags, relationships = rel, factions = fac
        )
        while (p.xp >= xpToNext(p.level)) {
            p = p.copy(xp = p.xp - xpToNext(p.level), level = p.level + 1, maxHp = p.maxHp + 5, maxMp = p.maxMp + 5)
            p = p.copy(hp = p.maxHp, mp = p.maxMp)
            system += "LEVEL UP! Level ${p.level}. HP and MP fully restored."
        }
        val add = mutableListOf<LogEntry>()
        if (t.narration.isNotBlank()) add += LogEntry("narration", t.narration)
        if (!t.dialogue.isNullOrBlank()) add += LogEntry("npc", t.dialogue, (t.speaker ?: "???").lowercase(), t.emotion)
        if (system.isNotEmpty()) add += LogEntry("system", system.joinToString("\n"))
        val sid = t.speaker?.lowercase()
        val looks = if (sid != null && !t.speakerLook.isNullOrBlank() && sid !in g.looks) g.looks + (sid to t.speakerLook.take(500)) else g.looks
        val names = if (sid != null && !t.speakerName.isNullOrBlank() && sid !in g.names) g.names + (sid to t.speakerName.take(40)) else g.names
        val summary = if (t.summaryUpdate.isNullOrBlank()) g.summary else "${g.summary} ${t.summaryUpdate}".trim().takeLast(3500)
        return g.copy(
            player = p, summary = summary, log = g.log + add, lastTurn = t, turns = g.turns + 1, looks = looks, names = names,
            history = g.history + Msg("assistant", AppJson.encodeToString(t))
        )
    }

    /** Finds how a character looks: what the AI described, else their entry in the world's setting. */
    private fun lookFor(g: SaveGame, world: World, id: String): String? {
        g.looks[id]?.let { return it }
        world.npcs.firstOrNull { it.id == id && it.desc.isNotBlank() }?.let { return "${it.name}: ${it.desc}" }
        val i = world.setting.indexOf("$id = ")
        if (i < 0) return null
        val rest = world.setting.substring(i + id.length + 3)
        val end = Regex("""\. [a-z_]+ = |\n""").find(rest)?.range?.first ?: rest.length
        return rest.substring(0, end).take(500)
    }

    /** Draws a character's portrait once (per emotion) and keeps it with the save. */
    private fun ensurePortrait(slotId: String, world: World, id: String, emotion: String, force: Boolean = false) {
        val key = "$id|$emotion"
        val g0 = game?.takeIf { it.id == slotId } ?: return
        if ((!force && key in g0.portraits) || key in drawing) return
        val look = lookFor(g0, world, id) ?: return
        drawing += key
        viewModelScope.launch {
            try {
                val prompt = "Character portrait, head and shoulders, centered, facing the viewer. $look. " +
                    "Expression: $emotion. Simple atmospheric background. ${world.imageStyle}. ${settings.artDirection}"
                val ref = api.sceneImage(settings, prompt, "1024x1024") ?: return@launch
                val bytes = api.fetchBytes(ref) ?: return@launch
                val dir = File(ctx.filesDir, "portraits/$slotId").apply { mkdirs() }
                val f = File(dir, "${id}_${emotion}_${System.currentTimeMillis()}.img").also { it.writeBytes(bytes) }
                val g = game?.takeIf { it.id == slotId } ?: return@launch
                g.portraits[key]?.let { File(it).delete() }
                game = store.save(g.copy(portraits = g.portraits + (key to f.absolutePath)))
            } finally { drawing -= key }
        }
    }

    /** Redraws a character's neutral portrait (from the Status screen). */
    fun redrawPortrait(id: String) {
        val g = game ?: return
        ensurePortrait(g.id, Worlds.byId(g.worldId), id, "neutral", force = true)
    }

    private fun fetchScene(prompt: String, slotId: String, world: World) = viewModelScope.launch {
        val ref = api.sceneImage(settings, "$prompt. ${world.imageStyle}. ${settings.artDirection}") ?: return@launch
        val bytes = api.fetchBytes(ref) ?: return@launch
        val dir = File(ctx.filesDir, "images/$slotId").apply { mkdirs() }
        val f = File(dir, "${System.currentTimeMillis()}.img").also { it.writeBytes(bytes) }
        val g = game?.takeIf { it.id == slotId } ?: return@launch
        game = store.save(g.copy(log = g.log + LogEntry("image", f.absolutePath)))
    }

    override fun onCleared() { speaker.shutdown() }
}
