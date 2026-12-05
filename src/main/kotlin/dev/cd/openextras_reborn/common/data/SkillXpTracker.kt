package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import java.text.NumberFormat
import java.util.Locale

/**
 * Tracks one skill's XP gains from the action bar ("+12.5 Farming (1,234/5,000)"): XP per hour,
 * time and actions to the next level and to level 60, with pausing after `pauseTime` seconds
 * without gains and stopping `timeOutTime` seconds into a pause. Tracking starts on the third
 * gain.
 *
 * Ported from OpenExtras common.data.SkillXpTracker and service.SkillData.
 */
class SkillXpTracker(val skill: SkillType) {
    private var lastGainTime = 0L
    private var startTime = 0L
    private var pauseStartTime = 0L
    private var pausedDuration = 0L
    private var xpPerHourText = ""
    private var actionsToLevelText: String? = null
    private var timeToLevelText = "Calculating..."
    private var actionsToMaxText = "0"
    private var timeToMaxText = "Calculating..."
    var lastUpdateTime = -1L
        private set
    private var warmupGains = 0
    private var gainCount = 0
    private val maxLevel = 60
    var level = 0
    private var active = false
    private var paused = false
    private var xpGained = 0.0
    private var startProgress = 0.0
    private var currentProgress = 0.0
    var lastLevelRequirement = 0.0
    private var overflowXp = 0.0
    var xpOffset = 0.0
    var accumulatedXp = 0L
    var xpPerTick = 0.0
    var lastTickTime = -1L
    var levelRequirement = 0.0
        private set

    val statusText: String
        get() = when {
            paused -> "Paused"
            active -> "Active"
            else -> "Inactive"
        }

    /** Pauses after `pauseTime` seconds without a gain; stops `timeOutTime` seconds into a pause. */
    fun tick() {
        val now = System.currentTimeMillis()
        if (!paused) {
            if (OerConfig.pauseTime == 0) return
            if (now - lastGainTime - OerConfig.pauseTime * 1000L <= 0L) return
            pausedDuration += OerConfig.pauseTime * 1000L
            pause()
            return
        }
        if (OerConfig.timeOutTime == 0) return
        if (now - pauseStartTime - OerConfig.timeOutTime * 1000L > 0L) deactivate()
    }

    fun markUpdated() {
        lastUpdateTime = System.currentTimeMillis()
    }

    fun accumulate() {
        accumulatedXp = (accumulatedXp + xpPerTick).toLong()
    }

    /** [parts]: the action bar's "+gain", skill name and "(current/requirement)". */
    fun onXpGain(parts: Array<String>) {
        gainCount++
        lastGainTime = System.currentTimeMillis()
        val progress = parts[2].replace("(", "").replace(")", "").split("/")
        currentProgress = Utils.parseAbbreviatedNumber(progress[0])
        val gain = parts[0].replace("+", "").toDouble()
        levelRequirement = Utils.parseAbbreviatedNumber(progress[1])
        checkActivation()
        updateLevelRollover()
        recalculate(gain)
    }

    private fun checkActivation() {
        if (active && !paused) return
        if (warmupGains < 2) {
            warmupGains++
            return
        }
        if (!active) {
            activate()
            startProgress = currentProgress
            return
        }
        paused = false
        pausedDuration += System.currentTimeMillis() - pauseStartTime
    }

    private fun recalculate(gain: Double) {
        val now = System.currentTimeMillis()
        val seconds = ((if (paused) pauseStartTime else now) - startTime - pausedDuration) / 1000L
        val xpPerHour = xpGained * 3600.0 / seconds
        xpPerHourText = NUMBER_FORMAT.format(xpPerHour)
        val toLevel = levelRequirement - currentProgress
        val toMax = if (level == maxLevel) 0.0 else XpTables.SKILL[maxLevel] - XpTables.SKILL[level + 1] + toLevel
        if (OerConfig.showTimeNeeded) {
            if (levelRequirement == 0.0) timeToLevelText = "0 Minutes :D"
            // Times wait for more than 50 gains (more than 5 when fishing).
            if (gainCount > 50 || (skill == SkillType.FISHING && gainCount > 5)) {
                if (levelRequirement != 0.0) timeToLevelText = formatSeconds((toLevel * 3600.0 / xpPerHour).toInt())
                if (OerConfig.showTotalInformation) timeToMaxText = formatSeconds((toMax * 3600.0 / xpPerHour).toInt())
            }
        }
        if (!OerConfig.showActionsNeeded) return
        actionsToLevelText = if (levelRequirement == 0.0) "0 :D" else NUMBER_FORMAT.format((toLevel / gain).toInt().toLong())
        if (!OerConfig.showTotalInformation) return
        actionsToMaxText = if (toMax == 0.0) "0 :D" else NUMBER_FORMAT.format((toMax / gain).toInt().toLong())
    }

