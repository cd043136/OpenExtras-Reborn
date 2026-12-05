package dev.cd.openextras_reborn.service

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.SkillLevel
import dev.cd.openextras_reborn.common.data.SlayerLevel
import dev.cd.openextras_reborn.common.data.WeightBreakdown
import dev.cd.openextras_reborn.common.exceptions.HttpResponseCodeException
import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.client.Minecraft
import java.util.Timer
import java.util.TimerTask
import java.util.TreeMap

/**
 * Looks up every player of the lobby (or a guild) one by one and returns "value:name" lines for
 * the ranking commands. A lookup stops early once [requestStop] is called; [reset] must be called
 * before starting one. Some rankings skip the first player in the list, as in OpenExtras.
 *
 * Ported from OpenExtras service.HypixelApi (lobby rankings), CommandCancellation and
 * LobbySkillLookupTask.
 */
object LobbyRanking {
    /** OpenExtras's CommandCancellation flag: lookups only go on while this is true. */
    @Volatile
    var running = false
        private set

    fun reset() {
        running = true
    }

    fun requestStop() {
        running = false
    }

    /** Undashed UUIDs of the tab list's players, without Hypixel's "!" placeholder entries. */
    fun lobbyPlayerUuids(): ArrayList<String> {
        val uuids = ArrayList<String>()
        val connection = Minecraft.getInstance().connection ?: return uuids
        for (info in connection.onlinePlayers) {
            val profile = info.profile
            if (!profile.name().contains("!")) uuids.add(profile.id().toString().replace("-", ""))
        }
        return uuids
    }

    /** Purse of each player ("-1" without a profile), one every 500 ms. */
    fun rankByPurse(uuids: List<String>): ArrayList<String> {
        val lines = ArrayList<String>()
        try {
            for (uuid in uuids) {
                if (!running) return lines
                val profile = HypixelApi.fetchSelectedProfile(uuid)
                if (profile == null) {
                    lines.add("-1:" + HypixelApi.fetchUsername(uuid))
                } else {
                    val purse = ProfileStats.purseText(profile, uuid)
                    lines.add(purse + ":" + HypixelApi.fetchUsername(uuid))
                }
                Thread.sleep(500L)
            }
        } catch (_: Exception) {
        }
        return lines
    }

    /** Skill average of each player ("-1" without farming), one every 400 ms. */
    fun rankBySkillAverage(uuids: List<String>): ArrayList<String> {
        val lines = ArrayList<String>()
        try {
            for (uuid in uuids) {
                if (!running) return lines
                lines.add(skillAverageLine(uuid))
                Thread.sleep(400L)
            }
        } catch (_: Exception) {
        }
        return lines
    }

    /** As [rankBySkillAverage], from the second player, without pauses; an error ends it with an exception. */
    fun rankBySkillTotal(uuids: List<String>): ArrayList<String> {
        val lines = ArrayList<String>()
        for (uuid in uuids.drop(1)) {
            if (!running) return lines
            lines.add(skillAverageLine(uuid))
        }
        return lines
    }

    private fun skillAverageLine(uuid: String): String {
        val profile = HypixelApi.fetchSelectedProfile(uuid)
        val skills = ProfileStats.skills(profile, uuid)
        val name = HypixelApi.fetchUsername(uuid)
        return if (skills[0]!!.levelValue == 0.0) {
            "-1:$name"
        } else {
            Utils.truncate(SkillLevel.averageLevel(*skills.requireNoNulls()).toString(), 5) + ":" + name
        }
    }

    /** Weight of each player from the second; weights are always empty now (see [HypixelApi.calculateWeight]). */
    fun rankByWeight(uuids: List<String>): Map<WeightBreakdown, String> {
        val weights = TreeMap<WeightBreakdown, String>()
        for (uuid in uuids.drop(1)) {
            if (!running) return weights
            val name = HypixelApi.fetchUsername(uuid)
            try {
                val profile = HypixelApi.fetchSelectedProfile(uuid)
                val skills = ProfileStats.skills(profile, uuid)
                val slayers = ProfileStats.slayers(profile, uuid)
                val catacombsXp = ProfileStats.catacombsXp(profile, uuid)
                val weight = HypixelApi.calculateWeight(profile, uuid, skills, slayers, catacombsXp)
                weights[weight] = name
                OpenExtrasReborn.LOGGER.info("Player: " + name + " with: " + weight.totalText)
            } catch (_: Exception) {
                weights[WeightBreakdown()] = name
            }
        }
        return weights
    }

