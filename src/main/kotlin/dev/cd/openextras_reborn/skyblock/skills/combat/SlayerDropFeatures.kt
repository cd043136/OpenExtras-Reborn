package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.tracker.SlayerTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.StatLine
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import java.util.regex.Pattern

/**
 * Copy Rare Drops (copies drop messages of the chosen rarity and up) and the Enderman, Blaze and
 * Vampire drop counts for the slayer loot tracker.
 *
 * Ported from OpenExtras skyblock.skills.combat.SlayerDropFeatures.
 */
object SlayerDropFeatures {
    private val DROP_PREFIXES = arrayOf("RARE DROP!", "VERY RARE DROP!", "CRAZY RARE DROP!", "INSANE DROP!")

    /** Drops that can come several at a time: "RARE DROP! (3x Name)". */
    private val COUNTED_DROPS = setOf(
        "Twilight Arrow Poison", "Blaze Rod Dist", "Glowstone Dist", "Magma Cream Dist", "Nether Wart Dist",
        "Gabagool Dist", "Wisp's Ice-Flavored Water", "Flawed Opal Gems",
    )

    /** When the last slayer RNG drop came, for the "RNG took" message; -1 once reported. */
    @JvmField var lastRngTime = -1L

    fun init() {
        SlayerLootHud()
    }

    private fun countRareDrop(slayer: String, cleanText: String) {
        val drops = SlayerTracker.RARE_DROPS.getValue(slayer)
        for ((key, index) in drops) {
            if (key in COUNTED_DROPS) {
                val matcher = Pattern.compile("RARE DROP! \\((?<amount>\\d+)x .*$key.*\\)").matcher(cleanText)
                if (matcher.find()) {
                    SlayerTracker.addDrop(slayer, index, matcher.group("amount").toInt())
                    continue
                }
            }
            if (cleanText.contains(key)) SlayerTracker.addDrop(slayer, index, 1)
        }
    }

    /** A gold "Enchanted" bundle is the legendary one. */
    private fun countVampireDrop(formattedText: String, cleanText: String) {
        if (!cleanText.contains("Enchanted Book Bundle")) {
            countRareDrop("vamp", cleanText)
            return
        }
        val bundle = if (formattedText.contains("§6Enchanted")) "Legendary Book Bundle" else "Enchanted Book Bundle"
        SlayerTracker.addDrop("vamp", SlayerTracker.RARE_DROPS.getValue("vamp").getValue(bundle), 1)
    }

    @SubscribeEvent
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type == 2.toByte()) return
        val formattedText = TextCompat.formattedText(event.message)
        if (formattedText.contains(":")) return
        val cleanText = Utils.stripFormatting(formattedText)
        if (OerConfig.copyRareDrops != 0 && cleanText.contains("DROP!")) {
            val prefixes = DROP_PREFIXES.drop(OerConfig.copyRareDrops - 1)
            if (prefixes.any { cleanText.contains(it) }) Utils.copyToClipboard(cleanText, "Copied Rare Drop to Clipboard!")
        }
        val island = LocationTracker.currentIsland
        if ((island == SkyblockIsland.THE_END || island == SkyblockIsland.CRIMSON_ISLE || island == SkyblockIsland.THE_RIFT) &&
            cleanText.contains("DROP!")
        ) {
            countRareDrop("ender", cleanText)
            countRareDrop("blaze", cleanText)
            countVampireDrop(formattedText, cleanText)
        }
    }
}

/**
 * Slayer Loot: the chosen slayer's kills and drops, the time since the last RNG drop and bosses
 * since. Shown only on that slayer's islands.
 *
 * Ported from OpenExtras skyblock.skills.combat.SlayerLootHud.
 */
class SlayerLootHud : HudElement("Slayer Loot", 0.276f, 0.527f), SlowTickListener {
    private var timeSinceRng = formatTimeSince(SlayerTracker.lastRngTime)

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = lineHeightsOf(19)
    override fun getWidth() = mc.font.width("Bosses Since RNG:          ")
    override fun isEnabled() = OerConfig.showSlayerCounter

    override fun render() {
        currentRow = 0
        when (OerConfig.editSlayerCounter) {
            0 -> drawStatLines(REVENANT_LINES, SlayerTracker.revenantDrops)
            1 -> drawStatLines(TARANTULA_LINES, SlayerTracker.tarantulaDrops)
            2 -> drawStatLines(SVEN_LINES, SlayerTracker.svenDrops)
            3 -> drawStatLines(ENDERMAN_LINES, SlayerTracker.endermanDrops)
            4 -> drawStatLines(BLAZE_LINES, SlayerTracker.blazeDrops)
            5 -> drawStatLines(VAMPIRE_LINES, SlayerTracker.vampireDrops)
        }
        drawRow(5636095, "Time Since RNG:", timeSinceRng)
        drawCountRow(5636095, "Bosses Since RNG:", SlayerTracker.bossesSinceRng)
    }

