package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.ChatFormatting
import java.util.regex.Pattern

/**
 * The chocolate factory's state and Hoppity's Hunt rabbit counts (all-time and this season, per
 * rarity), saved to `ChocolateFactory.txt`. A Hoppity season is 446,400,000 ms (124 hours) long,
 * counted from 1713837300000; loading in a new season clears the season counts.
 *
 * Ported from OpenExtras common.tracker.HoppityTracker.
 */
object HoppityTracker : AbstractTracker() {
    override val name = "ChocolateFactory.txt"

    private val RABBIT_FOUND_PATTERN: Pattern =
        Pattern.compile("HOPPITY'S HUNT You found (?<name>\\w+) \\((?<rarity>\\w+)\\)")
    private const val SEASON_START = 1713837300000L
    private const val SEASON_LENGTH = 446400000L

    val RARITY_NAMES = arrayOf("Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic")
    val RARITY_COLORS = arrayOf(
        ChatFormatting.WHITE,
        ChatFormatting.GREEN,
        ChatFormatting.DARK_AQUA,
        ChatFormatting.DARK_PURPLE,
        ChatFormatting.GOLD,
        ChatFormatting.LIGHT_PURPLE,
    )
    val RARITY_RGB = intArrayOf(14674922, 4060514, 161750, 10424040, 16745761, 15540700)
    val UNIQUE_RABBITS_PER_RARITY = intArrayOf(189, 97, 61, 24, 17, 7)

    var lastDisplayUpdate = -1L
    var prestige = 1
    var allTimeChocolate = 0L
    var chocolate = 0L
    var lastChocolateTick = -1L
    var chocolatePerSecond = 1.0
    var basePerSecond = 1.0
    var multiplier = 1.0
    var timeTowerEnd = -1L
    var nextTowerCharge = -1L
    var lastTimeTowerTick = -1L
    var timeTowerCharges = 0
    var timeTowerMultiplier = 0.0
    var lastBreakfast = -1L
    var lastLunch = -1L
    var lastDinner = -1L
    var bestUpgradeCost = -1L
    var einsteinAcquired = 0
    var totalCount = LongArray(6)
    var totalUnique = LongArray(6)
    val seasonCount = LongArray(6)
    val seasonUnique = LongArray(6)
    var rabbitsSinceUnique = 0L
        private set
    var lastRabbitFoundTime = 0L
        private set
    private var pendingRarityIndex = -1

    /** Counts the rabbit's rarity; [onNewRabbit] then tells whether it was a new one. */
    fun onRabbitFound(text: String) {
        val matcher = RABBIT_FOUND_PATTERN.matcher(text)
        if (!matcher.find()) return
        val rarity = matcher.group("rarity").lowercase()
        val index = RARITY_NAMES.indexOfFirst { it.lowercase() == rarity }
        if (index == -1) return
        pendingRarityIndex = index
        totalCount[index]++
        seasonCount[index]++
        lastRabbitFoundTime = System.currentTimeMillis()
    }

    val effectivePerSecond: Double
        get() {
            var multiplier = multiplier
            if (System.currentTimeMillis() < timeTowerEnd) multiplier += timeTowerMultiplier
            return basePerSecond * multiplier
        }

    fun onDuplicateRabbit() {
        rabbitsSinceUnique++
        DataFileManager.save(this)
    }

    fun onNewRabbit() {
        if (OerConfig.eggCounterDisplay != 0) {
            ChatUtils.sendInfo("New rabbit found! Rabbits since last unique: $rabbitsSinceUnique")
        }
        rabbitsSinceUnique = 0L
        if (pendingRarityIndex == -1) return
        totalUnique[pendingRarityIndex]++
        seasonUnique[pendingRarityIndex]++
        pendingRarityIndex = -1
        DataFileManager.save(this)
    }

    fun resetSeason() {
        seasonCount.fill(0L)
        seasonUnique.fill(0L)
        lastRabbitFoundTime = System.currentTimeMillis()
    }

    override fun toJson() = JsonObject().apply {
        addProperty("prestige", prestige)
        addProperty("alltimeCount", allTimeChocolate)
        addProperty("chocoCount", chocolate)
        addProperty("chocPerSecond", chocolatePerSecond)
        addProperty("basePerSecond", basePerSecond)
        addProperty("multiplier", multiplier)
        addProperty("timeMult", timeTowerMultiplier)
        addProperty("einsteinAcquired", einsteinAcquired)
        addProperty("timeTowerEnd", timeTowerEnd)
        addProperty("nextTowerCharge", nextTowerCharge)
        addProperty("lastTTTick", lastTimeTowerTick)
        addProperty("timeCharges", timeTowerCharges)
        addProperty("lastChocoTick", lastChocolateTick)
        addProperty("lastBreakfast", lastBreakfast)
        addProperty("lastLunch", lastLunch)
        addProperty("lastDinner", lastDinner)
        addProperty("bestUpgradeCost", bestUpgradeCost)
        RARITY_NAMES.forEachIndexed { i, rarity ->
            val key = rarity.lowercase()
            addProperty(key + "TotalCount", totalCount[i])
            addProperty(key + "TotalUnique", totalUnique[i])
            addProperty(key + "SeasonCount", seasonCount[i])
            addProperty(key + "SeasonUnique", seasonUnique[i])
        }
        addProperty("lastUnique", rabbitsSinceUnique)
        addProperty("lastSeason", lastRabbitFoundTime)
    }

    /** Missing values load as -1 (prestige as 1, rabbit counts as 0). */
    override fun fromJson(json: JsonObject) {
        prestige = getInt(json, "prestige").takeIf { it > 0 } ?: 1
        allTimeChocolate = getLong(json, "alltimeCount")
        chocolate = getLong(json, "chocoCount")
        chocolatePerSecond = getDouble(json, "chocPerSecond")
        basePerSecond = getDouble(json, "basePerSecond")
        multiplier = getDouble(json, "multiplier")
        lastChocolateTick = getLong(json, "lastChocoTick")
        lastBreakfast = getLong(json, "lastBreakfast")
        lastLunch = getLong(json, "lastLunch")
        lastDinner = getLong(json, "lastDinner")
        bestUpgradeCost = getLong(json, "bestUpgradeCost")
        einsteinAcquired = getInt(json, "einsteinAcquired")
        timeTowerEnd = getLong(json, "timeTowerEnd")
        nextTowerCharge = getLong(json, "nextTowerCharge")
        timeTowerCharges = getInt(json, "timeCharges")
        lastTimeTowerTick = getLong(json, "lastTTTick")
        timeTowerMultiplier = getDouble(json, "timeMult")
        RARITY_NAMES.forEachIndexed { i, rarity ->
            val key = rarity.lowercase()
            totalCount[i] = getLong(json, key + "TotalCount").coerceAtLeast(0L)
            totalUnique[i] = getLong(json, key + "TotalUnique").coerceAtLeast(0L)
            seasonCount[i] = getLong(json, key + "SeasonCount").coerceAtLeast(0L)
            seasonUnique[i] = getLong(json, key + "SeasonUnique").coerceAtLeast(0L)
        }
        rabbitsSinceUnique = getLong(json, "lastUnique")
        lastRabbitFoundTime = getLong(json, "lastSeason")
        val currentSeason = (System.currentTimeMillis() - SEASON_START) / SEASON_LENGTH
        if ((lastRabbitFoundTime - SEASON_START) / SEASON_LENGTH != currentSeason) resetSeason()
    }
}
