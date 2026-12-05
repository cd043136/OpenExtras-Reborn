package dev.cd.openextras_reborn.common.data

import java.util.Objects

/**
 * A bestiary mob's tier and kills. Sorts unmaxed entries first, closest to their next tier
 * (weighted by the mob's sort weight), then maxed ones by name.
 *
 * Ported from OpenExtras common.data.BestiaryProgress.
 */
class BestiaryProgress : Comparable<BestiaryProgress> {
    private var level: Int
    private var currentKills: Int
    private var nextTierKills: Int = 0
    private var customName: String? = null
    private val mob: BestiaryMob
    private var sortWeight = 10.0
    private var maxKills = 0
    private var maxed = false
    private var loaded = false

    constructor(level: Int, currentKills: Int, nextTierKills: Int, mob: BestiaryMob) {
        this.level = level
        this.currentKills = currentKills
        this.nextTierKills = nextTierKills
        maxKills = 1000000
        this.mob = mob
        sortWeight = mob.getSortWeight()
    }

    constructor(mob: BestiaryMob) : this(0, 0, 0, mob)

    constructor(mob: BestiaryMob, level: Int, currentKills: Int) {
        this.level = level
        this.currentKills = currentKills
        this.mob = mob
        maxed = level == mob.getMaxTier()
        sortWeight = mob.getSortWeight()
        if (!maxed) {
            nextTierKills = mob.getBracket().killThresholds[this.level]
            maxKills = mob.getBracket().killThresholds[mob.getMaxTier() - 1]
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

    fun getDisplayName(): String = (customName ?: mob.getDisplayName()) + " " + level

    override fun toString(): String =
        "BestiaryData{name='" + mob.getDisplayName() + "', level=" + level + ", current=" + currentKills +
            ", next=" + nextTierKills + "}"

    private fun getSortScore(): Int = ((nextTierKills - currentKills) * 1000.0 / sortWeight).toInt()

    override fun compareTo(other: BestiaryProgress): Int {
        if (maxed && other.maxed) return getDisplayName().compareTo(other.getDisplayName())
        if (!maxed && !other.maxed) {
            val diff = getSortScore() - other.getSortScore()
            return if (diff == 0) getDisplayName().compareTo(other.getDisplayName()) else diff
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

    fun getLevel(): Int = level

    fun getCurrentKills(): Int = currentKills

    fun getNextTierKills(): Int = nextTierKills

    fun getMob(): BestiaryMob = mob

    fun getSortWeight(): Double = sortWeight

    fun getMaxKills(): Int = maxKills

    fun isMaxed(): Boolean = maxed

    fun isLoaded(): Boolean = loaded
}
