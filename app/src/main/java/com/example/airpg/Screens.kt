package com.example.airpg

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.File

private fun String.cap() = replaceFirstChar { it.uppercase() }

private val EMOJI = mapOf("neutral" to "😐", "happy" to "😊", "angry" to "😠", "sad" to "😢",
    "afraid" to "😨", "surprised" to "😲", "smug" to "😏")

@Composable
fun AppRoot(vm: AppViewModel) {
    BackHandler(enabled = vm.screen != Screen.HOME) { vm.back() }
    when (vm.screen) {
        Screen.HOME -> HomeScreen(vm)
        Screen.WORLDS -> WorldsScreen(vm)
        Screen.WORLD_EDIT -> WorldEditScreen(vm)
        Screen.CREATE -> CreateScreen(vm)
        Screen.GAME -> GameScreen(vm)
        Screen.STATUS -> StatusScreen(vm)
        Screen.GALLERY -> GalleryScreen(vm)
        Screen.SETTINGS -> SettingsScreen(vm)
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1)
        actions()
    }
}

// ---------------- Home ----------------
@Composable
fun HomeScreen(vm: AppViewModel) {
    var confirm by remember { mutableStateOf<SaveGame?>(null) }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI RPG", style = MaterialTheme.typography.headlineLarge)
        vm.saves.firstOrNull()?.let { s ->
            Button(onClick = { vm.openSave(s) }, modifier = Modifier.fillMaxWidth()) {
                Text("Continue: ${s.player.name} (${Worlds.byId(s.worldId).title})")
            }
        }
        Button(onClick = { vm.go(Screen.WORLDS) }, modifier = Modifier.fillMaxWidth()) { Text("New Game") }
        OutlinedButton(onClick = { vm.go(Screen.SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Settings") }
        if (vm.saves.isNotEmpty()) {
            Text("Saved games", style = MaterialTheme.typography.titleMedium)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vm.saves, key = { it.id }) { s ->
                    Card(Modifier.fillMaxWidth().clickable { vm.openSave(s) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${s.player.name} - ${Worlds.byId(s.worldId).title}", fontWeight = FontWeight.Bold)
                                Text("HP ${s.player.hp}/${s.player.maxHp}  |  ${s.turns} turns", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { confirm = s }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { s ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete this save?") },
            text = { Text("${s.player.name} will be gone for good.") },
            confirmButton = { TextButton(onClick = { vm.deleteSave(s); confirm = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

// ---------------- Worlds ----------------
private const val DEFAULT_STYLE = "cinematic digital painting, detailed, dramatic lighting, expressive faces, no text, no watermark"
private const val DEFAULT_OPENING = "Begin the story with an engaging opening scene that introduces the player's situation, then offer the first choices."

private fun npcId(name: String): String =
    name.lowercase().trim().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "npc" }

@Composable
fun WorldsScreen(vm: AppViewModel) {
    var del by remember { mutableStateOf<World?>(null) }
    var blocked by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar("Choose a world", { vm.back() })
        Button(onClick = { vm.newWorld() }, modifier = Modifier.fillMaxWidth()) { Text("+ Create your own world") }
        Worlds.all.forEach { w ->
            Card(Modifier.fillMaxWidth().clickable { vm.selectedWorld = w; vm.go(Screen.CREATE) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(w.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(w.tagline)
                    if (w.custom) Row {
                        TextButton(onClick = { vm.editWorld(w) }) { Text("Edit") }
                        TextButton(onClick = { del = w }) { Text("Delete") }
                    }
                }
            }
        }
    }
    del?.let { w ->
        AlertDialog(
            onDismissRequest = { del = null },
            title = { Text("Delete ${w.title}?") },
            text = { Text("This removes the world. Saved games that use it must be deleted first.") },
            confirmButton = { TextButton(onClick = { blocked = !vm.deleteWorld(w); del = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { del = null }) { Text("Cancel") } }
        )
    }
    if (blocked) AlertDialog(
        onDismissRequest = { blocked = false },
        title = { Text("Can't delete yet") },
        text = { Text("A saved game still uses this world. Delete that save from the home screen first.") },
        confirmButton = { TextButton(onClick = { blocked = false }) { Text("OK") } }
    )
}

// ---------------- World creator ----------------
@Composable
fun WorldEditScreen(vm: AppViewModel) {
    val ex = vm.editingWorld
    var idea by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(ex?.title ?: "") }
    var tagline by remember { mutableStateOf(ex?.tagline ?: "") }
    var setting by remember { mutableStateOf(ex?.setting ?: "") }
    var statsText by remember { mutableStateOf(ex?.stats?.joinToString(", ") ?: "strength, wits, charm, luck") }
    var points by remember { mutableIntStateOf(ex?.statPoints ?: 4) }
    var style by remember { mutableStateOf(ex?.imageStyle ?: DEFAULT_STYLE) }
    var opening by remember { mutableStateOf(ex?.opening ?: DEFAULT_OPENING) }
    val npcs = remember {
        mutableStateListOf<Pair<String, String>>().apply { ex?.npcs?.forEach { add(it.name to it.desc) } }
    }
    val stats = statsText.split(",").map { it.trim().lowercase().replace(" ", "_") }
        .filter { it.isNotBlank() }.distinct().take(6)

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar(if (ex == null) "New world" else "Edit world", { vm.back() })

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Draft with AI", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(idea, { idea = it }, Modifier.fillMaxWidth(), minLines = 2,
                    label = { Text("Describe your idea in a sentence or two") })
                Button(
                    onClick = {
                        vm.generateWorld(idea) { g ->
                            if (g.title.isNotBlank()) title = g.title
                            tagline = g.tagline
                            if (g.setting.isNotBlank()) setting = g.setting
                            if (g.stats.isNotEmpty()) statsText = g.stats.joinToString(", ")
                            if (g.artStyle.isNotBlank()) style = g.artStyle
                            if (g.opening.isNotBlank()) opening = g.opening
                            if (g.characters.isNotEmpty()) {
                                npcs.clear()
                                g.characters.take(8).forEach { npcs.add(it.name to it.description) }
                            }
                        }
                    },
                    enabled = !vm.generating && idea.isNotBlank(), modifier = Modifier.fillMaxWidth()
                ) { Text(if (vm.generating) "Writing your world..." else "Generate (fills the form below)") }
                if (vm.generating) LinearProgressIndicator(Modifier.fillMaxWidth())
                vm.genError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
        }

        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
        OutlinedTextField(tagline, { tagline = it }, Modifier.fillMaxWidth(), label = { Text("Tagline") })
        OutlinedTextField(setting, { setting = it }, Modifier.fillMaxWidth(), minLines = 8,
            label = { Text("World: premise, places, factions, acts, endings, tone") })

        Text("Characters", style = MaterialTheme.typography.titleMedium)
        npcs.forEachIndexed { i, (name, desc) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(name, { npcs[i] = it to desc }, Modifier.fillMaxWidth(),
                        label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(desc, { npcs[i] = name to it }, Modifier.fillMaxWidth(), minLines = 2,
                        label = { Text("Looks, personality, secret") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("portrait_${npcId(name)}_<emotion>.png", Modifier.weight(1f), fontSize = 11.sp)
                        TextButton(onClick = { npcs.removeAt(i) }) { Text("Remove") }
                    }
                }
            }
        }
        OutlinedButton(onClick = { npcs.add("" to "") }, enabled = npcs.size < 8, modifier = Modifier.fillMaxWidth()) {
            Text("+ Add character")
        }

        OutlinedTextField(statsText, { statsText = it }, Modifier.fillMaxWidth(),
            label = { Text("Stats (comma separated, 2 to 6)") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Starting stat points: $points", Modifier.weight(1f))
            OutlinedButton(onClick = { points = (points - 1).coerceAtLeast(2) }) { Text("-") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { points = (points + 1).coerceAtMost(8) }) { Text("+") }
        }
        OutlinedTextField(style, { style = it }, Modifier.fillMaxWidth(), label = { Text("Image style") })
        OutlinedTextField(opening, { opening = it }, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text("How the story begins") })

        Button(
            onClick = {
                val list = npcs.filter { it.first.isNotBlank() }
                    .map { (n, d) -> Npc(npcId(n), n.trim(), d.trim()) }.distinctBy { it.id }
                vm.saveWorld(World(
                    id = "", title = title.trim(), tagline = tagline.trim(), setting = setting.trim(),
                    npcs = list, imageStyle = style.ifBlank { DEFAULT_STYLE }, stats = stats, statPoints = points,
                    opening = opening.ifBlank { DEFAULT_OPENING }
                ))
            },
            enabled = title.isNotBlank() && setting.isNotBlank() && stats.size >= 2,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save world") }
    }
}

// ---------------- Character creation ----------------
@Composable
fun CreateScreen(vm: AppViewModel) {
    val w = vm.selectedWorld ?: return
    var name by remember { mutableStateOf("") }
    var backstory by remember { mutableStateOf("") }
    val pts = remember { mutableStateMapOf<String, Int>().apply { w.stats.forEach { put(it, 0) } } }
    val left = w.statPoints - pts.values.sum()
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar(w.title, { vm.back() })
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
        OutlinedTextField(backstory, { backstory = it }, Modifier.fillMaxWidth(), minLines = 3,
            label = { Text("Backstory (optional)") })
        Text("Stat points left: $left", style = MaterialTheme.typography.titleMedium)
        w.stats.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.cap(), Modifier.weight(1f))
                OutlinedButton(onClick = { if ((pts[s] ?: 0) > 0) pts[s] = (pts[s] ?: 0) - 1 }) { Text("-") }
                Text("${pts[s] ?: 0}", Modifier.padding(horizontal = 14.dp), fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { if (left > 0 && (pts[s] ?: 0) < 3) pts[s] = (pts[s] ?: 0) + 1 }) { Text("+") }
            }
        }
        Button(onClick = { vm.startNewGame(w, name, backstory, pts.toMap()) },
            enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Begin") }
    }
}

// ---------------- Game ----------------
@Composable
fun GameScreen(vm: AppViewModel) {
    val g = vm.game ?: return
    val world = Worlds.byId(g.worldId)
    val listState = rememberLazyListState()
    // Index where the newest response starts (just after the last player action).
    val freshStart = g.log.indexOfLast { it.kind == "player" || it.kind == "roll" } + 1
    LaunchedEffect(g.log.size) {
        if (g.log.isNotEmpty()) listState.animateScrollToItem(freshStart.coerceAtMost(g.log.lastIndex))
    }
    val isStreaming = vm.streamingText != null
    LaunchedEffect(isStreaming) {
        if (isStreaming) listState.animateScrollToItem(g.log.size)
    }
    var input by remember { mutableStateOf("") }
    val t = g.lastTurn

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 10.dp)) {
        TopBar(world.title, { vm.back() }) {
            TextButton(onClick = { vm.go(Screen.STATUS) }) { Text("Lv ${g.player.level}  ❤️ ${g.player.hp}") }
            TextButton(onClick = { vm.go(Screen.GALLERY) }) { Text("🖼") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            itemsIndexed(g.log) { i, e ->
                LogItem(e, vm.settings, animate = vm.animateLast && vm.settings.typewriter && i >= freshStart, game = g)
            }
            vm.streamingText?.let { txt ->
                item(key = "streaming") {
                    Card(Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(if (txt.isEmpty()) "..." else txt + "▍", Modifier.padding(12.dp),
                            fontSize = vm.settings.textSize.sp, fontStyle = FontStyle.Italic)
                    }
                }
            }
        }
        if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        vm.error?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f), fontSize = 13.sp)
                TextButton(onClick = { vm.retry() }) { Text("Retry") }
            }
        }
        if (!vm.loading && t != null) {
            val roll = t.rollRequired
            if (roll != null) {
                Button(onClick = { vm.rollDice() }, modifier = Modifier.fillMaxWidth()) {
                    Text("🎲 Roll ${roll.skill.cap()} (DC ${roll.dc})")
                }
            } else {
                t.choices.forEach { c ->
                    OutlinedButton(onClick = { vm.choose(c) }, modifier = Modifier.fillMaxWidth()) { Text(c) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), enabled = !vm.loading, maxLines = 3,
                placeholder = { Text("Do anything...") })
            Spacer(Modifier.width(6.dp))
            Button(onClick = { if (input.isNotBlank()) { vm.choose(input.trim()); input = "" } }, enabled = !vm.loading) { Text("Send") }
        }
    }
}

@Composable
fun LogItem(e: LogEntry, s: Settings, animate: Boolean, game: SaveGame) {
    when (e.kind) {
        "narration" -> Card(Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            TypeText(e.text, animate, s.textSize, Modifier.padding(12.dp), italic = true)
        }
        "npc" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            val id = e.speaker ?: ""
            Portrait(id, e.emotion, 84.dp, portraitFile(game, id, e.emotion))
            Spacer(Modifier.width(8.dp))
            Card(Modifier.weight(1f)) {
                Column(Modifier.padding(12.dp)) {
                    Text("${game.names[id] ?: id.cap()} ${EMOJI[e.emotion] ?: ""}", fontWeight = FontWeight.Bold, fontSize = (s.textSize - 2).sp)
                    TypeText(e.text, animate, s.textSize, Modifier)
                }
            }
        }
        "player" -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Card(Modifier.widthIn(max = 300.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text(e.text, Modifier.padding(12.dp), fontSize = s.textSize.sp)
            }
        }
        "roll" -> Text(e.text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        "system" -> Card(Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF123A35))) {
            Text("◆ System: " + e.text, Modifier.padding(12.dp), color = Color(0xFF2BD0AC), fontWeight = FontWeight.Bold,
                fontSize = (s.textSize - 2).sp)
        }
        "image" -> AsyncImage(File(e.text), null, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.FillWidth)
    }
}

