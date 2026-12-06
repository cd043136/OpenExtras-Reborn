package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.tracker.DungeonSplitsTracker
import dev.cd.openextras_reborn.common.tracker.GiantsTracker
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.features.ContainerFeatures
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.TextAlignment
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.core.component.DataComponents
import net.minecraft.client.renderer.state.MapRenderState
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.MapItem
import java.awt.Color
import kotlin.math.floor

private fun centered(text: String, x: Int, y: Int, color: Int) = LegacyGui.drawCenteredString(HudManager.graphics, text, x, y, color)

/**
 * Dungeons Map: the map in the last hotbar slot, 128 pixels, with a red mark on the side the
 * player faces and, with Chroma Map, a rainbow background.
 *
 * Ported from OpenExtras features.dungeons.DungeonMapHud.
 */
class DungeonMapHud : HudElement("Dungeons Map", 0.146f, 0.222f) {
    private val renderState = MapRenderState()
    private var hasMap = false

    init {
        alignment = TextAlignment.CENTERED
    }

    override fun getHeight() = 128
    override fun getWidth() = 128
    override fun isEnabled() = OerConfig.showDungeonMap

    override fun render() {
        if (!MiscFeatures.inDungeon) {
            hasMap = false
            return
        }
        try {
            val player = mc.player ?: return
            val stack = player.inventory.getItem(8)
            if (stack.`is`(Items.FILLED_MAP)) {
                val id = stack.get(DataComponents.MAP_ID)
                val data = MapItem.getSavedData(id, mc.level!!)
                if (id != null && data != null) {
                    mc.mapRenderer.extractRenderState(id, data, renderState)
                    hasMap = true
                }
            }
            if (!hasMap) return
            val g = HudManager.graphics
            if (OerConfig.useChromaMap) {
                val now = System.currentTimeMillis()
                val top = Color.HSBtoRGB((now % 10000L) / 10000.0f, 0.5f, 0.8f)
                val bottom = Color.HSBtoRGB(((now + 1000L) % 10000L) / 10000.0f, 0.5f, 0.8f)
                LegacyGui.drawGradientRect(g, 0, 0, 128, 128, top, bottom)
            }
            val facing = floor(player.yRot * 4.0f / 360.0f + 0.5).toInt() and 3
            g.map(renderState)
            val red = Color.red.rgb
            when (facing) {
                0 -> LegacyGui.drawRect(g, 60, 127, 68, 129, red)
                1 -> LegacyGui.drawRect(g, -1, 60, 1, 68, red)
                2 -> LegacyGui.drawRect(g, 60, -1, 68, 1, red)
                else -> LegacyGui.drawRect(g, 127, 60, 129, 68, red)
            }
        } catch (_: Exception) {
            hasMap = false
        }
    }

    override fun renderPreview() {
        centered("Dungeons Map", getWidth() / 2, getHeight() / 2, 16755200)
    }
}

/**
 * Dungeons Loot: the loot counter of the floor being played (or the one picked in the settings),
 * under "Floor N Stats:" or "Master Mode Stats:".
 *
 * Ported from OpenExtras features.dungeons.DungeonLootHud.
 */
class DungeonLootHud : HudElement("Dungeons Loot", 0.516f, 0.527f), SlowTickListener {
    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = measuredHeight
    override fun getWidth() = measuredWidth
    override fun isEnabled() = OerConfig.showDungeonCounter

    override fun render() {
        currentRow = 0
        if (headerText != "") drawRow(16385387, headerText, "")
        val loot = DungeonLootTracker.defaultLoot[selectedFloor] ?: return
        for (key in loot.keys) {
            val value = DungeonLootTracker.lootByFloor[selectedFloor]!![key]!!
            drawRow(lootColor(key), key, if (key == "Time Spent") Utils.formatNumber(value) else formatCompact(value))
        }
    }

    override fun renderPreview() = render()

    override fun onTick() {
        if (OerConfig.editDungeonFloor != 0) selectedFloor = "F" + OerConfig.editDungeonFloor
        headerText = when {
            !selectedFloor.matches(Regex("F\\d+")) -> ""
            selectedFloor.contains("8") -> "Master Mode Stats:"
            else -> selectedFloor.replace("F", "Floor ") + " Stats:"
        }
        measuredWidth = mc.font.width("Recombobulator 3000:      ")
        val loot = DungeonLootTracker.defaultLoot[selectedFloor] ?: return
        measuredHeight = loot.size * 10 + 10
    }

