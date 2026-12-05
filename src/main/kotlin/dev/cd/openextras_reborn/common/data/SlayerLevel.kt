package dev.cd.openextras_reborn.common.data

import com.google.gson.JsonObject
import java.text.NumberFormat
import java.util.Locale

/**
 * A slayer's XP, level, boss kills per tier and the coins (motes for Vampire) spent on them, from
 * the profile API's slayer object, with the hover text OpenExtras showed for it.
 *
 * Ported from OpenExtras common.data.SlayerLevel.
 */
class SlayerLevel(private val slayer: SlayerType, json: JsonObject?) {
    private var xp = 0
    private var level = 0
    private var progress = 0.0
    private var tier1Kills = 0
    private var tier2Kills = 0
    private var tier3Kills = 0
    private var tier4Kills = 0
    private var tier5Kills = 0
    private var currencySpent = 0L

    /** 9 until a level is computed (no data: level 0 still shows as unmaxed). */
    private var maxLevel = 9

    private val xpTable: IntArray
        get() = when (slayer) {
            SlayerType.SVEN, SlayerType.ENDERMAN, SlayerType.BLAZE -> WOLF_ENDERMAN_BLAZE_XP
            SlayerType.VAMPIRE -> VAMPIRE_XP
            else -> XP
        }

    init {
        if (json != null && !json.isJsonNull) {
            // A missing "xp" (or unreadable kills) leaves everything at 0, as in OpenExtras.
            try {
                val total = json.get("xp").asInt
                tier1Kills = getIntOrZero(json, "boss_kills_tier_0")
                tier2Kills = getIntOrZero(json, "boss_kills_tier_1")
                tier3Kills = getIntOrZero(json, "boss_kills_tier_2")
                tier4Kills = getIntOrZero(json, "boss_kills_tier_3")
                tier5Kills = getIntOrZero(json, "boss_kills_tier_4")
                calculateCurrencySpent()
                xp = total
            } catch (_: Exception) {
                tier1Kills = 0
                tier2Kills = 0
                tier3Kills = 0
                tier4Kills = 0
                tier5Kills = 0
                currencySpent = 0L
            }
            calculateLevel()
        }
    }

    private fun calculateCurrencySpent() {
        currencySpent += when (slayer) {
            SlayerType.VAMPIRE ->
                2000L * tier1Kills + 4000L * tier2Kills + 5000L * tier3Kills + 7000L * tier4Kills + 10000L * tier5Kills
            // Blaze tier 5 kills cost nothing here, as in OpenExtras.
            SlayerType.BLAZE -> 10000L * tier1Kills + 25000L * tier2Kills + 60000L * tier3Kills + 150000L * tier4Kills
            else -> 100L * tier1Kills + 2000L * tier2Kills + 10000L * tier3Kills + 50000L * tier4Kills + 100000L * tier5Kills
        }
    }

    private fun calculateLevel() {
        val table = xpTable
        maxLevel = table.size - 1
        level = table.count { xp >= it } - 1
        progress = if (level == table.size - 1) 100.0 else xp.toDouble() / table[level + 1] * 100.0
    }

    val tooltip: String
        get() = buildString {
            append("§7Current LVL: §e").append(level).append("\n")
            if (level != maxLevel) {
                append("\n§7")
                // Blaze has no name here in OpenExtras.
                append(
                    when (slayer) {
                        SlayerType.REVENANT -> "Zombie"
                        SlayerType.TARANTULA -> "Spider"
                        SlayerType.SVEN -> "Wolf"
                        SlayerType.ENDERMAN -> "Enderman"
                        SlayerType.VAMPIRE -> "Vampire"
                        else -> ""
                    },
                )
                append(" Slayer XP to LVL ").append(level + 1).append(":\n")
                val bar = StringBuilder("-".repeat(20))
                bar.insert(Math.round(progress / 5.0).toInt(), "§f")
                bar.insert(0, "§5")
                append(bar)
                append(" §d").append(NUMBER_FORMAT.format(xp.toLong())).append("§5/")
                    .append("§d").append(NUMBER_FORMAT.format(xpTable[level + 1].toLong()))
            } else {
                append("§a§lReached max level!")
            }
            append("\n§aTier 1 Kills: §b").append(NUMBER_FORMAT.format(tier1Kills.toLong()))
            append("\n§aTier 2 Kills: §b").append(NUMBER_FORMAT.format(tier2Kills.toLong()))
            append("\n§aTier 3 Kills: §b").append(NUMBER_FORMAT.format(tier3Kills.toLong()))
            append("\n§aTier 4 Kills: §b").append(NUMBER_FORMAT.format(tier4Kills.toLong()))
            append("\n§aTier 5 Kills: §b").append(NUMBER_FORMAT.format(tier5Kills.toLong()))
            if (slayer == SlayerType.VAMPIRE) {
                append("\n\n§dApproximate Motes Spent: §a").append(NUMBER_FORMAT.format(currencySpent))
            } else {
                append("\n\n§3Approximate Coins Spent: §a").append(NUMBER_FORMAT.format(currencySpent))
            }
        }

    val xpText: String get() = NUMBER_FORMAT.format(xp.toLong())

    companion object {
        private val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)
        private val XP = intArrayOf(0, 5, 25, 200, 1000, 5000, 20000, 100000, 400000, 1000000)
        private val WOLF_ENDERMAN_BLAZE_XP = intArrayOf(0, 10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000)
        private val VAMPIRE_XP = intArrayOf(0, 20, 75, 240, 840, 2400)

        fun sumXpText(vararg slayers: SlayerLevel): String = NUMBER_FORMAT.format(slayers.sumOf { it.xp }.toLong())

        fun sumCurrencySpentText(vararg slayers: SlayerLevel): String =
            NUMBER_FORMAT.format(slayers.sumOf { it.currencySpent })

        private fun getIntOrZero(json: JsonObject, key: String): Int =
            if (json.has(key) && !json.get(key).isJsonNull) json.get(key).asInt else 0
    }
}