    /** One skill achievement of each player (see [HypixelApi.fetchSkillAchievement]), one every 400 ms. */
    fun rankBySkill(uuids: List<String>, skill: Int): ArrayList<String> {
        val lines = ArrayList<String>()
        try {
            for (uuid in uuids) {
                if (!running) return lines
                val value = HypixelApi.fetchSkillAchievement(uuid, skill).toString()
                lines.add(value + ":" + HypixelApi.fetchUsername(uuid))
                Thread.sleep(400L)
            }
        } catch (_: Exception) {
        }
        return lines
    }

    /** As [rankBySkill], from the second player, without pauses; an error ends it with an exception. */
    fun rankBySkillFromSecond(uuids: List<String>, skill: Int): ArrayList<String> {
        val lines = ArrayList<String>()
        for (uuid in uuids.drop(1)) {
            if (!running) return lines
            val value = HypixelApi.fetchSkillAchievement(uuid, skill).toString()
            lines.add(value + ":" + HypixelApi.fetchUsername(uuid))
        }
        return lines
    }

    /** Total slayer XP of each player from the second ("0" without a profile). */
    fun rankBySlayer(uuids: List<String>): ArrayList<String> {
        val lines = ArrayList<String>()
        for (uuid in uuids.drop(1)) {
            if (!running) return lines
            val profile = HypixelApi.fetchSelectedProfile(uuid)
            val slayers = ProfileStats.slayers(profile, uuid)
            val name = HypixelApi.fetchUsername(uuid)
            lines.add(if (slayers == null) "0:$name" else SlayerLevel.sumXpText(*slayers) + ":" + name)
        }
        return lines
    }

    /** One slayer's XP of each player from the second (see [HypixelApi.fetchSlayer]). */
    fun rankBySlayerType(uuids: List<String>, slayer: Int): ArrayList<String> {
        val lines = ArrayList<String>()
        for (uuid in uuids.drop(1)) {
            if (!running) return lines
            val level = HypixelApi.fetchSlayer(uuid, slayer)
            val name = HypixelApi.fetchUsername(uuid)
            lines.add(if (level == null) "0:$name" else level.xpText + ":" + name)
        }
        return lines
    }

    /**
     * The guild of [playerName]: its name, then "weekly guild XP:name" per member. Read from the
     * reply's text rather than as JSON, as OpenExtras did; null if the player is unknown or the
     * lookup was stopped.
     */
    fun guildExp(playerName: String): ArrayList<String>? {
        val uuid = HypixelApi.fetchUuid(playerName)
        val lines = ArrayList<String>()
        try {
            var text = HypixelApi.hypixelGet(HypixelApi.guildUrl(uuid))?.lines()?.joinToString("") ?: ""
            var start = text.indexOf("name\"") + 7
            var end = text.indexOf(",", start) - 1
            lines.add(text.substring(start, end))
            start = text.indexOf("uuid") + 7
            end = text.indexOf("\",", start)
            while (start != 6) {
                if (!running) return null
                var total = 0
                val name = HypixelApi.fetchUsername(text.substring(start, end))
                start = text.indexOf("expHistory", end)
                end = text.indexOf("{", start)
                while (true) {
                    start = text.indexOf(":", end) + 1
                    end = text.indexOf(",\"", start)
                    if (end - start <= 10 && text.indexOf("}", start) - start >= 8) {
                        end = text.indexOf(",\"", start)
                        total += text.substring(start, end).toInt()
                        continue
                    }
                    end = text.indexOf("}", start)
                    total += text.substring(start, end).toInt()
                    break
                }
                lines.add("$total:$name")
                text = text.substring(end)
                start = text.indexOf("uuid") + 7
                end = text.indexOf("\",", start)
            }
            return lines
        } catch (_: HttpResponseCodeException) {
            return lines
        } catch (_: Exception) {
            return lines
        }
    }

    /**
     * Each player's skill levels ("level:name" per skill, or one "-1:name"), one player every
     * 550 ms on a timer; the returned list fills as the lookups finish. An error ends the timer.
     */
    fun scheduleSkillLookups(uuids: List<String>): ArrayList<Array<String>> {
        val results = ArrayList<Array<String>>()
        Timer().schedule(
            object : TimerTask() {
                var index = 0

                override fun run() {
                    if (index > uuids.size - 1) {
                        cancel()
                        return
                    }
                    val uuid = uuids[index]
                    val profile = HypixelApi.fetchSelectedProfile(uuid)
                    val skills = ProfileStats.skills(profile, uuid)
                    val name = HypixelApi.fetchUsername(uuid)
                    if (skills[0]!!.levelValue == 0.0) {
                        results.add(arrayOf("-1:$name"))
                    } else {
                        results.add(Array(skills.size) { skills[it]!!.levelValue.toString() + ":" + name })
                    }
                    index++
                }
            },
            0L,
            550L,
        )
        return results
    }
}