    /** A new level requirement means a level-up: the rest of the old level counts as gained. */
    private fun updateLevelRollover() {
        if (lastLevelRequirement == 0.0) lastLevelRequirement = levelRequirement
        if (lastLevelRequirement != levelRequirement) {
            val rest = maxOf(0.0, lastLevelRequirement - startProgress)
            lastLevelRequirement = levelRequirement
            overflowXp += rest
            startProgress = 0.0
            return
        }
        xpGained = overflowXp + maxOf(0.0, currentProgress - startProgress)
    }

    val displayText: String
        get() = buildString {
            val now = System.currentTimeMillis()
            val counted = (if (paused) pauseStartTime else now) - startTime - pausedDuration
            if (OerConfig.showExpRate) {
                // The rate shows from 50 gains (more than 5 when fishing); times wait for 51.
                if (gainCount >= 50 || (skill == SkillType.FISHING && gainCount > 5)) {
                    append("EXP Per Hour: ").append(xpPerHourText).append("\n")
                } else {
                    append("Rate: Calculating...\n")
                }
            }
            append("EXP Gained: ").append(NUMBER_FORMAT.format(xpGained.toInt().toLong())).append("\n")
            if (OerConfig.showTimeChange) {
                append("Time Counted: ").append(formatSeconds((counted / 1000L).toInt())).append("\n")
                append("Total Time Elapsed: ").append(formatSeconds((now - startTime).toInt() / 1000)).append("\n")
            }
            if (OerConfig.showTimeNeeded) append("Time Needed: ").append(timeToLevelText).append("\n")
            if (OerConfig.showActionsNeeded) append("Actions Needed: ").append(actionsToLevelText).append("\n")
            if (!OerConfig.showTotalInformation) return@buildString
            if (!OerConfig.showTimeNeeded && !OerConfig.showActionsNeeded) return@buildString
            append("---Level 60---\n")
            if (OerConfig.showTimeNeeded) append("Time Needed: ").append(timeToMaxText).append("\n")
            if (OerConfig.showActionsNeeded) append("Actions Needed: ").append(actionsToMaxText).append("\n")
        }

    /** Starts from the profile's numbers for this skill. */
    fun setSkillLevel(skillLevel: SkillLevel) {
        currentProgress = skillLevel.progressXp
        accumulatedXp = skillLevel.progressXp.toInt().toLong()
        level = skillLevel.exactLevel.toInt()
        levelRequirement = skillLevel.xpForNextLevel.toDouble()
        if (levelRequirement == 0.0) return
        val percent = Math.round(accumulatedXp / levelRequirement * 10000.0) / 100.0
        xpOffset = percent * levelRequirement
    }

    fun pause() {
        if (paused) return
        paused = true
        pauseStartTime = System.currentTimeMillis()
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled) activate() else deactivate()
    }

    /** Joins the tracked list (only as the first one unless `showMultiple`) and starts over. */
    private fun activate() {
        if (skillProgressList.isEmpty()) {
            skillProgressList.add(this)
        } else {
            if (!OerConfig.showMultiple) return
            skillProgressList.add(this)
        }
        startTime = System.currentTimeMillis()
        xpGained = 0.0
        pauseStartTime = 0L
        pausedDuration = 0L
        warmupGains = 0
        lastLevelRequirement = 0.0
        overflowXp = 0.0
        gainCount = 0
        active = true
        paused = false
    }

    private fun deactivate() {
        skillProgressList.remove(this)
        active = false
    }

    companion object {
        private val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

        /** The trackers shown, in the order they were turned on. */
        val skillProgressList: MutableList<SkillXpTracker> = ArrayList()

        /** The tracker of each skill with one (not taming, dungeons or carpentry). */
        val BY_SKILL: Map<SkillType, SkillXpTracker> = listOf(
            SkillType.FARMING,
            SkillType.FISHING,
            SkillType.FORAGING,
            SkillType.COMBAT,
            SkillType.ALCHEMY,
            SkillType.ENCHANTING,
            SkillType.MINING,
        ).associateWith { SkillXpTracker(it) }

        fun pauseAll() {
            try {
                skillProgressList.forEach { it.pause() }
            } catch (_: ConcurrentModificationException) {
            }
        }

        /** Each one leaves the list as it stops, so the loop ends early, as in OpenExtras. */
        fun deactivateAll() {
            try {
                skillProgressList.forEach { it.deactivate() }
            } catch (_: ConcurrentModificationException) {
            }
        }

        private fun formatSeconds(seconds: Int): String = Utils.formatNumber(seconds)
    }
}
