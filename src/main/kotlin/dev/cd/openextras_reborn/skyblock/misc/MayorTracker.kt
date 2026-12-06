package dev.cd.openextras_reborn.skyblock.misc

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.service.HypixelApi
import net.minecraft.client.Minecraft

/** The mayors OpenExtras acts on. Ported from OpenExtras skyblock.misc.Mayor. */
enum class Mayor {
    PAUL,
    DIANA,
    MARINA,
    JERRY,
    ;

    private val displayName = name.lowercase().replaceFirstChar(Char::uppercaseChar)

    companion object {
        fun byName(text: String): Mayor? = entries.firstOrNull { it.displayName == text }
    }
}

/**
 * The current mayor, from Hypixel's election endpoint: fetched at start-up, on joining a world
 * more than 5 minutes after start-up, and a second after the "exclusive perks" announcement.
 * Paul's EZPZ perk sets Assume Paul Bonus.
 *
 * Ported from OpenExtras skyblock.misc.MayorTracker.
 */
object MayorTracker {
    private const val ELECTION_URL = "https://api.hypixel.net/resources/skyblock/election"

    var currentMayor: Mayor? = null
    var lastUpdated = -1L
    private var startTime = -1L
    private var lastWorldJoinTime = -1L

    fun init() {
        fetchMayor()
        startTime = System.currentTimeMillis()
    }

    /** Reads the election on a thread of its own; nothing changes while lastUpdated stays the same. */
    fun fetchMayor() {
        Thread {
            try {
                val response = HypixelApi.hypixelGet(ELECTION_URL)
                if (response == null) {
                    ChatUtils.sendError("Unable to get latest mayor information.")
                    return@Thread
                }
                val json = JsonParser.parseString(response).asJsonObject
                if (!json.get("success").asBoolean) {
                    ChatUtils.sendError("Unsuccessful attempt to access mayor endpoint.")
                    return@Thread
                }
                val updated = json.get("lastUpdated").asLong
                if (lastUpdated == updated) return@Thread
                lastUpdated = updated
                val mayor = json.getAsJsonObject("mayor")
                currentMayor = Mayor.byName(mayor.get("name").asString)
                parseMayorPerks(mayor)
            } catch (_: Exception) {
                ChatUtils.sendError("Unable to get latest mayor information.")
            }
        }.start()
    }

    /** Paul's EZPZ sets Assume Paul Bonus; a mayor other than Paul, Diana or Jerry clears it. */
    fun parseMayorPerks(json: JsonObject) {
        when (currentMayor) {
            Mayor.PAUL -> OerConfig.assumePaulBonus = json.get("perks").asJsonArray.any { it.asJsonObject.get("name").asString == "EZPZ" }
            Mayor.DIANA, Mayor.JERRY -> {}
            else -> OerConfig.assumePaulBonus = false
        }
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        val player = Minecraft.getInstance().player ?: return
        if (event.entity !== player) return
        val sinceLastJoin = System.currentTimeMillis() - lastWorldJoinTime
        val now = System.currentTimeMillis()
        lastWorldJoinTime = now
        if (sinceLastJoin > 2500L && now - startTime > 300000L) fetchMayor()
    }

    @SubscribeEvent
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (!LocationTracker.onSkyblock || event.type == 2.toByte()) return
        if (TextCompat.formattedText(event.message) == "§eEverybody unlocks §6exclusive §eperks! §a§l[HOVER TO VIEW]") {
            DelayedTask({ fetchMayor() }, 20)
        }
    }
}

/**
 * Counters Hypixel keeps on items (Expertise kills, Cultivating, Compact, Champion XP, Hecatomb
 * runs) shown in the tooltip, above the rarity line.
 *
 * Ported from OpenExtras skyblock.misc.ItemCounterTooltip and ItemCounterType.
 */
object ItemCounterTooltip {
    private enum class Counter(val label: String, val nbtKey: String, val enabled: () -> Boolean, val formatAsNumber: Boolean = true) {
        EXPERTISE("Expertise Kills:", "expertise_kills", { OerConfig.showExpertiseKills }),
        CULTIVATING("Cultivating:", "farmed_cultivating", { OerConfig.showCultivatingCount }),
        COMPACT("Compact:", "compact_blocks", { OerConfig.showCompactCount }),
        CHAMPION("Champion XP:", "champion_combat_xp", { OerConfig.showChampionExp }, formatAsNumber = false),
        HECATOMB("Hecatomb Runs:", "hecatomb_s_runs", { OerConfig.showHecatombRuns }),
    }

    @SubscribeEvent(priority = dev.cd.openextras_reborn.event.EventPriority.LOW)
    fun onItemTooltip(event: dev.cd.openextras_reborn.event.game.ItemTooltipEvent) {
        try {
            if (!LocationTracker.onSkyblock) return
            val extraAttributes = dev.cd.openextras_reborn.common.util.Utils.getExtraAttributes(event.itemStack) ?: return
            for (counter in Counter.entries) {
                if (!counter.enabled() || !extraAttributes.contains(counter.nbtKey)) continue
                val value = if (counter.formatAsNumber) {
                    HypixelApi.NUMBER_FORMAT.format(extraAttributes.getIntOr(counter.nbtKey, 0).toLong())
                } else {
                    HypixelApi.NUMBER_FORMAT.format(extraAttributes.getDoubleOr(counter.nbtKey, 0.0))
                }
                val offset = if (Minecraft.getInstance().options.advancedItemTooltips) 3 else 1
                event.toolTip.add(event.toolTip.size - offset, "§6${counter.label} §d$value")
            }
        } catch (_: Exception) {
        }
    }
}
