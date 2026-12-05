package dev.cd.openextras_reborn.common.data

import java.util.regex.Pattern

/** Bestiary progress by mob and the tier for a kill count. Ported from OpenExtras common.data.BestiaryUtils. */
object BestiaryUtils {
    val BESTIARY_LINE_PATTERN: Pattern = Pattern.compile("(master_)?(?<family>.+)_(?<level>\\d+)")

    val PROGRESS_BY_MOB: MutableMap<String, BestiaryProgress> = HashMap()

    var lastProfile = "0"

    fun fromKills(mob: BestiaryMob, kills: Int): BestiaryProgress {
        var tier = 0
        while (tier < mob.maxTier && kills >= mob.bracket.killThresholds[tier]) tier++
        return BestiaryProgress(mob, tier, kills)
    }
}
