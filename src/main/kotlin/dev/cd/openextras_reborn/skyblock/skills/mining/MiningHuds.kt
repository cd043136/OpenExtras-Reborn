package dev.cd.openextras_reborn.skyblock.skills.mining

import dev.cd.openextras_reborn.common.data.CompactToolCounter
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.render.MapArt
import dev.cd.openextras_reborn.common.tracker.GhostTracker
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.service.MiningData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.awt.Color
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.sqrt

/** Draws [labels] centred on their points, [scale] times the font's size. */
private fun drawMapLabels(labels: List<MapArt.Label>, scale: Float) {
    val g = HudManager.graphics
    for (label in labels) {
        g.pose().pushMatrix()
        g.pose().translate(label.x.toFloat(), label.y.toFloat())
        g.pose().scale(scale, scale)
        LegacyGui.drawCenteredString(g, label.text, 0, -4, 0xFFFFFF)
        g.pose().popMatrix()
    }
}

/**
 * The Crystal Hollows map with the player as a green map arrow facing their way.
 *
 * Ported from OpenExtras skyblock.skills.mining.HollowsMapHud.
 */
internal class HollowsMapHud : HudElement("Hollows Map", 0.0f, 0.3f, 0.4f) {
    override fun getHeight() = 512
    override fun getWidth() = 512
    override fun isMovable() = false
    override fun isEnabled() = OerConfig.showHollowsMap
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRYSTAL_HOLLOWS

    override fun render() {
        val player = mc.player ?: return
        val g = HudManager.graphics
        LegacyGui.drawModalRectWithCustomSizedTexture(g, GeneratedTextures.crystalMap(), 0, 0, 0f, 0f, 512, 512, 512, 512)
        drawMapLabels(MapArt.CRYSTAL_LABELS, 2.5f)
        val x = (max(0.0, player.x - 202.0) * 1024.0 / 1240.0).toInt()
        val y = (max(0.0, player.z - 202.0) * 1024.0 / 1240.0).toInt()
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(16.0f, 16.0f)
        pose.rotate(Math.toRadians(Mth.wrapDegrees(player.yRot).toDouble()).toFloat())
        pose.translate(-0.125f, 0.125f)
        // Upside down, as maps draw their icons.
        g.blit(PLAYER_ICON, -1, -1, 1, 1, 0f, 1f, 1f, 0f)
        pose.popMatrix()
    }

    override fun renderPreview() = render()

    private companion object {
        /** 1.8.9's map icon 1 (the green arrow), now its own texture. */
        val PLAYER_ICON: Identifier = Identifier.withDefaultNamespace("textures/map/decorations/frame.png")
    }
}

/**
 * The Dwarven Mines map with the player as a red square.
 *
 * Ported from OpenExtras skyblock.skills.mining.DwarvenMapHud.
 */
internal class DwarvenMapHud : HudElement("Dwarven Map", 0.0f, 0.1f) {
    override fun getHeight() = 753
    override fun getWidth() = 481
    override fun isMovable() = false
    override fun isEnabled() = OerConfig.showMineMap && LocationTracker.areaName.contains("Dwarven")

    override fun render() {
        val player = mc.player ?: return
        val g = HudManager.graphics
        LegacyGui.drawModalRectWithCustomSizedTexture(
            g, GeneratedTextures.dwarvenMap(), 0, 0, 0f, 0f, MapArt.DWARVEN_WIDTH, MapArt.DWARVEN_HEIGHT, MapArt.DWARVEN_WIDTH, MapArt.DWARVEN_HEIGHT,
        )
        drawMapLabels(MapArt.DWARVEN_LABELS, 1.0f)
        val x = (max(0.0, player.x + 200.0) * 460.0 / 400.0).toInt()
        val y = (max(0.0, player.z + 134.0) * 480.0 / 334.0).toInt()
        LegacyGui.drawRect(g, x - 4, y - 4, x + 4, y + 4, Color.red.rgb)
    }

    override fun renderPreview() = render()
}

/**
 * Time left on the Crystal Hollows pass.
 *
 * Ported from OpenExtras skyblock.skills.mining.MiningPassHud.
 */
