package dev.cd.openextras_reborn.common.data

import com.google.gson.JsonElement
import java.text.NumberFormat
import java.util.Locale

/**
 * A skill's level from its total XP (or just a level, for "level only" API data), with the texts
 * OpenExtras showed: the level padded to 5 characters, its coloured form and the progress line.
 * Farming's cap is 50 plus the profile's Farming level cap upgrade; Mining, Enchanting, Combat
 * and Taming go to 60, the rest to 50.
 *
 * Ported from OpenExtras common.data.SkillLevel.
 */
class SkillLevel private constructor(val skill: SkillType?, val levelOnly: Boolean) {
    var level = 0
        private set
    private var totalXp = 0.0
    private var levelCap = 0
    var progressXp = 0.0
        private set
    var exactLevel = 0.0
        private set
    var maxed = false
        private set
    var progressText: String? = null
        private set

    constructor(skill: SkillType, json: JsonElement?, levelOnly: Boolean) : this(skill, levelOnly) {
        if (levelOnly) {
            level = json?.asInt ?: 0
            progressText = "§6N/A"
            return
        }
        if (json == null) return
        totalXp = json.asDouble
        calculateLevel()
        buildProgressText()
    }

    constructor(skill: SkillType, json: JsonElement?, levelCap: Int) : this(skill, false) {
        if (json == null) return
        this.levelCap = levelCap
        totalXp = json.asDouble
        calculateLevel()
        buildProgressText()
    }

    /** Catacombs, from its total XP. */
    constructor(totalXp: Double) : this(SkillType.CATACOMBS, false) {
        exactLevel = XpTables.xpToCatacombsLevel(totalXp)
        level = exactLevel.toInt()
        this.totalXp = totalXp
        val table = XpTables.CATACOMBS
        progressText = if (level >= 50) {
            "§a[§6%,.2f§a/§d%s§a]".format(this.totalXp - table[49], NUMBER_FORMAT.format((level - 50 + 1) * 200000000L))
        } else {
            "§a[§6%,.2f§a/§d%s§a]".format(this.totalXp - table[level - 1], NUMBER_FORMAT.format(table[level] - table[level - 1]))
        }
    }

    constructor() : this(null, false)

    val cappedLevel: Double get() = minOf(50.0, exactLevel)

    /** The level for averages: the plain level for "level only" data, otherwise the exact level. */
    val levelValue: Double get() = if (levelOnly) level.toDouble() else exactLevel

    /** [levelValue] cut or zero-padded to 5 characters, e.g. "12.34", "5.000". */
    val paddedLevel: String
        get() {
            val text = levelValue.toString()
            return if (text.length > 5) text.substring(0, 5) else text.padEnd(5, '0')
        }

    /** [paddedLevel] coloured: grey for "level only", gold when maxed, otherwise teal and aqua. */
    val levelText: String
        get() {
            val text = paddedLevel
            if (maxed) return if (levelOnly) "§7§l$text" else "§6§l$text"
            if (!text.contains(".")) return ""
            if (levelOnly) return "§7§l$text"
            val parts = text.split(".")
            return "§3§l" + parts[0] + "§b." + parts[1]
        }

    val xpForNextLevel: Int
        get() {
            val current = exactLevel.toInt()
            return if (current < 60) XpTables.SKILL[current + 1] - XpTables.SKILL[current] else 0
        }

    private fun calculateLevel() {
        val table = XpTables.SKILL
        val index = table.count { totalXp >= it } - 1
        progressXp = totalXp - table[index]
        val exact = { index + progressXp / (table[index + 1].toDouble() - table[index]) }
        val cap = when {
            skill == SkillType.FARMING -> 50 + levelCap
            skill in SIXTY_CAP_SKILLS -> 60
            else -> 50
        }
        if (index < cap) {
            exactLevel = exact()
        } else {
            maxed = true
            exactLevel = cap.toDouble()
        }
    }

    private fun buildProgressText() {
        val table = XpTables.SKILL
        if (maxed) {
            progressXp = totalXp - when {
                skill == SkillType.FARMING -> table[50 + levelCap]
                skill in SIXTY_CAP_SKILLS -> table[60]
                else -> table[50]
            }
            progressText = "§6MAXED OUT!\n§e" + NUMBER_FORMAT.format(progressXp) + "§6/§e0"
            return
        }
        val whole = exactLevel.toInt()
        val percent = (exactLevel * 100.0 - whole * 100).toInt()
        val bar = StringBuilder("-".repeat(20))
        bar.insert(Math.round(percent / 5.0).toInt(), "§f").insert(0, "§2")
        val xpText = NUMBER_FORMAT.format(progressXp).substringBefore('.')
        progressText = "§7Progress to Level " + (whole + 1) + ": §e" + paddedLevel.split(".")[1] + "%\n" +
            bar + " §e" + xpText + "§6/§e" +
            NUMBER_FORMAT.format((table[(exactLevel + 1.0).toInt()] - table[whole]).toLong())
    }

    companion object {
        private val SIXTY_CAP_SKILLS =
            setOf(SkillType.FARMING, SkillType.MINING, SkillType.ENCHANTING, SkillType.COMBAT, SkillType.TAMING)
        private val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

        /** The average [levelValue] of exactly 9 skills; 0 for any other count. */
        fun averageLevel(vararg skills: SkillLevel): Double =
            if (skills.size != 9) 0.0 else skills.sumOf { it.levelValue } / 9.0
    }
}
