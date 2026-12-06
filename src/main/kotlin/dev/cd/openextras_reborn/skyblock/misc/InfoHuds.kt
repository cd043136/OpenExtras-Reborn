package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.common.data.BestiaryUtils
import dev.cd.openextras_reborn.common.data.SkillXpTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.TextAlignment
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener

/**
 * An item ability on cooldown until [endTime]. With Track Ability Messages it shows only once
 * Hypixel's "used ability" message was seen ([messageSeen]).
 *
 * Ported from OpenExtras skyblock.misc.AbilityCooldown.
 */
class AbilityCooldown(val name: String, val endTime: Long, var messageSeen: Boolean = false) {
    val startTime = System.currentTimeMillis()
    var expired = false

    val isExpired: Boolean get() = expired || System.currentTimeMillis() > endTime
}

/**
 * Item Cooldown Display: each tracked ability and the seconds left on it, or "Ready".
 *
 * Ported from OpenExtras skyblock.misc.ItemCooldownHud.
 */
class ItemCooldownHud : HudElement("Item Cooldown Display", 0.05f, 0.25f, 1.2f, TextAlignment.LEFT) {
    /** Set from the longest line GeneralFeatures sees. */
    var displayWidth = 100

    override fun getHeight() = 20
    override fun getWidth() = displayWidth
    override fun isEnabled() = OerConfig.showItemCooldown

    override fun render() {
        currentRow = 0
        val now = System.currentTimeMillis()
        for (cooldown in GeneralFeatures.abilityCooldowns) {
            if (OerConfig.trackAbilityMessages && !cooldown.messageSeen) continue
            if (cooldown.endTime > now) {
                val left = cooldown.endTime - now
                drawRow(65280, "§6 ${cooldown.name}: ${Utils.truncateOrPadZeros((left / 1000.0f).toString(), 5)}s", "")
            } else {
                drawRow(65280, "§6 ${cooldown.name}: Ready", "")
            }
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(65280, "§6Ability: Cooldown", "")
    }
}

/**
 * Wither Shield Display: the seconds left on the Wither Shield scroll's absorption, then "Shield:
 * Ready" (unless Only Show Shield On Cooldown), with a chime when it ends.
 *
 * Ported from OpenExtras skyblock.misc.WitherShieldHud.
 */
class WitherShieldHud : HudElement("Wither Shield Display", 0.0f, 0.45f, 1.5f) {
    var shieldEndTime = -1L
    var cooldownDone = true
    var readyNotified = true

    override fun getHeight() = 14
    override fun getWidth() = HudManager.font.width("Shield: Ready -")
    override fun isEnabled() = OerConfig.showWitherShieldDuration

    override fun render() {
        val now = System.currentTimeMillis()
        if (shieldEndTime > now) {
            val text = "§6 Shield: " + Utils.truncateOrPadZeros(((shieldEndTime - now) / 1000.0f).toString(), 5) + "s"
            drawStyledString(text, (getWidth() / 2.0f - HudManager.font.width(text) / 2.0f).toInt(), 0, 16711680)
            return
        }
        if (OerConfig.playWitherShieldChime && !cooldownDone) {
            cooldownDone = true
            OeSounds.chime()
        }
        readyNotified = false
        if (!OerConfig.onlyShowShieldOnCd) {
            drawStyledString("Shield: Ready", (getWidth() / 2.0f - HudManager.font.width("Shield: Ready") / 2.0f).toInt(), 0, 65280)
        }
    }

    override fun renderPreview() = render()
}

/**
 * Skill Tracker: the tracked skills (or only the latest), each with its status and XP lines. Rows
 * are drawn in the skill's colour.
 *
 * Ported from OpenExtras skyblock.misc.SkillTrackerHud.
 */
class SkillTrackerHud : HudElement("Skill Tracker", 0.15f, 0.3f), SlowTickListener {
    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = measuredHeight
    override fun getWidth() = HudManager.font.width("Enchanting - ACTIVE  ")
    override fun isEnabled() = OerConfig.showSkillTrackers

    override fun render() {
        currentRow = 0
        val trackers = SkillXpTracker.skillProgressList
        if (trackers.isEmpty()) return
        if (OerConfig.showMultiple) {
            for (tracker in trackers) {
                drawTracker(tracker)
                currentRow++
            }
        } else {
            drawTracker(trackers[0])
        }
    }

    private fun drawTracker(tracker: SkillXpTracker) {
        val color = tracker.skill.color
        drawRow(color, tracker.skill.toString(), tracker.statusText)
        for (part in tracker.displayText.split("\n")) drawRow(color, part, "")
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16711680, "Pogging-Active", "")
        drawRow(16711680, "Exp Gained: 0", "")
    }

    override fun onTick() {
        val trackers = SkillXpTracker.skillProgressList
        measuredHeight = when {
            trackers.isEmpty() -> HudRenderable.lineHeightsOf(5)
            OerConfig.showMultiple -> HudRenderable.lineHeightsOf(trackers.sumOf { 2 + displayLines(it) } - 1)
            else -> HudRenderable.lineHeightsOf(1 + displayLines(trackers[0]))
        }
    }

    /** A text with line breaks counts its parts, one without counts once. */
    private fun displayLines(tracker: SkillXpTracker) = tracker.displayText.split("\n").size
}

/**
 * Bestiary Tracker: the next bestiary milestone and each tracked mob's kills toward its next tier.
 *
 * Ported from OpenExtras skyblock.misc.BestiaryTrackerHud.
 */
class BestiaryTrackerHud : HudElement("Bestiary Tracker", 0.0f, 0.0f) {
    override fun getHeight() = 100
    override fun getWidth() = 180
    override fun isEnabled() = OerConfig.bestiaryTracker

    override fun render() {
        currentRow = 0
        drawRow(6090108, "Bestiary Milestone:", BestiaryUtils.lastProfile)
        drawRow(16537710, "-------------------", "")
        for (progress in BestiaryUtils.PROGRESS_BY_MOB.values) {
            when {
                !progress.loaded -> drawRow(15903812, progress.mob.displayName + ":", "(SWAP LOBBIES)")
                progress.maxed -> drawRow(15903812, progress.displayName + ":", "MAXED!")
                else -> drawRow(15903812, progress.displayName + ":", "${progress.currentKills} / ${progress.nextTierKills}")
            }
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(6090108, "Bestiary Milestone:", BestiaryUtils.lastProfile)
        drawRow(16537710, "-------------------", "")
        drawRow(15903812, "Crypt Ghoul 14:", "300000 / 40000")
    }
}

/**
 * Bingo List: the community goals, then the player's open bingo goals, on a bingo profile.
 *
 * Ported from OpenExtras skyblock.misc.BingoListHud.
 */
class BingoListHud : HudElement("Bingo List", 0.1f, 0.4f) {
    override fun getHeight() = 200
    override fun getWidth() = 200
    override fun isEnabled() = OerConfig.showBingoList && LocationTracker.bingoProfile

    override fun render() {
        currentRow = 0
        if (OerConfig.showCommunityGoals) {
            for (goal in OerConfig.communityBingoGoals) drawRow(16711680, goal, "")
            drawRow(3459563, "---", "")
        }
        for (goal in OerConfig.bingoGoals) drawRow(16711680, goal, "")
    }

    override fun renderPreview() = render()
}