    companion object {
        /** "F1".."F8"; set from the sidebar's floor. */
        @JvmField var selectedFloor = ""
        private var headerText = ""

        private fun lootColor(key: String): Int = when {
            key.contains("Bonzo") -> 4361717
            key.contains("Kills") || key.contains("Rose") -> 16532769
            key.contains("Recombobulator") || key.contains("Precursor") -> 16757854
            key.contains("Adaptive") || key.contains("Fuming") -> 12341247
            key.contains("Scarf") -> 4389372
            key.contains("Spirit") || key.contains("Giant") -> 16108535
            key.contains("Assassin") -> 11632322
            key.contains("Livid") || key.contains("Last Breath") -> 16753467
            key.contains("Shadow Fury") || key.contains("Warped Stone") || key.contains("Necromancer") -> 8725741
            key.contains("Implosion") || key.contains("Wither Shield") || key.contains("Shadow Warp") -> 7005026
            key.contains("Wither") -> 9133473
            key.contains("Fish") -> 14566725
            key.contains("Reroll") -> 49151
            key.contains("Master Star") -> 12006635
            key.contains("Master Skull") -> 3207318
            else -> 4390025
        }
    }
}

/**
 * Frag Counter: the F7 giants and their drops from the frag runs, and the blood open times. Shown
 * on floors with a 7.
 *
 * Ported from OpenExtras features.dungeons.FragCounterHud.
 */
class FragCounterHud : HudElement("Frag Counter", 0.7f, 0.6f) {
    override fun getHeight() = 110
    override fun getWidth() = mc.font.width("Average Blood Open Time:      ")
    override fun isEnabled() = OerConfig.showFragCounter

    override fun render() {
        if (MiscFeatures.currentFloor.contains("7")) renderPreview()
    }

    override fun renderPreview() {
        currentRow = 0
        val loot = GiantsTracker
        compactRow(14383627, "Total Runs:", loot.runs)
        compactRow(14363147, "Necron Giants:", loot.necronGiants)
        compactRow(14363147, "Diamante Handles:", loot.diamantesHandles)
        compactRow(765659, "Storm Giants:", loot.stormGiants)
        compactRow(765659, "L.A.S.R Eyes:", loot.lasrEyes)
        compactRow(14398731, "Maxor Giants:", loot.maxorGiants)
        compactRow(14398731, "Bigfoot Lassos:", loot.lassoes)
        compactRow(14377151, "Goldor Giants:", loot.goldorGiants)
        compactRow(14377151, "Jolly Pink Rocks:", loot.jollyPinkRocks)
        drawRow(1299530, "Total Open Time:", Utils.formatNumber(loot.timeSpent))
        val average = if (loot.runs != 0) NUMBER_FORMAT.format(loot.timeSpent.toDouble() / loot.runs) else "0"
        drawRow(1299530, "Average Open Time:", average + "s")
    }

    private fun compactRow(color: Int, label: String, count: Int) = drawRow(color, label, formatCompact(count.toLong()))
}

/**
 * Crypts: the crypts killed, three times the size: red under 3, blue under 5, then green. Hidden
 * in the boss room unless Crypts Counter In Boss.
 *
 * Ported from OpenExtras features.dungeons.CryptCounterHud.
 */
class CryptCounterHud : HudElement("Crypts", 0.5f, 0.38f) {
    override fun getHeight() = 30
    override fun getWidth() = 3 * mc.font.width("Crypts: 5")
    override fun isEnabled() = OerConfig.showCryptsCounter

    override fun render() {
        if (!MiscFeatures.inDungeon) return
        if (!OerConfig.cryptsCounterInBoss && DungeonFeatures.bossEntered) return
        val crypts = DungeonScoreCalculator.crypts
        val color = when {
            crypts >= 5 -> 1176898
            crypts >= 3 -> 3454187
            else -> 16060704
        }
        drawTripled("Crypts: $crypts", color)
    }

    override fun renderPreview() = drawTripled("Crypts: 0", 16060704)

    private fun drawTripled(text: String, color: Int) {
        val pose = HudManager.graphics.pose()
        pose.pushMatrix()
        pose.scale(3.0f, 3.0f)
        drawStyledString(text, 0, 0, color)
        pose.popMatrix()
    }
}

