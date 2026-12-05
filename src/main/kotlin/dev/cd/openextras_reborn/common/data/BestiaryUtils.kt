package dev.cd.openextras_reborn.common.data

import java.util.regex.Pattern

/** Bestiary tables and the tier for a kill count. Ported from OpenExtras common.data.BestiaryUtils. */
object BestiaryUtils {
    @JvmField
    val BESTIARY_LINE_PATTERN: Pattern = Pattern.compile("(master_)?(?<family>.+)_(?<level>\\d+)")

    @JvmField
    val PROGRESS_BY_MOB: MutableMap<String, BestiaryProgress> = HashMap()

    @JvmField
    val TIER_KILLS = intArrayOf(10, 15, 75, 150, 250, 500, 1500, 2500, 5000, 15000, 25000, 50000)

    @JvmField
    val TIER_KILLS_BOSS = intArrayOf(2, 3, 5, 10, 10, 10, 10, 25, 25, 50, 50)

    @JvmField
    var lastProfile = "0"

    @Suppress("unused") // Unused in OpenExtras too.
    private val MILESTONES = intArrayOf(
        0, 1, 2, 3, 4, 5, 7, 9, 11, 13, 15, 18, 21, 24, 27, 30, 34, 38, 42, 46, 50, 55, 60, 65, 70, 75, 81, 87,
        93, 99, 105, 112, 119, 126, 133, 140, 148, 156, 164, 172, 180, 189, 189, 189, 189,
    )

    @Suppress("unused") // Unused in OpenExtras too.
    private val IGNORED_MOBS: Set<String> = HashSet(listOf("cave_spider", "enderman_private", "skeleton", "slime", "spider", "witch", "zombie"))

    @JvmStatic
    fun fromKills(mob: BestiaryMob, kills: Int): BestiaryProgress {
        var tier = 0
        while (tier < mob.getMaxTier() && kills >= mob.getBracket().killThresholds[tier]) tier++
        return BestiaryProgress(mob, tier, kills)
    }
}
