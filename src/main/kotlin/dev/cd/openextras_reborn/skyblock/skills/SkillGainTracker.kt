package dev.cd.openextras_reborn.skyblock.skills

import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.SkillType
import dev.cd.openextras_reborn.common.data.SkillXpTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.PetXpTracker
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.client.Minecraft
import java.text.NumberFormat
import java.util.Locale
import java.util.regex.Pattern

/**
 * The last skill XP gain shown in the action bar, for the custom skill display.
 *
 * Ported from OpenExtras skyblock.skills.SkillGain.
 */
class SkillGain {
    var gained = 0.0
        private set
    var current = 0.0
        private set
    var required = 0.0
        private set
    var level = 0
        private set
    var skill = SkillType.COMBAT
        private set
    var time = System.currentTimeMillis()
        private set

    fun set(gained: Double, current: Double, required: Double, skill: SkillType, level: Int) {
        this.gained = gained
        this.current = current
        this.required = required
        this.skill = skill
        this.level = level
        time = System.currentTimeMillis()
    }

    /** "+7.4 §a[§649§a] §b(3,674,542/4,000,000)". */
    override fun toString(): String {
        val format = NumberFormat.getInstance(Locale.US)
        return "+${format.format(gained)} §a[§6$level§a] §b(${format.format(current)}/${format.format(required)})"
    }
}

/**
 * Reads skill XP from the action bar: keeps the skill trackers and the custom skill display up to
 * date, shows "(current/required)" in place of Hypixel's percentage (Revert Exp Display), passes
 * the gain to the active pet, and reads the active pet and its XP from the tab list. Past level
 * 50 Hypixel shows no requirement, so the level and XP within it are worked out from
 * [XP_ABOVE_LEVEL_50].
 *
 * Ported from OpenExtras skyblock.skills.SkillGainTracker and LevelProgress.
 */
object SkillGainTracker : SlowTickListener {
    private val XP_ABOVE_LEVEL_50 = intArrayOf(4300000, 4600000, 4900000, 5200000, 5500000, 5800000, 6100000, 6400000, 6700000, 7000000)
    private val SKILL_PERCENT_PATTERN: Pattern = Pattern.compile("\\+(?<gained>[0-9,.]+) (?<skillName>[A-Za-z]+) \\((?<current>[0-9.,]+)%\\)")
    private val SKILL_PROGRESS_PATTERN: Pattern = Pattern.compile(
        "\\+(?<gained>[0-9,.]+) (?<skillName>[A-Za-z]+) (?<progress>\\((?<current>[0-9.,kM]+)/(?<total>[0-9.,kM]+)\\))",
    )
    private val TAB_PET_PATTERN: Pattern = Pattern.compile("§[0-9a-f]\\[Lvl (?<level>\\d+)] §r§(?<tierColor>[a-f0-9])(?<petName>(\\w|\\s)+)")
    private val TAB_PET_XP_PATTERN: Pattern = Pattern.compile("(?<curr>[\\d,.]+)/[\\d+,.]+[Mk]? XP")

    private var lastWorldJoinTime = -1L
    val lastGain = SkillGain()
    private var activeTracker: SkillXpTracker? = null

    init {
        TickDispatcher.register(this)
    }

    private val tracking: Boolean
        get() = OerConfig.showCustomSkillDisplay || OerConfig.showSkillTrackers || OerConfig.revertExpDisplay || OerConfig.showActivePet