/**
 * Custom Splits: the time each split took, coloured against the best times (gold for a new best
 * split, green for the best run's pace, then lime, orange and red at 2 and 5 seconds behind).
 * Shown in dungeons, or in Kuudra's Hollow with the Kuudra splits.
 *
 * Ported from OpenExtras features.dungeons.CustomSplitsHud.
 */
class CustomSplitsHud : HudElement("Custom Splits", 0.9f, 0.0f) {
    override fun getHeight() = OerConfig.customSplitMessages.size * 10
    override fun getWidth() = DungeonScoreCalculator.splitNameWidth + 12 + mc.font.width(" > 1 hour")
    override fun isEnabled() = OerConfig.showCustomSplits

    override fun render() {
        val inDungeonSplits = MiscFeatures.inDungeon && OerConfig.editCustomSplitFloor <= 9
        if (!inDungeonSplits && !(LocationTracker.subLocation.contains("Kuudra's Hollow") && OerConfig.editCustomSplitFloor == 10)) return
        currentRow = 0
        val reached = DungeonScoreCalculator.splitReached
        val times = DungeonScoreCalculator.splitTimes
        val now = System.currentTimeMillis()
        for ((i, entry) in OerConfig.customSplitMessages.withIndex()) {
            if (i >= reached.size) break
            val name = entry.key.replace("&", "§")
            val elapsed = when {
                i > 0 && !reached[i - 1] -> 0L
                i > 0 -> (if (reached[i]) times[i] else now) - times[i - 1]
                else -> (if (reached[0]) times[0] else now) - DungeonFeatures.dungeonStartTime
            }
            val text = if (elapsed != 0L) Utils.formatMinutesSeconds(elapsed) else "0s"
            drawTwoColorRow(Color.green.rgb, splitColor(i, elapsed), name, text)
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawTwoColorRow(16711680, 15575825, "§aSplit 1:", "Time")
        drawTwoColorRow(16711680, 1895210, "§aSplit 2:", "Time")
    }

    private fun splitColor(index: Int, millis: Long): Int {
        val names = DungeonScoreCalculator.splitNames
        if (index !in names.indices) return 0x34ebcf
        return try {
            val name = names[index]
            val bestSplit = DungeonSplitsTracker.bestSplits[name]!!
            val seconds = millis / 1000.0
            if (bestSplit == 0.0 || seconds <= bestSplit) return 0xedab11
            val bestRun = DungeonSplitsTracker.bestRunSplits[name]!!
            when {
                bestRun == 0.0 || seconds <= bestRun -> 0x1ceb2a
                seconds - 2.0 < bestRun -> 0xa5fc0d
                seconds - 5.0 < bestRun -> 0xeb531c
                else -> 0xeb1c1c
            }
        } catch (_: Exception) {
            0x34ebcf
        }
    }
}

/**
 * The Higher Or Lower legend while the order is unknown and a bow is held. Not movable.
 * OpenExtras centred it on the element's width and height, which it never set, so it sat cut in
 * half at the top left corner; it is drawn at the top centre of the screen instead.
 *
 * Ported from OpenExtras features.dungeons.BlazeHpHud.
 */
class BlazeHpHud : HudElement("Unknown Blaze", 0.0f, 0.0f) {
    override fun getHeight() = 0
    override fun getWidth() = 0
    override fun isEnabled() = MiscFeatures.inDungeon && DungeonFeatures.blazeSolver.blazesByHp.isNotEmpty()
    override fun isMovable() = false

    override fun render() {
        if (DungeonFeatures.blazeSolver.sortOrder != 0) return
        if (mc.player?.mainHandItem?.item !is BowItem) return
        val g = HudManager.graphics
        val font = mc.font
        val centre = g.guiWidth() / 2
        val halfWidth = font.width("Green = Lowest") / 2
        LegacyGui.drawRect(g, centre - halfWidth, 0, centre + halfWidth, 27, 0x7f8a8a88)
        LegacyGui.drawString(g, "Blaze HP:", centre - font.width("Blaze HP:") / 2, 0, Color.cyan.rgb)
        LegacyGui.drawString(g, "Red = Highest", centre - font.width("Red = Highest") / 2, 9, Color.red.rgb)
        LegacyGui.drawString(g, "Green = Lowest", centre - font.width("Green = Lowest") / 2, 18, Color.green.rgb)
    }

