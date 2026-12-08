package com.example.airpg

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable

@Serializable
data class Npc(val id: String, val name: String, val desc: String = "")

@Serializable
data class World(
    val id: String,
    val title: String,
    val tagline: String,
    val setting: String,
    val npcs: List<Npc>,
    val imageStyle: String,
    val stats: List<String>,
    val statPoints: Int,
    val opening: String,
    val custom: Boolean = false
)

object Worlds {
    private val DROWNED = World(
        id = "drowned_crown",
        title = "The Drowned Crown",
        tagline = "Dark fantasy. A dying king, a hungry sea, and a mark on your hand.",
        stats = listOf("strength", "persuasion", "stealth", "intellect"),
        statPoints = 4,
        imageStyle = "dark fantasy digital painting, painterly semi-realistic, dramatic rim lighting, muted teal and ash palette with warm lantern accents, detailed, no text, no watermark",
        npcs = listOf(Npc("mira", "Mira Vance"), Npc("anselm", "Brother Anselm"), Npc("maelis", "Regent Maelis"),
            Npc("rook", "Rook"), Npc("seraphine", "Seraphine"), Npc("dren", "Captain Dren")),
        opening = "Begin Act 1 in Saltgate. The player is a nobody who witnesses a Crown raid and discovers the tide mark.",
        setting = """
PREMISE: Three centuries ago King Aurelian drowned half the continent to stop an invasion. The Tide Pact holds the sea back but demands a Tidebound, a person given to the sea each generation. King Corvane IV is dying and has hidden who is next. The player carries the tide mark and is hunted by everyone.
PLACES: Saltgate (stilt-city harbor, start), Highspire (royal capital), The Murk (flooded forest, home of the Hollow spirits), Ashfen (burned wetland held by deserters), Veyra's Reach (Tide Warden monastery), The Sunken Cathedral (final act).
FACTIONS: Crown (Regent Maelis Thorne, wants to control the sacrifice). Tide Wardens (split between believers and secret pact-breakers). Lanternmen (smuggler guild that secretly shelters orphans). The Hollow (spirits who want the Pact ended). Ashen Banner (deserter army under Rook).
NPCS: mira = Mira Vance, 26, Lanternmen fixer, quick-witted, guarded; short messy black hair with salt-bleached streak, green eyes, scar on left eyebrow, teal harbor coat; her sister was a past candidate. anselm = Brother Anselm, 60s, gentle Warden scholar, white short beard, grey wool robe; secretly falsified royal records. maelis = Regent Maelis Thorne, 40s, elegant and pragmatic, silver-streaked auburn braided crown, midnight-blue gown; believes one life for thousands is simple math. rook = Rook, 30s, scarred warlord, shaved head, burn scar on right cheek, leather and iron pauldron; blunt, offers force not sacrifice. seraphine = Seraphine, the First Hollow, translucent pale spirit girl, seaweed-dark hair, glowing blue eyes; soft-spoken, knows the truth. dren = Captain Dren Halloway, honorable Crown officer hunting the player, square jaw, navy coat with gold buttons; can be turned or killed.
STRUCTURE: Act 1 Saltgate (witness a raid, get the mark, choose who to trust, escape). Act 2 The Divide (Murk, Ashfen, Veyra's Reach; learn the truth; each faction offers sacrifice, defiance or release). Act 3 Sunken Cathedral. Endings by flags and bonds: Willing Tide, Broken Pact, Crowned Tide, Hollow Dawn, Ash and Salt; allow others if earned. About 30-40 turns per act.
FLAGS TO USE: knows_mark_origin, trusted_anselm, killed_dren, lanternmen_allied, hollow_befriended, rook_oath, learned_pact_truth, betrayed_ally.
""".trimIndent()
    )

    private val ISEKAI = World(
        id = "reborn_elaris",
        title = "Reborn in Elaris",
        tagline = "Isekai. You died. The goddess filed it wrong. Now you have a strange gift and a world to ruin or save.",
        stats = listOf("might", "wits", "charm", "luck"),
        statPoints = 5,
        imageStyle = "vibrant fantasy anime-inspired illustration, detailed backgrounds, soft cinematic lighting, expressive faces, no text, no watermark",
        npcs = listOf(Npc("lyra", "Lyra"), Npc("kaelen", "Sir Kaelen"), Npc("mimi", "Mimi"),
            Npc("garrick", "Garrick"), Npc("vorsk", "Vorsk")),
        opening = "Begin with the player's death on Earth, the meeting with Lyra, and the choice of one Quirk (offer 4 double-edged options fitted to their backstory as the first choices). Then place them in Brindle.",
        setting = """
PREMISE: The player died on Earth. Lyra, a flustered goddess-clerk, botched the paperwork and sends them to Elaris with one strange Quirk (a powerful but double-edged ability the player picks at the start). Elaris has guild towns, dungeons called Wells, and a Demon Lord, Vorsk, on the Ember Throne. Hidden truth: earlier reborn heroes are not gone, they are trapped in the Wells powering the seal on the Ember Throne, and the Order of Dawn knows.
PLACES: Brindle (starter town, adventurers' guild), Greywood (monster forest), Lanternfall (big trade city), the Wells (dungeons), the Ember Throne (demon capital).
FACTIONS: Adventurers' Guild (jobs, ranks, rivalries). Order of Dawn (church that hunts and uses reborn). Beast Clans (distrust humans, honor debts). Ember Court (demons, more political than evil).
NPCS: lyra = Lyra, goddess-clerk, panicky, kind, bad at her job, pink hair and oversized ledger; guides the player by dream or omen. kaelen = Sir Kaelen, Order knight, idealist, silver armor, begins as ally and may learn the truth. mimi = Mimi, 19, beastfolk thief with fox ears, sarcastic, loyal once trusted. garrick = Garrick, gruff guildmaster of Brindle, scar over one eye, fair but tests newcomers. vorsk = Vorsk, the Demon Lord, courteous, exhausted, horned, wants the seal ended without losing his people.
STRUCTURE: Act 1 Brindle (first quest, guild rank, meeting Mimi and Garrick, a Well). Act 2 Lanternfall and the Order (learn what happens to the reborn; Kaelen's doubts; meet Vorsk's envoy). Act 3 Ember Throne. Endings: Hero of Dawn, Usurper of the Ember Throne, Liberator of the Reborn, A Quiet Life, Fall of the Reborn; allow others if earned. Keep a lighter comic tone in Act 1 that gets darker as the truth comes out.
FLAGS TO USE: quirk, guild_rank, trusted_kaelen, mimi_bond, saw_well_truth, met_vorsk, order_enemy.
""".trimIndent()
    )

    val builtin: List<World> = listOf(DROWNED, ISEKAI)

    /** Player-made worlds, loaded from storage at startup. */
    var custom by mutableStateOf<List<World>>(emptyList())

    val all: List<World> get() = builtin + custom
    fun byId(id: String): World = all.firstOrNull { it.id == id } ?: all.first()
}