    /** The XP orb sound between action bar updates adds another tick of the last gain. */
    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        if (!tracking) return
        if (event.soundName != "entity.experience_orb.pickup" || event.sound.volume != 0.5f) return
        val tracker = activeTracker ?: return
        val now = System.currentTimeMillis()
        if (now - tracker.lastUpdateTime < 3000L && now - tracker.lastTickTime > 500L) tracker.accumulate()
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (!tracking || event.type != 2.toByte()) return
        try {
            onActionBar(event)
        } catch (_: Exception) {
        }
    }

    private fun onActionBar(event: ClientChatReceivedEvent) {
        val cleanText = TextCompat.stripFormatting(TextCompat.unformattedText(event.message))
        var matcher = SKILL_PERCENT_PATTERN.matcher(cleanText)
        var progressShown = false
        var text: String
        if (matcher.find()) {
            text = matcher.group()
            val tracker = SkillType.fromName(matcher.group("skillName"))?.let { SkillXpTracker.BY_SKILL[it] }
            if (tracker != null) {
                val skill = tracker.skill
                val levelRequirement = tracker.levelRequirement
                val offset = matcher.group("current").replace(",", "").toDouble() * levelRequirement
                val gained = matcher.group("gained").replace(",", "").toDouble()
                val accumulated: Long
                if (offset != tracker.xpOffset) {
                    if (offset < tracker.xpOffset) tracker.level = tracker.level + 1
                    tracker.xpOffset = offset
                    accumulated = (gained + offset / 100.0).toLong()
                    tracker.accumulatedXp = accumulated
                    tracker.lastTickTime = System.currentTimeMillis()
                } else {
                    accumulated = tracker.accumulatedXp
                }
                tracker.xpPerTick = gained
                val replacement = "+${matcher.group("gained")} $skill (${HudRenderable.NUMBER_FORMAT.format(accumulated)}/" +
                    "${HudRenderable.NUMBER_FORMAT.format(levelRequirement)})"
                if (OerConfig.revertExpDisplay) {
                    event.message = TextCompat.fromLegacy(TextCompat.formattedText(event.message).replace(text, replacement))
                }
                text = replacement
                activeTracker = tracker
                tracker.markUpdated()
            }
        } else {
            matcher = SKILL_PROGRESS_PATTERN.matcher(cleanText)
            if (!matcher.find()) return
            text = matcher.group()
            progressShown = true
        }
        if (OerConfig.showActivePet) PetXpTracker.onSkillXpGained(text)
        if (!progressShown) matcher = SKILL_PROGRESS_PATTERN.matcher(text)
        if (!(progressShown || matcher.find()) || !text.startsWith("+") || !text.endsWith(")")) return
        val parts = text.replace(",", "").split(" ").toTypedArray()
        val required = Utils.parseAbbreviatedNumber(matcher.group("total").replace(",", ""))
        val tracker = SkillType.fromName(matcher.group("skillName"))?.let { SkillXpTracker.BY_SKILL[it] } ?: return
        val skill = tracker.skill
        tracker.onXpGain(parts)
        if (!OerConfig.showCustomSkillDisplay) return
        val current = Utils.parseAbbreviatedNumber(matcher.group("current").replace(",", ""))
        val gained = matcher.group("gained").replace(",", "").toDouble()
        if (required == 0.0 && tracker.level >= 50 && tracker.level != 60) {
            var level = 0
            var remainder = current
            while (level < XP_ABOVE_LEVEL_50.size && remainder >= XP_ABOVE_LEVEL_50[level]) remainder -= XP_ABOVE_LEVEL_50[level++]
            lastGain.set(gained, remainder, if (level == 10) 0.0 else XP_ABOVE_LEVEL_50[level].toDouble(), skill, 50 + level)
        } else {
            if (tracker.lastLevelRequirement != 0.0 && required != tracker.lastLevelRequirement) {
                tracker.lastLevelRequirement = required
                tracker.level = tracker.level + 1
            }
            lastGain.set(gained, current, required, skill, tracker.level)
        }
        // The custom display takes the XP part out of the action bar.
        var formatted = TextCompat.formattedText(event.message)
        formatted = formatted.replace(SKILL_PERCENT_PATTERN.pattern().toRegex(), "")
        formatted = formatted.replace(SKILL_PROGRESS_PATTERN.pattern().toRegex(), "")
        event.message = TextCompat.fromLegacy(formatted)
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        if (event.entity === Minecraft.getInstance().player && System.currentTimeMillis() - lastWorldJoinTime > 5000L) {
            lastWorldJoinTime = System.currentTimeMillis()
            SkillXpTracker.pauseAll()
        }
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase == TickEvent.Phase.START && OerConfig.autoPauseTimer && Minecraft.getInstance().gui.screen() != null) {
            SkillXpTracker.pauseAll()
        }
    }

    /** The tab list's "Pet:" widget: the active pet, its level, and its XP within the level. */
    override fun onTick() {
        if (!LocationTracker.onSkyblock || !OerConfig.showActivePet) return
        var afterPetHeader = false
        var pet: PetData? = null
        for (info in ScoreboardUtils.getSortedPlayerInfos()) {
            val playerName = ScoreboardUtils.getTabPlayerName(info)
            if (playerName.isEmpty()) continue
            val cleanText = Utils.stripFormatting(playerName)
            when {
                cleanText == "Pet:" -> afterPetHeader = true
                afterPetHeader -> {
                    afterPetHeader = false
                    val matcher = TAB_PET_PATTERN.matcher(playerName)
                    if (matcher.find()) {
                        val level = matcher.group("level").toInt()
                        pet = PetData.findByLevelNameRarity(level, matcher.group("tierColor"), matcher.group("petName"))
                        if (pet != null) {
                            if (pet.level != level) {
                                pet.petXp = 0.0
                                pet.lastPetXp = 0.0
                                pet.level = level
                                pet.recalculateXpBounds()
                            }
                            PetData.activePet = pet
                            pet.active = true
                        }
                    } else if (playerName.contains("selected")) {
                        pet = null
                        PetData.activePet?.active = false
                        PetData.activePet = null
                    }
                }
                pet != null -> {
                    if (!playerName.contains("MAX")) {
                        val matcher = TAB_PET_XP_PATTERN.matcher(cleanText)
                        if (matcher.find()) {
                            try {
                                val xp = matcher.group("curr").replace(",", "").toDouble()
                                val gained = xp - pet.petXp
                                pet.petXp = xp
                                pet.accPetXp = gained + pet.accPetXp
                                pet.recalculateMaxXp()
                            } catch (_: NumberFormatException) {
                            }
                        }
                    }
                    pet = null
                }
            }
        }
    }
}