    override fun renderPreview() {
    }
}

/**
 * Dungeons Overview: the reward chests' profits once the chests are seen (with Dungeon Profit
 * Display), else the run's times, doors, deaths, puzzles left and milestone.
 *
 * Ported from OpenExtras features.dungeons.DungeonOverviewHud.
 */
class DungeonOverviewHud : HudElement("Dungeons Overview", 0.5544f, 0.202f) {
    override fun getHeight() = 100
    override fun getWidth() = 145
    override fun isEnabled() =
        OerConfig.showRunOverview || OerConfig.showScoreApproximation || (OerConfig.dungeonProfitDisplay && OerConfig.showDungeonProfit)

    override fun render() {
        currentRow = 0
        if (!MiscFeatures.inDungeon) return
        if (OerConfig.dungeonProfitDisplay && ContainerFeatures.rewardChestProfits.isNotEmpty()) {
            var row = ContainerFeatures.rewardChestProfits.size - 1
            try {
                for ((profit, chest) in ContainerFeatures.rewardChestProfits) {
                    val text = if (profit == ContainerFeatures.UNKNOWN_PROFIT) "No Data Found" else NUMBER_FORMAT.format(profit.toLong())
                    drawStyledString(chest, 0, 10 * row, chestColor(chest))
                    drawStyledString(text, 80, 10 * row, profitColor(profit))
                    row--
                }
            } catch (_: ConcurrentModificationException) {
            }
            return
        }
        if (!OerConfig.showRunOverview) return
        val realTime = if (DungeonFeatures.dungeonStartTime != 0L) (System.currentTimeMillis() - DungeonFeatures.dungeonStartTime) / 1000.0 else 0.0
        drawTwoColorRow(1572701, 16713728, "Real Time:", realTime.toString())
        drawTwoColorRow(1572701, 16713728, "Ingame Time:", MiscFeatures.dungeonStats[0])
        drawCountRow(9145227, "Wither Doors:", MiscFeatures.dungeonStats[1])
        drawCountRow(16187215, "Deaths:", DungeonScoreCalculator.deaths)
        drawCountRow(16187215, "Incomplete Puzzles:", DungeonScoreCalculator.lastIncompletePuzzles)
        drawCountRow(14429416, "Milestone:", MiscFeatures.dungeonStats[7])
    }

    override fun renderPreview() {
        currentRow = 0
        drawTwoColorRow(1572701, 16713728, "Real Time:", "0")
        drawTwoColorRow(1572701, 16713728, "Ingame Time:", "0")
        drawRow(9145227, "Wither Doors:", "7")
        drawRow(16187215, "Deaths:", "0")
        drawRow(16187215, "Incomplete Puzzles:", "0")
        drawRow(14429416, "Milestone:", "9")
    }

    private fun chestColor(chest: String) = when {
        chest.contains("Wood") -> 16556820
        chest.contains("Emerald") -> 2939666
        chest.contains("Diamond") -> 2093807
        chest.contains("Gold") -> 15921698
        chest.contains("Obsidian") -> 4802890
        chest.contains("Bedrock") -> 9572553
        else -> 1572701
    }

    private fun profitColor(profit: Int) = when {
        profit in 1 until 100000 -> 16120872
        profit in 100000 until 1000000 -> 4110876
        profit >= 1000000 -> 5372451
        else -> 16713728
    }
}

/**
 * Spirit Bear Timer: on F4's Thorn room, the time until the Spirit Bear spawns after the sea
 * lantern lights up (3434 ms), red in the last second.
 *
 * Ported from OpenExtras features.dungeons.SpiritBearTimerHud.
 */
class SpiritBearTimerHud : HudElement("Spirit Bear Timer", 0.0f, 0.2f), ChatListener {
    init {
        ChatDispatcher.register(this)
    }

    override fun getHeight() = 10
    override fun getWidth() = 20
    override fun isEnabled() = OerConfig.spiritBearTimer && DungeonFeatures.currentRoomKey == "30,344"

    override fun render() {
        currentRow = 0
        if (!MiscFeatures.inDungeon || !MiscFeatures.currentFloor.contains("4")) return
        if (spiritBearSpawnTime == -1L) {
            drawRows(16776960, "Time: Unknown")
            return
        }
        val left = maxOf(3434L - (System.currentTimeMillis() - spiritBearSpawnTime), 0L)
        drawRows(if (left < 1000L) 16711680 else 65280, "Time: ${left}ms")
    }

