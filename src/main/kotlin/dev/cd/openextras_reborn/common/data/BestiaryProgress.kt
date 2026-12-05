package dev.cd.openextras_reborn.common.data

import java.util.Objects

/**
 * A bestiary mob's tier and kills. Sorts unmaxed entries first, closest to their next tier
 * (weighted by the mob's sort weight), then maxed ones by name.
 *
 * Ported from OpenExtras common.data.BestiaryProgress.
 */
class BestiaryProgress : Comparable<BestiaryProgress> {
    var level: Int
        private set
    var currentKills: Int
        private set
    var nextTierKills: Int = 0
        private set
    val mob: BestiaryMob
    private var sortWeight = 10.0
    var maxKills = 0
        private set
    var maxed = false
        private set
    var loaded = false
        private set

    constructor(level: Int, currentKills: Int, nextTierKills: Int, mob: BestiaryMob) {
        this.level = level
        this.currentKills = currentKills
        this.nextTierKills = nextTierKills
        maxKills = 1000000
        this.mob = mob
        sortWeight = mob.sortWeight
    }

    constructor(mob: BestiaryMob) : this(0, 0, 0, mob)

    constructor(mob: BestiaryMob, level: Int, currentKills: Int) {
        this.level = level
        this.currentKills = currentKills
        this.mob = mob
        maxed = level == mob.maxTier
        sortWeight = mob.sortWeight
        if (!maxed) {
            nextTierKills = mob.bracket.killThresholds[this.level]
            maxKills = mob.bracket.killThresholds[mob.maxTier - 1]
        } else {
            nextTierKills = 100000
        }
    }

    fun copyFrom(other: BestiaryProgress) {
        level = other.level
        currentKills = other.currentKills
        nextTierKills = other.nextTierKills
        maxed = other.maxed
        loaded = true
    }

    fun set(level: Int, currentKills: Int, nextTierKills: Int, maxed: Boolean) {
        this.level = level
        this.currentKills = currentKills
        this.nextTierKills = nextTierKills
        this.maxed = maxed
        loaded = true
    }

    val displayName: String get() = mob.displayName + " " + level

    override fun toString(): String =
        "BestiaryData{name='" + mob.displayName + "', level=" + level + ", current=" + currentKills +
            ", next=" + nextTierKills + "}"

    private val sortScore: Int get() = ((nextTierKills - currentKills) * 1000.0 / sortWeight).toInt()

    override fun compareTo(other: BestiaryProgress): Int {
        if (maxed && other.maxed) return displayName.compareTo(other.displayName)
        if (!maxed && !other.maxed) {
            val diff = sortScore - other.sortScore
            return if (diff == 0) displayName.compareTo(other.displayName) else diff
        }
        return if (maxed) 1 else -1
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BestiaryProgress) return false
        return level == other.level && currentKills == other.currentKills && nextTierKills == other.nextTierKills &&
            mob == other.mob
    }

    override fun hashCode(): Int = Objects.hash(level, currentKills, nextTierKills, mob)
}
