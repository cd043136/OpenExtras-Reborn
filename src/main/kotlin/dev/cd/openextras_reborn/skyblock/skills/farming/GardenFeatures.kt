package dev.cd.openextras_reborn.skyblock.skills.farming

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter
import net.minecraft.world.item.ItemStack
import java.util.regex.Pattern

/**
 * The Garden: visitors from the tab list (with a warning when the queue is full), the composter
 * running empty, infested plots in Configure Plots, and the sprayonator timers.
 *
 * Ported from OpenExtras skyblock.skills.farming.GardenFeatures.
 */
object GardenFeatures : SlowTickListener {
    private val VISITORS_PATTERN = Pattern.compile("Visitors: \\((?<time>[\\w\\s!]+)\\)")

    var visitors: List<String> = ArrayList()
        private set
    var nextVisitorTime = "Unknown"
        private set
    private var queueFullWarned = false
    private var composterInactiveWarned = false

    fun init() {
        SlotHighlighter.addBackgroundHighlighter(::infestedPlotColor)
        VisitorsHud()
        SprayonatorHud()
        TickDispatcher.register(this)
    }

    /** The tab list lines after "Visitors: (time)" up to the next section, "Next Visitor" first. */
    fun readVisitors() {
        try {
            var inVisitors = false
            val lines = ArrayList<String>()
            for (formatted in ScoreboardUtils.tabListLines) {
                val line = Utils.stripFormatting(formatted)
                val matcher = VISITORS_PATTERN.matcher(line)
                if (matcher.find()) {
                    nextVisitorTime = matcher.group("time")
                    inVisitors = true
                } else if (inVisitors) {
                    if (line.isEmpty() || line.contains("Account") || line.contains("Info")) break
                    if (line.contains("Next Visitor")) {
                        lines.add(0, formatted)
                        if (line.contains("Queue Full!")) {
                            if (!queueFullWarned && OerConfig.visitorWarning) {
                                queueFullWarned = true
                                HudManager.showWarningTitle("Max Visitors!", 2)
                                ChatUtils.sendInfo("Garden maxed out on villagers!")
                            }
                        } else {
                            queueFullWarned = false
                        }
                        break
                    }
                    lines.add(formatted)
                }
            }
            if (lines.isNotEmpty()) visitors = lines
        } catch (_: Exception) {
        }
    }

    override fun onTick() {
        if (LocationTracker.currentIsland != SkyblockIsland.GARDEN || !OerConfig.composterWarning) return
        for (formatted in ScoreboardUtils.tabListLines) {
            val line = Utils.stripFormatting(formatted)
            if (!line.contains("Time Left:")) continue
            if (line.contains("INACTIVE")) {
                if (!composterInactiveWarned) {
                    composterInactiveWarned = true
                    HudManager.showWarningTitle("Composter Empty!", 2)
                    ChatUtils.sendInfo("Composter empty!")
                }
            } else {
                composterInactiveWarned = false
            }
        }
    }

    /** Plots with pests (the ൠ mark in their lore) in Configure Plots. */
    private fun infestedPlotColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.highlightInfectedPlots || !chestName.contains("Configure Plots")) return 0
        return if (Utils.getLore(stack).any { it.contains("ൠ") }) ColorUtils.rgbaToInt(0, 255, 0, 100) else 0
    }
}

/**
 * The Garden's visitors and the time to the next one.
 *
 * Ported from OpenExtras skyblock.skills.farming.VisitorsHud.
 */
internal class VisitorsHud : HudElement("Garden Display", 0.1f, 0.3f), SlowTickListener {
    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 60
    override fun getWidth() = 90
    override fun isEnabled() = OerConfig.visitorList
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.GARDEN

    override fun render() {
        currentRow = 0
        if (GardenFeatures.visitors.isEmpty()) return
        drawRow(16777215, "§b§lVisitors: (" + GardenFeatures.nextVisitorTime + ")", "")
        for (visitor in GardenFeatures.visitors) drawStyledString(visitor, 0, currentRow++ * 10, 16777215)
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16777215, "§b§lVisitors (3)", "")
        drawStyledString("§cSpaceman", 0, 10, 16777215)
        drawStyledString("§6Jerry", 0, 20, 16777215)
        drawStyledString("§6Sirius", 0, 30, 16777215)
    }

    override fun onTick() {
        if (shouldRenderHere()) GardenFeatures.readVisitors()
    }
}

/**
 * Plots sprayed in the last 30 minutes, and for a minute after, expired ones.
 *
 * Ported from OpenExtras skyblock.skills.farming.SprayonatorHud.
 */
internal class SprayonatorHud : HudElement("Sprayonator Display", 0.1f, 0.3f), ChatListener, SlowTickListener {
    private val sprayTimes = LongArray(25) { -1L }
    private val sprayTimers = Array(25) { "" }

    init {
        ChatDispatcher.register(this)
        TickDispatcher.register(this)
    }

    override fun getHeight() = 60
    override fun getWidth() = 90
    override fun isEnabled() = OerConfig.sprayonatorTimer
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.GARDEN

    override fun render() {
        currentRow = 0
        val now = System.currentTimeMillis()
        drawRow(16777215, "§bSprayonator", "")
        for (plot in 1 until 25) {
            val end = sprayTimes[plot]
            if (end == -1L) continue
            if (now < end) {
                drawRow(52992, "Plot " + plot + " - §b" + sprayTimers[plot], "")
            } else if (now < end + 60000L) {
                drawRow(52992, "Plot $plot - §cExpired", "")
            }
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16777215, "§bSprayonator", "")
        drawRow(52992, "Plot 4 - §cExpired", "")
        drawRow(52992, "Plot 5 - §324m", "")
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        val matcher = SPRAY_PATTERN.matcher(cleanText)
        if (!matcher.find()) return
        val plot = matcher.group("number").toInt()
        if (plot in 1..24) sprayTimes[plot] = System.currentTimeMillis() + 1800000L
    }

    override fun onTick() {
        val now = System.currentTimeMillis()
        for (plot in 1 until 25) {
            if (sprayTimes[plot] != -1L && now <= sprayTimes[plot]) sprayTimers[plot] = formatDurationSeconds((sprayTimes[plot] - now) / 1000L)
        }
    }

    private companion object {
        val SPRAY_PATTERN: Pattern = Pattern.compile("SPRAYONATOR! You sprayed Plot - (?<number>\\d+) with .*!")
    }
}
