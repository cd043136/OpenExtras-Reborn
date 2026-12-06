package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.common.util.BossBar
import dev.cd.openextras_reborn.common.util.InventoryChangeTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import net.minecraft.client.Minecraft

/**
 * The Dwarven Mines event going on (from the sidebar and the boss bar), its time left, the
 * player's raffle tickets, Tasty Mithril or goblin kills, and when the next event starts, for the
 * mining HUD.
 *
 * Ported from OpenExtras common.data.MiningEventsTracker (with GoblinRaidState and
 * RaffleGourmandState).
 */
class MiningEventsTracker : ChatListener {
    var eventActive = false
        private set
    var currentEvent: MiningEvent? = null
        private set
    private var lastBossBarHealth = 0
    private var eventEndTime = 0L
    private var nextEventTime = 0L
    private var lastEvent = MiningEvent.NONE

    private var goblinTimeLeft = 0
    private var goblinKills = 0
    private var raffleTimeLeft = 0
    private var raffleScoreboardCount = 0
    private var raffleInventoryCount = 0

    init {
        ChatDispatcher.register(this)
    }

    fun reset() {
        eventEndTime = 0L
        nextEventTime = 0L
        currentEvent = MiningEvent.NONE
        BossBar.name = ""
        eventActive = false
    }

    fun update() {
        if (!inMiningArea) return
        val player = Minecraft.getInstance().player ?: return
        val now = System.currentTimeMillis()
        eventActive = true
        var noEventLine = true
        val lines = ScoreboardUtils.scoreboardLines
        for (i in lines.indices.reversed()) {
            val text = lines[i]
            if (text.contains("Event:")) {
                noEventLine = false
                when {
                    text.contains("GOBLIN") -> currentEvent = MiningEvent.GOBLIN
                    text.contains("Raffle") -> currentEvent = MiningEvent.RAFFLE
                    text.contains("GOURMAND") -> currentEvent = MiningEvent.GOURMAND
                }
            }
            if (currentEvent == MiningEvent.RAFFLE) {
                if (text.contains("Tickets:")) {
                    text.split(": ")[1].split("\\(".toRegex())[0].trim().toIntOrNull()?.let { raffleScoreboardCount = it }
                }
            } else if (currentEvent == MiningEvent.GOBLIN && text.contains("Your kills:")) {
                text.split("kills:")[1].trim().toIntOrNull()?.let { goblinKills = it }
            }
        }
        eventActive = !noEventLine
        if (!parseBossBar() && !eventActive) currentEvent = MiningEvent.NONE
        endTimedEventIfOver()
        if (!eventActive) {
            lastEvent = MiningEvent.NONE
            return
        }
        lastBossBarHealth = ((eventEndTime - System.currentTimeMillis()) / 1000L).toInt()
        endTimedEventIfOver()
        if (currentEvent!! != lastEvent) {
            ChatUtils.sendInfo("New Event Registered! $currentEvent")
            lastEvent = currentEvent!!
            if (currentEvent == MiningEvent.RAFFLE || currentEvent == MiningEvent.GOURMAND) raffleScoreboardCount = 0
        }
        val inventory = player.inventory.nonEquipmentItems
        if (currentEvent == MiningEvent.RAFFLE) {
            raffleInventoryCount = inventory.filter { !it.isEmpty && it.hoverName.legacyText.contains("Raffle Ticket") }.sumOf { it.count }
        }
        if (currentEvent != MiningEvent.GOURMAND) return
        raffleInventoryCount = inventory.filter { !it.isEmpty && it.hoverName.legacyText.contains("Tasty Mithril") }.sumOf { it.count }
        val eaten = InventoryChangeTracker.changes.values().firstOrNull { it.itemName.contains("Tasty Mithril") && it.amount < 0 }
        if (eaten != null) {
            raffleScoreboardCount += -eaten.amount
            InventoryChangeTracker.clearChanges()
        }
    }