@Composable
fun TypeText(text: String, animate: Boolean, sizeSp: Float, modifier: Modifier, italic: Boolean = false) {
    var n by remember(text) { mutableIntStateOf(if (animate) 0 else text.length) }
    LaunchedEffect(text, animate) {
        if (animate) while (n < text.length) { delay(14); n = (n + 2).coerceAtMost(text.length) }
    }
    Text(text.take(n), modifier, fontSize = sizeSp.sp, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal)
}

/** Generated portrait for this emotion, else the neutral one, else null. */
fun portraitFile(g: SaveGame, id: String, emotion: String): File? =
    (g.portraits["$id|$emotion"] ?: g.portraits["$id|neutral"])?.let { File(it) }?.takeIf { it.exists() }

/** Uses a generated portrait if there is one, then drawable portrait_<id>_<emotion>, then portrait_<id>_neutral, then a letter badge. */
@Composable
fun Portrait(speakerId: String, emotion: String, size: Dp, file: File? = null) {
    if (file != null) {
        AsyncImage(file, speakerId, Modifier.size(size).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
        return
    }
    val ctx = LocalContext.current
    val slug = speakerId.lowercase().trim().replace(" ", "_")
    val resId = remember(slug, emotion) {
        var id = ctx.resources.getIdentifier("portrait_${slug}_$emotion", "drawable", ctx.packageName)
        if (id == 0) id = ctx.resources.getIdentifier("portrait_${slug}_neutral", "drawable", ctx.packageName)
        id
    }
    if (resId != 0) {
        Image(painterResource(resId), speakerId, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        val hue = Color.hsv((slug.hashCode().mod(360)).toFloat(), 0.45f, 0.55f)
        Box(Modifier.size(size).clip(CircleShape).background(hue), contentAlignment = Alignment.Center) {
            Text(speakerId.take(1).uppercase().ifEmpty { "?" }, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------- Status ----------------
@Composable
fun StatusScreen(vm: AppViewModel) {
    val g = vm.game ?: return
    val p = g.player
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TopBar("Status", { vm.back() })
        Text(p.name, style = MaterialTheme.typography.headlineSmall)
        if (p.backstory.isNotBlank()) Text(p.backstory, fontStyle = FontStyle.Italic)
        Text("Level ${p.level}  ·  ${p.gold} gold", fontWeight = FontWeight.Bold)
        Text("HP ${p.hp}/${p.maxHp}")
        LinearProgressIndicator(progress = { p.hp.toFloat() / p.maxHp.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFFF7A59))
        Text("MP ${p.mp}/${p.maxMp}")
        LinearProgressIndicator(progress = { p.mp.toFloat() / p.maxMp.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF7AA8FF))
        Text("XP ${p.xp}/${xpToNext(p.level)}")
        LinearProgressIndicator(progress = { p.xp.toFloat() / xpToNext(p.level) }, modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFFFC65C))
        Section("Stats") { p.stats.forEach { (k, v) -> Text("${k.cap()}: +$v") } }
        Section("Skills") { if (p.skills.isEmpty()) Text("None yet") else p.skills.forEach { Text("★ $it") } }
        val met = (g.looks.keys + g.portraits.keys.map { it.substringBefore('|') }).distinct()
        if (met.isNotEmpty()) Section("Characters (tap to redraw)") {
            met.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { id ->
                        Column(Modifier.weight(1f).clickable { vm.redrawPortrait(id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Portrait(id, "neutral", 96.dp, portraitFile(g, id, "neutral"))
                            Text(g.names[id] ?: id.cap(), fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (p.factions.isNotEmpty()) Section("Factions") {
            p.factions.forEach { (k, v) -> Text("$k: ${if (v > 0) "+" else ""}$v",
                color = if (v > 0) Color(0xFF2BD0AC) else if (v < 0) Color(0xFFFF7A59) else Color.Unspecified) }
        }
        Section("Inventory") { if (p.inventory.isEmpty()) Text("Nothing yet") else p.inventory.forEach { Text("• $it") } }
        Section("Relationships") {
            if (p.relationships.isEmpty()) Text("No bonds yet")
            p.relationships.forEach { (k, v) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k.cap(), Modifier.width(100.dp))
                    LinearProgressIndicator(progress = { (v + 5) / 10f }, modifier = Modifier.weight(1f))
                    Text("  $v")
                }
            }
        }
        Section("Story so far") { Text(g.summary.ifBlank { "Just beginning." }) }
        if (p.flags.isNotEmpty()) Section("Flags") { p.flags.forEach { (k, v) -> Text("$k: $v", fontSize = 13.sp) } }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

// ---------------- Gallery ----------------
@Composable
fun GalleryScreen(vm: AppViewModel) {
    val files = remember(vm.game?.log?.size) { vm.images() }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp)) {
        TopBar("Gallery", { vm.back() })
        if (files.isEmpty()) Text("No scene art yet. Images appear at key moments.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(files, key = { it.name }) { f ->
                AsyncImage(f, null, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.FillWidth)
            }
        }
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar("Settings", { vm.back() })
        OutlinedTextField(s.proxyUrl, { vm.updateSettings(s.copy(proxyUrl = it.trim())) }, Modifier.fillMaxWidth(),
            label = { Text("Proxy URL") }, singleLine = true)
        OutlinedTextField(s.appToken, { vm.updateSettings(s.copy(appToken = it.trim())) }, Modifier.fillMaxWidth(),
            label = { Text("App token") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(s.contentSetting, { vm.updateSettings(s.copy(contentSetting = it)) }, Modifier.fillMaxWidth(),
            label = { Text("Content setting (sent to the game master)") }, minLines = 3)
        Text("Text size: ${s.textSize.toInt()}")
        Slider(s.textSize, { vm.updateSettings(s.copy(textSize = it)) }, valueRange = 14f..26f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Read narration aloud", Modifier.weight(1f))
            Switch(s.tts, { vm.updateSettings(s.copy(tts = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Typewriter effect (when not streaming)", Modifier.weight(1f))
            Switch(s.typewriter, { vm.updateSettings(s.copy(typewriter = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stream text live (needs updated proxy)", Modifier.weight(1f))
            Switch(s.streaming, { vm.updateSettings(s.copy(streaming = it)) })
        }
        Text("Images (each one is billed by OpenAI)", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Scene art at key moments", Modifier.weight(1f))
            Switch(s.sceneArt, { vm.updateSettings(s.copy(sceneArt = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Generate character portraits", Modifier.weight(1f))
            Switch(s.portraits, { vm.updateSettings(s.copy(portraits = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Extra portrait per emotion (costs more)", Modifier.weight(1f))
            Switch(s.emotionPortraits, { vm.updateSettings(s.copy(emotionPortraits = it)) }, enabled = s.portraits)
        }
        OutlinedTextField(s.artDirection, { vm.updateSettings(s.copy(artDirection = it)) }, Modifier.fillMaxWidth(),
            label = { Text("Art direction (added to every image)") }, minLines = 3)
        TextButton(onClick = { vm.updateSettings(s.copy(artDirection = DEFAULT_ART_DIRECTION)) }) { Text("Reset art direction") }
    }
}