internal class MiningPassHud : HudElement("Hollow Pass Timer", 0.4f, 0.4f), TickListener {
    private var timerText = ""

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 18
    override fun getWidth() = 60
    override fun isEnabled() = OerConfig.showMiningPassDuration

    override fun render() {
        if (timerText.isEmpty()) return
        currentRow = 0
        renderItemStack(ICON)
        drawStyledString(timerText, 20, mc.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()

    override fun onTick() {
        timerText = formatCooldown(OerConfig.miningPass, 18000L)
        if (timerText.contains("Ready!")) timerText = "§cExpired!"
    }

    private companion object {
        val ICON by lazy { ItemStack(Items.PUMPKIN_PIE) }
    }
}

/**
 * The metal detector solver's state in the Mines of Divan.
 *
 * Ported from OpenExtras skyblock.skills.mining.MetalDetectorHud.
 */
internal class MetalDetectorHud : HudElement("Metal Detector Solver", 0.9f, 0.7f) {
    override fun getHeight() = 60
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.metalDetectorLocator

    override fun render() {
        if (!LocationTracker.subLocation.contains("Mines of Divan")) return
        val player = mc.player ?: return
        renderPreview()
        val solved = MiningFeatures.metalDetectorSolvedPos
        if (solved != null) {
            val dx = solved.x - player.x
            val dy = solved.y - player.y
            val dz = solved.z - player.z
            drawRow(65280, "Predicted Distance", Utils.truncate(sqrt(dx * dx + dy * dy + dz * dz).toString(), 5) + "m")
        } else {
            val now = System.currentTimeMillis()
            if (now - MiningFeatures.lastMoveTime < 2000L && now - MiningFeatures.lastMetalDetectorSolveTime > 1000L) {
                drawRow(16711680, "Stand Still", "")
            }
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawCountRow(16711680, "Possible Blocks", MiningFeatures.metalDetectorCandidates.size)
        drawRow(65280, "Pinged Distance", MiningFeatures.metalDetectorPingedDistance.toString() + "m")
    }
}

/**
 * Mithril, Gemstone and Glacite powder gained and per hour, from the tab list's totals.
 *
 * Ported from OpenExtras skyblock.skills.mining.PowderTrackerHud.
 */
internal class PowderTrackerHud : HudElement("Powder Tracker", 0.4f, 0.5f), TickListener {
    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 90
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.powderTrackerDisplay
    override fun isVisibleOnIsland(island: SkyblockIsland) = island in MINING_ISLANDS

    override fun render() {
        currentRow = 0
        drawRows(16777215, *MiningFeatures.mithrilTracker.displayText.split("\n").toTypedArray())
        drawRows(16777215, *MiningFeatures.gemstoneTracker.displayText.split("\n").toTypedArray())
        drawRows(16777215, *MiningFeatures.glaciteTracker.displayText.split("\n").toTypedArray())
    }

    override fun renderPreview() = render()

    override fun onTick() {
        if (LocationTracker.currentIsland !in MINING_ISLANDS) return
        for (line in ScoreboardUtils.tabListLines) {
            val (pattern, tracker) = when {
                line.contains("Mithril") -> MITHRIL_PATTERN to MiningFeatures.mithrilTracker
                line.contains("Gemstone") -> GEMSTONE_PATTERN to MiningFeatures.gemstoneTracker
                line.contains("Glacite") -> GLACITE_PATTERN to MiningFeatures.glaciteTracker
                else -> continue
            }
            val matcher = pattern.matcher(Utils.stripFormatting(line))
            if (matcher.find()) {
                try {
                    tracker.updateTotal(matcher.group("powder").replace(",", "").toInt().toDouble())
                } catch (_: Exception) {
                }
            }
        }
    }

    private companion object {
        val MINING_ISLANDS = setOf(SkyblockIsland.CRYSTAL_HOLLOWS, SkyblockIsland.DWARVEN_MINES, SkyblockIsland.MINESHAFT)
        val MITHRIL_PATTERN: Pattern = Pattern.compile("Mithril: (?<powder>[\\d,]+)")
        val GEMSTONE_PATTERN: Pattern = Pattern.compile("Gemstone: (?<powder>[\\d,]+)")
        val GLACITE_PATTERN: Pattern = Pattern.compile("Glacite: (?<powder>[\\d,]+)")
    }
}

/**
 * The Professor Robot's components still to bring, in the Lost Precursor City.
 *
 * Ported from OpenExtras skyblock.skills.mining.PrecursorPartsHud.
 */
internal class PrecursorPartsHud : HudElement("Precursor Part Display", 0.8f, 0.4f) {
    override fun getHeight() = OerConfig.precursorComponents.size * 10
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.showAutomatonParts
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRYSTAL_HOLLOWS

    override fun render() {
        if (LocationTracker.subLocation != "Lost Precursor City") return
        drawParts(OerConfig.precursorComponents)
    }

    override fun renderPreview() = drawParts(MiningFeatures.PRECURSOR_PARTS)

    private fun drawParts(parts: List<String>) {
        currentRow = 0
        for (part in parts) drawStyledString(part, 0, currentRow++ * 10, 4386037)
    }
}

/**
 * The newest treasure chest loot, up to the line limit.
 *
 * Ported from OpenExtras skyblock.skills.mining.TreasureLootHud.
 */
internal class TreasureLootHud : HudElement("Treasure Loot Display", 0.3f, 0.1f) {
    override fun getHeight() = OerConfig.treasureLineLimit * 10
    override fun getWidth() = 80
    override fun isEnabled() = OerConfig.treasureLootDisplay

    override fun render() {
        if (LocationTracker.areaName != "Crystal Hollows") return
        currentRow = 0
        val loot = MiningFeatures.treasureLoot
        var shown = 0
        for (i in loot.indices.reversed()) {
            drawRow(16711680, loot[i], "")
            if (++shown >= OerConfig.treasureLineLimit) break
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16711680, "§a1,358 Mithril Powder", "")
        drawRow(16711680, "§6720 Gemstone Powder", "")
        drawRow(16711680, "§aJungle Heart", "")
    }
}

/**
 * Ghost kills and drops in the Dwarven Mines.
 *
 * Ported from OpenExtras skyblock.skills.mining.GhostLootHud.
 */
internal class GhostLootHud : HudElement("Ghost Loot", 0.3f, 0.1f), ChatListener {
    init {
        ChatDispatcher.register(this)
    }

    override fun getHeight() = 50
    override fun getWidth() = mc.font.width("Approx Kills: 30,000")
    override fun isEnabled() = OerConfig.showGhostCounter
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.DWARVEN_MINES

    override fun render() {
        currentRow = 0
        drawCountRow(15452468, "Approx Kills:", GhostTracker.kills)
        drawCountRow(3463403, "Sorrows:", GhostTracker.sorrows)
        drawCountRow(13105148, "Voltas:", GhostTracker.voltas)
        drawCountRow(9172916, "Plasmas:", GhostTracker.plasmas)
        drawCountRow(16418911, "Coin Drops:", GhostTracker.bagsOfCash)
    }

    override fun renderPreview() = render()

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        if (cleanText.contains("The ghost's death materialized 1,000,000 coins from the mists!")) GhostTracker.addDrop(3)
        if (cleanText.startsWith("RARE DROP!")) {
            when {
                cleanText.contains("Sorrow") -> GhostTracker.addDrop(0)
                cleanText.contains("Volta") -> GhostTracker.addDrop(1)
                cleanText.contains("Plasma") -> GhostTracker.addDrop(2)
            }
        }
    }
}

/**
 * Compact counter, forge timers, commissions, the mining tracker, mining events, Puzzler and Star
 * Cult timers and drill fuel, either with icons or under headings.
 *
 * Ported from OpenExtras skyblock.skills.mining.MiningUtilitiesHud.
 */
internal class MiningUtilitiesHud : HudElement("Mining Utilities", 0.3f, 0.6f), TickListener {
    private var heldItem: ItemStack = ItemStack.EMPTY
    private var height = 0

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = height
    override fun getWidth() = 185

    override fun isEnabled() = OerConfig.showCompactFeatures || OerConfig.showForgeTimer || OerConfig.showCommissionsTracker ||
        OerConfig.showMiningTracker || OerConfig.puzzlerTimer || OerConfig.showStarCultTimer || OerConfig.showEventsDisplay

    override fun render() {
        currentRow = 0
        if (OerConfig.useCommissionIcons) renderWithIcons() else renderWithHeadings()
    }

    /** The held tool's compact counter, if it has one. */
    private fun toolCounter(): CompactToolCounter? {
        if (!OerConfig.showCompactFeatures || heldItem.isEmpty) return null
        val uuid = Utils.getItemUuid(heldItem)
        return if (uuid.isEmpty()) null else MiningData.toolCounters[uuid]
    }

    private fun lastProcText(): String = CompactToolCounter.procCount.let { if (it < 0) "Unknown" else it.toString() }

    /** A forge timer's time left, coloured by how long it is (red past a day). */
    private fun forgeTimeLeft(left: Long): String {
        val color = when {
            left > 86400000L -> "§c"
            left > 43200000L -> "§6"
            left > 3600000L -> "§b"
            else -> "§a"
        }
        val seconds = left / 1000L
        return color + formatDuration(seconds, seconds)
    }

    private fun renderWithIcons() {
        toolCounter()?.let { counter ->
            drawRow(14383627, "§d[§a ⚒ §d]§r Tool: ", counter.tool.hoverName.legacyText)
            drawRow(14383627, "§d[§a ⚒ §d]§r Last: ", lastProcText())
            drawCountRow(14383627, "§d[§a ⚒ §d]§r Counter: ", counter.compactBlocks)
            currentRow++
        }
        if (OerConfig.showForgeTimer && MiningData.timers.isNotEmpty()) {
            for ((end, name) in MiningData.timers) {
                val left = end - System.currentTimeMillis()
                if (left >= 0L) {
                    drawRow(14383627, "§d[§a §l☀ §d]§r $name §b: ", forgeTimeLeft(left))
                } else {
                    drawRow(14383627, "§d[§a §l☀ §d]§r $name", " §b: §a§lReady!")
                }
            }
            currentRow++
        }
        val inMiningArea = WaypointFeatures.inMiningArea
        if (OerConfig.showCommissionsTracker && inMiningArea && MiscFeatures.commissionLines.isNotEmpty()) {
            for (line in MiscFeatures.commissionLines) drawRow(16777215, "§d[§a ✓ §d]§r", line.replace("§f", "§b"))
            currentRow++
        }
        if (OerConfig.showMiningTracker && inMiningArea) {
            drawCountRow(14594936, "§d[§a ❣ §d]§r Commissions:", MiningTracker.commissions)
            drawCountRow(5849013, "§d[§a ❣ §d]§r Monoliths Found:", MiningTracker.monoliths)
            drawCountRow(3468248, "§d[§a ❣ §d]§r Treasure Chests Found:", MiningTracker.chestsFound)
            drawCountRow(2290397, "§d[§a ❣ §d]§r Treasure Chests Looted:", MiningTracker.chestsOpened)
            drawCountRow(2289783, "§d[§a ❣ §d]§r Mithril Powder from Chests:", MiningTracker.mithrilPowder)
            drawCountRow(16067293, "§d[§a ❣ §d]§r Gemstone Powder from Chests:", MiningTracker.gemstonePowder)
            currentRow++
        }
        if (OerConfig.showEventsDisplay && inMiningArea) {
            drawEvents()
            currentRow++
        }
        if (OerConfig.puzzlerTimer && MiscFeatures.puzzlerTimerText.isNotEmpty()) {
            drawRow(7921360, "§d[§a ? §d]§r ", MiscFeatures.puzzlerTimerText)
            currentRow++
        }
        if (OerConfig.showStarCultTimer && MiscFeatures.starCultTimerText.isNotEmpty()) {
            drawRow(7921360, "§d[§a ✯ §d]§r §r§5", MiscFeatures.starCultTimerText)
            currentRow++
        }
        if (OerConfig.showFuelDisplay && MiscFeatures.fuelDisplayText.isNotEmpty() && inMiningArea) {
            drawRow(16777215, "§d[§a ☢ §d]§r ", MiscFeatures.fuelDisplayText)
        }
    }

    private fun renderWithHeadings() {
        toolCounter()?.let { counter ->
            drawRow(14383627, "§a§lCompact:", "")
            drawRow(14383627, " Tool:", counter.tool.hoverName.legacyText)
            drawRow(14383627, " Last:", lastProcText())
            drawCountRow(14383627, " Counter:", counter.compactBlocks)
        }
        if (OerConfig.showForgeTimer) {
            if (MiningData.timers.isNotEmpty()) drawRow(16777215, "§3§lForge:", "")
            for ((end, name) in MiningData.timers) {
                val left = end - System.currentTimeMillis()
                drawRow(14383627, " $name §b:", if (left >= 0L) forgeTimeLeft(left) else "§a§lReady!")
            }
        }
        val inMiningArea = WaypointFeatures.inMiningArea
        if (OerConfig.showCommissionsTracker && inMiningArea && MiscFeatures.commissionLines.isNotEmpty()) {
            drawRow(16777215, "§9§lCommissions", "")
            for (line in MiscFeatures.commissionLines) drawStyledString(line.replace("§f", "§b"), 0, currentRow++ * 10, 16777215)
        }
        if (OerConfig.showMiningTracker && inMiningArea) {
            drawRow(16777215, "§d§lTracker:", "")
            drawCountRow(14594936, " Commissions:", MiningTracker.commissions)
            drawCountRow(5849013, " Monoliths Found:", MiningTracker.monoliths)
            drawCountRow(3468248, " Treasure Chests Found:", MiningTracker.chestsFound)
            drawCountRow(2290397, " Treasure Chests Looted:", MiningTracker.chestsOpened)
            drawCountRow(2289783, " Mithril Powder from Chests:", MiningTracker.mithrilPowder)
            drawCountRow(16067293, " Gemstone Powder from Chests:", MiningTracker.gemstonePowder)
        }
        if (OerConfig.showEventsDisplay && inMiningArea) drawEvents()
        if (OerConfig.puzzlerTimer && MiscFeatures.puzzlerTimerText.isNotEmpty()) {
            drawRow(7921360, "§d§lPuzzler:", MiscFeatures.puzzlerTimerText)
        }
        if (OerConfig.showStarCultTimer && MiscFeatures.starCultTimerText.isNotEmpty()) {
            drawRow(7921360, "§5§lStar Cult: §r§5", MiscFeatures.starCultTimerText)
        }
        if (OerConfig.showFuelDisplay && MiscFeatures.fuelDisplayText.isNotEmpty() && inMiningArea) {
            drawRow(16777215, "§6§lDrill Fuel:", "")
            drawRow(16777215, MiscFeatures.fuelDisplayText, "")
        }
    }

    private fun drawEvents() {
        for (line in MiningData.currentCommission.getDisplayText().split("\n")) drawRow(16777215, line, "")
    }

    override fun renderPreview() {
        currentRow = getHeight() / 20
        drawRow(16755200, "Mining Utilities", "")
    }

    /** The height follows what is shown, counted a little generously, as OpenExtras did. */
    override fun onTick() {
        heldItem = mc.player?.mainHandItem ?: ItemStack.EMPTY
        var lines = 0
        if (OerConfig.showCompactFeatures && !heldItem.isEmpty) lines += 4
        if (OerConfig.showForgeTimer && MiningData.timers.isNotEmpty()) lines += MiningData.timers.size + 1
        if (OerConfig.showCommissionsTracker && MiscFeatures.commissionLines.isNotEmpty()) lines += 1 + MiscFeatures.commissionLines.size
        if (OerConfig.showMiningTracker && WaypointFeatures.inMiningArea) lines += 5
        if (OerConfig.showEventsDisplay) lines += 5
        if (OerConfig.puzzlerTimer) lines += 2
        if (OerConfig.showStarCultTimer) lines += 2
        if (OerConfig.showFuelDisplay) lines++
        height = lineHeightsOf(lines)
    }
}
