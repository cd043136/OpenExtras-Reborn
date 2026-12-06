package dev.cd.openextras_reborn.skyblock.skills.mining

import com.google.gson.JsonObject

/**
 * A player's Crystal Hollows crystals (times placed, found this run) from the profile's
 * mining_core.crystals, and the Crystal Nucleus runs they add up to (the fewest placements of the
 * five nucleus crystals). Ported from OpenExtras skyblock.skills.mining.CrystalData.
 */
class CrystalData() {
    private val placed = HashMap<GemstoneType, Long>()
    private val found = HashSet<GemstoneType>()
    var nucleusRuns = 0L
        private set

    constructor(json: JsonObject) : this() {
        try {
            for (type in CRYSTALS) {
                val key = type.displayName.lowercase() + "_crystal"
                if (!json.has(key)) continue
                val crystal = json.getAsJsonObject(key)
                if (type in NUCLEUS) placed[type] = crystal.get("total_placed").asLong
                if (crystal.has("state") && crystal.get("state").asString == "FOUND") found.add(type)
            }
        } catch (_: Exception) {
        }
        computeNucleusRuns()
    }

    fun getPlaced(type: GemstoneType): Long = placed[type] ?: 0L

    fun isFound(type: GemstoneType): Boolean = type in found

    fun computeNucleusRuns() {
        nucleusRuns = NUCLEUS.minOf { getPlaced(it) }
    }

    companion object {
        private val NUCLEUS = listOf(GemstoneType.JADE, GemstoneType.AMBER, GemstoneType.TOPAZ, GemstoneType.SAPPHIRE, GemstoneType.AMETHYST)
        private val CRYSTALS = NUCLEUS + listOf(GemstoneType.JASPER, GemstoneType.RUBY)

        /** The crystals of a profile's mining_core (OpenExtras HypixelApi.parseCrystals). */
        fun of(miningCore: JsonObject): CrystalData =
            if (miningCore.has("crystals")) CrystalData(miningCore.getAsJsonObject("crystals")) else CrystalData()
    }
}

/**
 * Mithril and gemstone powder: available, and in total (available plus spent).
 * Ported from OpenExtras skyblock.skills.mining.PowderData.
 */
class PowderData(json: JsonObject) {
    var mithril = 0L
    var gemstone = 0L
    var totalMithril = 0L
    var totalGemstone = 0L

    init {
        try {
            if (json.has("powder_mithril")) mithril = json.get("powder_mithril").asLong
            if (json.has("powder_spent_mithril")) totalMithril = mithril + json.get("powder_spent_mithril").asLong
            if (json.has("powder_gemstone")) gemstone = json.get("powder_gemstone").asLong
            if (json.has("powder_spent_gemstone")) totalGemstone = gemstone + json.get("powder_spent_gemstone").asLong
        } catch (_: Exception) {
        }
    }
}