    override fun isVisibleOnIsland(island: SkyblockIsland) = when (OerConfig.editSlayerCounter) {
        0 -> island == SkyblockIsland.THE_HUB || island == SkyblockIsland.CRYSTAL_HOLLOWS || island == SkyblockIsland.DEEP_CAVERNS
        1 -> island == SkyblockIsland.SPIDERS_DEN
        2 -> island == SkyblockIsland.THE_HUB || island == SkyblockIsland.THE_PARK
        3 -> island == SkyblockIsland.THE_END
        4 -> island == SkyblockIsland.CRIMSON_ISLE
        else -> true
    }

    override fun renderPreview() {
        currentRow = 0
        drawCountRow(16755200, "Svens Killed:", 100000)
        drawCountRow(5635925, "Item Drop 1:", 0)
        drawCountRow(5592575, "Item Drop 2:", 0)
        drawCountRow(11141290, "Item Drop 3:", 0)
        drawCountRow(16755200, "Item Drop 4:", 0)
        drawRow(5636095, "Time Since RNG:", "NaN")
        drawRow(5636095, "Bosses Since RNG:", "1M")
    }

    override fun onTick() {
        timeSinceRng = formatTimeSince(SlayerTracker.lastRngTime)
    }

    private companion object {
        val REVENANT_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Rev Bosses Slain:`9`FFAA00", "Revenant Flesh:`0`55FF55", "Revenant Viscera:`10`5555FF", "Foul Flesh:`1`5555FF",
            "Pestilence Runes:`2`00AA00", "Smite VII Books:`3`FFFFFF", "Undead Catalysts:`4`55FFFF", "Beheaded Horror:`5`AA00AA",
            "Rev Catalysts:`6`FF5555", "Snake Runes:`7`00AA00", "Scythe Blades:`8`FFAA00", "Shards:`11`FFAA00",
            "Warden Hearts:`12`FFAA00",
        )
        val TARANTULA_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Tar Bosses Slain:`8`ffaa00", "Tarantula Webs:`0`55ff55", "Arrow Poison:`1`00aa00", "Bite Runes:`2`555555",
            "Bane VI Books:`3`ffffff", "Spider Catalysts`4`55ffff", "Tarantula Talis:`5`aa00aa", "Fly Swatters:`6`ff55ff",
            "Digested Mosquito:`7`ffaa00",
        )
        val SVEN_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Svens Slain:`8`ffaa00", "Wolf Teeth:`0`55ff55", "Hamster Wheels:`1`5555ff", "Spirit Runes:`2`55ffff",
            "Critical VI Books:`3`ffffff", "Red Claw Eggs:`4`aa0000", "Couture Runes:`5`ffaa00", "Grizzly Baits:`6`55ffff",
            "Overfluxes:`7`aa00aa",
        )
        val ENDERMAN_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Endermen Slain:`0`ad03fc", "Smarty Pants Books:`1`dad7db", "Mana Steal Books:`2`dad7db", "Twilight Poison:`3`85ffba",
            "Null Atom`4`8e58c4", "End Rune:`5`cc49e3", "Endersnake Rune:`6`cc49e3", "Sinful Dice:`7`cc49e3",
            "Transmission Tuner:`8`cc49e3", "Summoning Eyes:`9`cc49e3", "Etherwarp Merger:`10`cc49e3", "Enchant Rune:`11`7562d1",
            "Handy Blood Chalice:`12`7562d1", "Pocket Espresso:`13`7562d1", "Void Conqueror Skin:`14`d119a6",
            "Judgement Core:`15`d119a6", "Upgraded Artifact:`16`b50730", "Ender Slayer VII:`17`b50730",
        )
        val BLAZE_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Blaze Killed:`0`f5e342", "Lavatears Runes:`1`7562d1", "Ice-Flavored Waters:`2`ffffff", "Flawed Opal Gems:`16`52e35e",
            "Magma Arrows:`3`e8713a", "Mana Disintegrator`4`7562d1", "Kelvin Inverter:`6`7562d1", "Blaze Rod Dist:`7`7562d1",
            "Glowstone Dist:`8`7562d1", "Magma Cream Dist:`9`7562d1", "Nether Wart Dist:`10`7562d1", "Gabagool Dist:`11`7562d1",
            "Scorched Power:`12`ebd938", "Archfiend Dice:`13`aa3eed", "Fire Aspect III:`14`ffffff", "Fiery Burst Rune:`15`7562d1",
            "Scorched Books`5`f569ff", "Duplex I:`17`f569ff", "High Class Archfiend:`18`f07c3e", "Engineering Plans`19`f07c3e",
            "Subzero Inverter`20`f07c3e",
        )
        val VAMPIRE_LINES: Array<StatLine> = HudRenderable.parseStatLineArray(
            "Vampires Killed:`0`f5e342", "Quantum Bundle:`1`7562d1", "Soultwist Runes:`2`7562d1", "Bubba Blister:`3`7562d1",
            "Fang-tastic Cookie:`4`e8713a", "Guardian Lucky Block:`5`e8713a", "McGrubber's Burger:`6`f07c3e",
            "Unfanged Vampire:`7`f07c3e", "'The One' Bundle:`8`ff2b1c",
        )
    }
}
