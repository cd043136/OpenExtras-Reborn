package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject

/**
 * Sea creature catches, saved to `FishingLoot.txt`. [catchCounts] holds one count per creature
 * (indices 0..41) and, at 42..47, the creatures caught since the last rare one of each group
 * (general, winter, shark, spooky, mining, lava); [lastCatchTimes] holds when each group's rare
 * creature was last caught (-1 if never).
 *
 * Ported from OpenExtras common.tracker.SeaCreatureTracker.
 */
object SeaCreatureTracker : AbstractTracker() {
    override val name = "FishingLoot.txt"

    private const val GENERAL = 0
    private const val WINTER = 1
    private const val SHARK = 2
    private const val SPOOKY = 3
    private const val MINING = 4
    private const val LAVA = 5

    /** Saved key of each creature index; 42..47 are the "since" counters. */
    private val COUNT_KEYS = arrayOf(
        "Squid", "SeaWalker", "SeaGuardian", "SeaWitch", "SeaArcher", "MonsteroftheDeep", "Catfish",
        "SeaLeech", "Defender", "Protector", "Hydra", "Emperor", "NurseShark", "BlueShark", "TigerShark",
        "GreatWhiteShark", "FrozenSteve", "Frosty", "Grinch", "Yeti", "Scarecrow", "Nightmare", "Werewolf",
        "PhantomFisher", "GrimReaper", "WaterWorm", "PoisonedWorm", "FlamingWorm", "LavaBlaze", "LavaPigman",
        "ZombieMiner", "MagmaSlug", "Moogma", "LavaLeech", "PyroclasticWorm", "LavaFlame", "FireEel", "Taurus",
        "Thunder", "Jawbus", "Nutcracker", "Reindrake", "GeneralCount", "WinterCount", "SharkCount",
        "SpookyCount", "MiningCount", "LavaCount",
    )
    private val TIME_KEYS = arrayOf("GeneralTime", "WinterTime", "SharkTime", "SpookyTime", "MiningTime", "LavaTime")

    val catchCounts = IntArray(48)
    val lastCatchTimes = LongArray(6) { -1L }

    /**
     * The "Creatures Caught" total. After loading it is the sum of every count, the "since"
     * counters included, as in OpenExtras.
     */
    var creaturesCaught = 0
        private set

    fun addCatch(creature: Int) {
        catchCounts[creature]++
        creaturesCaught++
        val rareGroup = when (creature) {
            11 -> GENERAL
            15 -> SHARK
            19, 40, 41 -> WINTER
            24 -> SPOOKY
            29 -> MINING
            38, 39 -> LAVA
            else -> -1
        }
        if (rareGroup >= 0) {
            lastCatchTimes[rareGroup] = System.currentTimeMillis()
            catchCounts[42 + rareGroup] = 0
        } else {
            when {
                creature < 12 -> catchCounts[42]++
                creature < 16 -> catchCounts[44]++
                creature < 20 -> catchCounts[43]++
                creature < 25 -> catchCounts[45]++
                creature < 31 -> catchCounts[46]++
                creature < 40 -> catchCounts[47]++
            }
        }
        save()
    }

    override fun toJson() = JsonObject().apply {
        COUNT_KEYS.forEachIndexed { i, key -> addProperty(key, catchCounts[i]) }
        TIME_KEYS.forEachIndexed { i, key -> addProperty(key, lastCatchTimes[i]) }
    }

    override fun fromJson(json: JsonObject) {
        COUNT_KEYS.forEachIndexed { i, key -> catchCounts[i] = getInt(json, key) }
        TIME_KEYS.forEachIndexed { i, key -> lastCatchTimes[i] = getLong(json, key) }
        creaturesCaught = catchCounts.sum()
    }
}