    /** A Powder, Wind or Better Together event over a second ago is over. */
    private fun endTimedEventIfOver() {
        if (lastBossBarHealth >= -1) return
        if (currentEvent == MiningEvent.POWDER || currentEvent == MiningEvent.WIND || currentEvent == MiningEvent.BETTER_TOGETHER) {
            lastBossBarHealth = 0
            eventActive = false
        }
    }

    fun getDisplayText(): String {
        val builder = StringBuilder()
        if (OerConfig.useCommissionIcons) {
            val icon = "§d[§a ❀ §d]§r "
            if (!eventActive) {
                builder.append(icon).append("§a§lNone!\n")
                builder.append(icon).append("§3Next: ").append(nextEventText())
                return builder.toString()
            }
            when (currentEvent) {
                MiningEvent.POWDER -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lPowder\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth))
                }
                MiningEvent.GOBLIN -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lGoblin Raid\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(goblinTimeLeft)).append("\n")
                    builder.append(icon).append("§cKills: §3").append(goblinKills)
                }
                MiningEvent.RAFFLE -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lRaffle\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(raffleTimeLeft)).append("\n")
                    builder.append(icon).append("§cRaffle Tickets: §3").append(raffleInventoryCount + raffleScoreboardCount)
                }
                MiningEvent.GOURMAND -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lGourmand\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(raffleTimeLeft)).append("\n")
                    builder.append(icon).append("§cTasty Mithril: §3").append(raffleInventoryCount + raffleScoreboardCount)
                }
                MiningEvent.BETTER_TOGETHER -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lBetter Together\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth)).append("\n")
                }
                MiningEvent.WIND -> {
                    builder.append(icon).append("§a§lCurrent Event: §d§lGone With The Wind\n")
                    builder.append(icon).append("§aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth)).append("\n")
                }
                MiningEvent.NONE -> {
                    builder.append(icon).append("§a§lNone!\n")
                    builder.append(icon).append("§3Next: ").append(nextEventText())
                }
                else -> {}
            }
            return builder.toString()
        }
        if (!eventActive) {
            builder.append("§a§lNo Event Active!\n")
            builder.append(" §3Next: ").append(nextEventText())
            return builder.toString()
        }
        when (currentEvent) {
            MiningEvent.POWDER -> {
                builder.append("§a§lCurrent Event: §d§lPowder\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth))
            }
            MiningEvent.GOBLIN -> {
                builder.append("§a§lCurrent Event: §d§lGoblin Raid\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(goblinTimeLeft)).append("\n")
                builder.append(" §cKills: §3").append(goblinKills)
            }
            MiningEvent.RAFFLE -> {
                builder.append("§a§lCurrent Event: §d§lRaffle\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(raffleTimeLeft)).append("\n")
                builder.append(" §cRaffle Tickets: §3").append(raffleInventoryCount + raffleScoreboardCount)
            }
            MiningEvent.GOURMAND -> {
                builder.append("§a§lCurrent Event: §d§lGourmand\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(raffleTimeLeft)).append("\n")
                builder.append(" §cTasty Mithril: §3").append(raffleInventoryCount + raffleScoreboardCount)
            }
            MiningEvent.WIND -> {
                builder.append("§a§lCurrent Event: §d§lGone With The Wind\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth))
            }
            MiningEvent.BETTER_TOGETHER -> {
                builder.append("§a§lCurrent Event: §d§lBetter Together\n")
                builder.append(" §aTime Left: §3").append(Utils.formatNumber(lastBossBarHealth))
            }
            MiningEvent.NONE -> {
                builder.append("§a§lNo Event Active!\n")
                builder.append(" §3Next: ").append(nextEventText())
            }
            else -> {}
        }
        return builder.toString()
    }

    /**
     * Reads the event from the boss bar: passive events (Powder, Better Together, Gone With The
     * Wind) set their end time; Raffle, Goblin Raid and Mithril Gourmand their time left. Each
     * sets when the next event is due. True while an event is known to run.
     */
    private fun parseBossBar(): Boolean {
        val now = System.currentTimeMillis()
        val bossName = BossBar.name
        if (!bossName.contains("EVENT") || !bossName.contains(":")) {
            if (now < eventEndTime - 1000L) {
                eventActive = true
                return true
            }
            return false
        }
        if (bossName.contains("PASSIVE")) {
            val event = when {
                bossName.contains("POWDER") -> MiningEvent.POWDER
                bossName.contains("BETTER") -> MiningEvent.BETTER_TOGETHER
                bossName.contains("GONE WITH THE WIND") -> MiningEvent.WIND
                else -> return false
            }
            currentEvent = event
            eventActive = true
            try {
                lastBossBarHealth = minutesSeconds(Utils.stripFormatting(bossName).split("RUNNING FOR")[1])
                if (lastBossBarHealth < 2) {
                    lastBossBarHealth = 0
                    eventActive = false
                    currentEvent = MiningEvent.NONE
                    // Powder stops here; the other two still answer by the bar.
                    if (event == MiningEvent.POWDER) return true
                } else {
                    if (BossBar.shown) eventEndTime = now + lastBossBarHealth * 1000L
                    // Only Powder adds the gap to the next event.
                    nextEventTime = now + lastBossBarHealth * 1000L + if (event == MiningEvent.POWDER) 270000L else 0L
                    if (event == MiningEvent.POWDER) return true
                }
                return BossBar.shown
            } catch (_: IndexOutOfBoundsException) {
                return false
            } catch (_: NumberFormatException) {
                return false
            }
        }
        if (!eventActive) return false
        try {
            when {
                bossName.contains("RAFFLE") -> {
                    raffleTimeLeft = minutesSeconds(Utils.stripFormatting(bossName).split("for")[1])
                    nextEventTime = now + raffleTimeLeft * 1000L + 990000L
                    if (OerConfig.raffleTimeWarning && raffleTimeLeft < 16) HudManager.showTitle("§c$raffleTimeLeft §aseconds left!", 2)
                }
                bossName.contains("GOBLIN") -> {
                    goblinTimeLeft = minutesSeconds(Utils.stripFormatting(bossName).split("for")[1])
                    nextEventTime = now + goblinTimeLeft * 1000L + 870000L
                }
                bossName.contains("MITHRIL GOURMAND") -> {
                    raffleTimeLeft = minutesSeconds(Utils.stripFormatting(bossName).split("for")[1])
                    nextEventTime = now + raffleTimeLeft * 1000L + 870000L
                    if (OerConfig.gourmandTimeWarning && raffleTimeLeft < 16) HudManager.showTitle("§c$raffleTimeLeft §aseconds left!", 2)
                }
                else -> return false
            }
            return true
        } catch (_: IndexOutOfBoundsException) {
            return false
        } catch (_: NumberFormatException) {
            return false
        }
    }

    private fun minutesSeconds(text: String): Int {
        val parts = text.trim().split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    /** Seconds to the next event, "Soon!" once due, "Unknown!" before any; warns 30 s ahead. */
    private fun nextEventText(): String {
        if (nextEventTime == 0L) return "§6Unknown!"
        val now = System.currentTimeMillis()
        if (now > nextEventTime) return "§aSoon!"
        if (OerConfig.notifyEvents && nextEventTime - now < 30000L && nextEventTime - now > 29000L) {
            HudManager.showWarningTitle("Event Soon", 3)
        }
        return "§6" + Utils.formatNumber(((nextEventTime - now) / 1000L).toInt())
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon || !cleanText.contains("MITHRIL GOURMAND ENDED!")) return
        raffleTimeLeft = 0
        currentEvent = MiningEvent.NONE
        eventActive = false
    }

    private val inMiningArea: Boolean
        get() = WaypointFeatures.inMiningArea
}
