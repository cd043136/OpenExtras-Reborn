package dev.cd.openextras_reborn.skyblock.skills.farming

import dev.cd.openextras_reborn.common.tracker.HoppityTracker
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import java.util.regex.Pattern

/**
 * Hoppity's rabbits from chat: new and duplicate rabbits, the rarity counts, the meal eggs
 * collected, and the season's counts starting over with each Skyblock year.
 *
 * Ported from OpenExtras skyblock.skills.farming.ChocolateFactoryHelper.
 */
object ChocolateFactoryHelper : TickListener, ChatListener {
    private const val YEAR_ZERO_MS = 1713837300000L
    private const val YEAR_MS = 446400000L
    private val CHOCOLATE_PATTERN = Pattern.compile("\\+?(?<count>[\\d,.]+) Chocolate")
    private val CPS_PATTERN = Pattern.compile("\\+(?<cps>[\\d,.]+)x per second")

    /**
     * Collection counts `/counter choco import` zeroes and `confirm` hands to [HoppityTracker]
     * (the arrays themselves, so a later import zeroes the tracker's too). Nothing counts into
     * them: the Hoppity's Collection reader was switched off in OpenExtras.
     */
    val totalUnique = LongArray(6)
    val totalCount = LongArray(6)

    fun init() {
        TickDispatcher.register(this)
        ChatDispatcher.register(this)
        EggHuntHud()
    }

    override fun onTick() {
        val now = System.currentTimeMillis()
        if ((HoppityTracker.lastRabbitFoundTime - YEAR_ZERO_MS) / YEAR_MS != (now - YEAR_ZERO_MS) / YEAR_MS) HoppityTracker.resetSeason()
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        if (cleanText == "There are no hidden Chocolate Rabbit Eggs nearby! Try again later!" || cleanText == "This only works during Hoppity's Hunt!") {
            HoppityTracker.lastBreakfast = System.currentTimeMillis()
            HoppityTracker.lastLunch = System.currentTimeMillis()
            HoppityTracker.lastDinner = System.currentTimeMillis()
            DataFileManager.save(HoppityTracker)
        }
        if (cleanText.contains("NEW RABBIT!")) {
            // A count with a comma or point throws, as in OpenExtras, and skips the rest.
            val chocolate = CHOCOLATE_PATTERN.matcher(cleanText)
            if (chocolate.find() && chocolate.group("count").isNotEmpty()) HoppityTracker.basePerSecond += chocolate.group("count").toInt()
            val cps = CPS_PATTERN.matcher(cleanText)
            if (cps.find()) HoppityTracker.multiplier += cps.group("cps").toDouble()
            if (cleanText.contains("Einstein")) HoppityTracker.einsteinAcquired = 1
            HoppityTracker.onNewRabbit()
        }
        if (cleanText.contains("DUPLICATE RABBIT!")) {
            val chocolate = CHOCOLATE_PATTERN.matcher(cleanText)
            if (chocolate.find()) HoppityTracker.chocolate += chocolate.group("count").replace(",", "").toLong()
            HoppityTracker.onDuplicateRabbit()
        }
        if (cleanText.contains("HOPPITY'S HUNT")) HoppityTracker.onRabbitFound(cleanText)
    }
}

/**
 * Hoppity's rabbits found, all time and this season, per rarity: unique of the total and the
 * duplicates (or the total with Display Total Eggs), and rabbits since the last new one.
 *
 * Ported from OpenExtras skyblock.skills.farming.EggHuntHud.
 */
internal class EggHuntHud : HudElement("Egg Hunt Display", 0.15f, 0.45f) {
    override fun getHeight(): Int = when (OerConfig.eggCounterDisplay) {
        1, 2 -> 70
        3 -> 150
        else -> 0
    }

    override fun getWidth() = 160
    override fun isEnabled() = OerConfig.eggCounterDisplay != 0

    override fun render() {
        currentRow = 0
        val mode = OerConfig.eggCounterDisplay
        if (mode == 1 || mode == 3) {
            drawRow(1306086, "All Time Eggs", NUMBER_FORMAT.format(HoppityTracker.totalCount.sum()))
            for (i in HoppityTracker.RARITY_NAMES.indices) {
                val count = HoppityTracker.totalCount[i]
                val unique = HoppityTracker.totalUnique[i]
                val extra = if (OerConfig.displayTotalEggs) count.toString() else "+" + (count - unique)
                drawRow(HoppityTracker.RARITY_RGB[i], HoppityTracker.RARITY_NAMES[i], unique.toString() + "§8/§r" + HoppityTracker.UNIQUE_RABBITS_PER_RARITY[i] + " [" + extra + "]")
            }
        }
        if (mode == 2 || mode == 3) {
            drawRow(1306086, "Season Eggs", NUMBER_FORMAT.format(HoppityTracker.seasonCount.sum()))
            for (i in HoppityTracker.RARITY_NAMES.indices) {
                val count = HoppityTracker.seasonCount[i]
                val unique = HoppityTracker.seasonUnique[i]
                val extra = if (OerConfig.displayTotalEggs) count.toString() else "+" + (count - unique)
                drawRow(HoppityTracker.RARITY_RGB[i], HoppityTracker.RARITY_NAMES[i], "$unique [$extra]")
            }
        }
        if (mode != 0) drawRow(4431592, "Last Unique", HoppityTracker.rabbitsSinceUnique.toString())
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(1306086, "All Time Eggs", NUMBER_FORMAT.format(395L))
        for (i in HoppityTracker.RARITY_NAMES.indices) {
            val total = HoppityTracker.UNIQUE_RABBITS_PER_RARITY[i]
            drawRow(HoppityTracker.RARITY_RGB[i], HoppityTracker.RARITY_NAMES[i], "$total§8/§r$total [$total]")
        }
    }
}