    override fun renderPreview() {
        currentRow = 0
        drawRows(65280, "Time: 3434ms")
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!OerConfig.spiritBearTimer || DungeonFeatures.currentRoomKey != "30,344") return
        if (cleanText == "A Spirit Bear has appeared!") spiritBearSpawnTime = -1L
    }

    companion object {
        /** When the sea lantern lit up, or -1. */
        @JvmField var spiritBearSpawnTime = -1L
    }
}

/**
 * Score Approximation, in one of five layouts: rows, "skill/explore/speed/bonus" and the total,
 * secrets and the total, a paper icon and the total, or secrets needed and the total. The total
 * is red under 100, orange under 200, yellow under 270, gold under 300, then green.
 *
 * Ported from OpenExtras features.dungeons.ScoreEstimateHud.
 */
class ScoreEstimateHud : HudElement("Score Approximation", 0.5544f, 0.202f) {
    private val icon by lazy { ItemStack(Items.PAPER) }

    override fun getHeight() = 40
    override fun getWidth() = 80
    override fun isEnabled() = OerConfig.showScoreApproximation

    override fun render() {
        currentRow = 0
        if (!MiscFeatures.inDungeon) return
        val score = DungeonScoreCalculator
        val color = when {
            score.totalScore < 100 -> 16711680
            score.totalScore < 200 -> 16562691
            score.totalScore < 270 -> 16578563
            score.totalScore < 300 -> 12320512
            else -> 65280
        }
        val scoreText = score.scoreText
        when (OerConfig.scoreApproximationDisplay) {
            0 -> {
                drawCountRow(14429416, "Skill:", score.skillScore)
                drawCountRow(14429416, "Explore:", score.explorationScore)
                drawCountRow(14429416, "Speed:", score.speedScore)
                drawCountRow(14429416, "Bonus:", score.bonusScore)
                drawRow(14429416, "Total: ", scoreText)
            }
            1 -> {
                centered("${score.skillScore}§6/§a${score.explorationScore}§6/§3${score.speedScore}§6/§d${score.bonusScore}", 30, 5, 251900)
                centered(scoreText, 30, 15, color)
            }
            2 -> {
                centered(score.secretsText, 25, 5, 251900)
                centered(scoreText, 25, 15, color)
            }
            3 -> {
                renderItemStack(icon)
                drawStyledString(scoreText, 20, mc.font.lineHeight / 2, color)
            }
            4 -> {
                centered(score.secretsNeededText, 25, 5, 251900)
                centered(scoreText, 25, 15, color)
            }
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawCountRow(14429416, "Skill:", 28)
        drawCountRow(14429416, "Explore:", 71)
        drawCountRow(14429416, "Speed:", 100)
        drawCountRow(14429416, "Bonus:", 4)
        drawCountRow(14429416, "Total: ~", 203)
    }
}

/**
 * Cata EXP Tracker: catacombs xp and runs, per hour.
 *
 * Ported from OpenExtras features.dungeons.RunRatesHud.
 */
class RunRatesHud : HudElement("Cata EXP Tracker", 0.1f, 0.1f) {
    override fun getHeight() = 60
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.cataExpTracker

    override fun render() {
        currentRow = 0
        drawRows(16777215, *DungeonFeatures.CATA_XP_RATE_TRACKER.displayText.split("\n").toTypedArray())
        drawRows(16777215, *DungeonFeatures.RUN_RATE_TRACKER.displayText.split("\n").toTypedArray())
    }

    override fun renderPreview() = render()
}

/**
 * Wither Door Counter: a wither skull and the wither doors opened this run.
 *
 * Ported from OpenExtras features.dungeons.WitherDoorCounterHud.
 */
class WitherDoorCounterHud : HudElement("Wither Door Counter", 0.8f, 0.2f) {
    private val icon by lazy { ItemStack(Items.WITHER_SKELETON_SKULL) }

    override fun getHeight() = 20
    override fun getWidth() = 40
    override fun isEnabled() = OerConfig.showWitherDoors

    override fun render() {
        if (!MiscFeatures.inDungeon) return
        currentRow = 0
        renderItemStack(icon)
        drawStyledString("§a" + DungeonFeatures.witherDoorsOpened, 20, mc.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()
}
