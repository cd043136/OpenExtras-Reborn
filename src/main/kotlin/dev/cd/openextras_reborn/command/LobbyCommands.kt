package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.util.IndexedStringSorter
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.service.LobbyRanking
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import java.io.PrintWriter

/** The CommandOutput.txt writer a ranking also prints to; OpenExtras's message if it can't be opened. */
private fun openCommandOutput(): PrintWriter? = try {
    PrintWriter(commandOutputFile.toFile(), "UTF-8")
} catch (_: Exception) {
    ChatUtils.sendError("Invalid Boss Name!")
    null
}

private fun estimatedRuntime(players: Int) {
    say("§bEstimated Runtime: §6§l" + (players * 0.75 + 5.0).toInt() + " seconds")
    say(LINE)
}

/** Each "value:name" line of [ranking] as "name - value", in chat and in [output]. Returns the sum of the values. */
private fun printRanking(ranking: Array<String>, output: PrintWriter, line: (name: String, value: String) -> String): Double {
    var total = 0.0
    for (entry in ranking) {
        val value = entry.substring(0, entry.indexOf(":"))
        val name = entry.substring(entry.indexOf(":") + 1)
        total += value.toDouble()
        val text = line(name, value)
        ChatUtils.addMessage(opensOutput(text))
        output.println(Utils.stripFormatting(text))
    }
    return total
}

/** The multi-player and lobby commands. Ported from OpenExtras SbeCommands. */
internal fun registerLobbyCommands() {
    OeCommands.command("pcheck", "pcheck", "Returns information on party\n\n§bMulti-Player Commands\n") {
        MiscFeatures.partyCheckRequested = true
        mc.execute { mc.player?.connection?.sendCommand("pl") }
        MiscFeatures.awaitingPartyList = true
    }

    OeCommands.command("purselb", "", "Returns purse information for entire lobby") {
        val running = Component.literal("Running /purselb").withStyle(ChatFormatting.GOLD)
        LobbyRanking.reset()
        say(LINE)
        ChatUtils.addMessage(running)
        val output = openCommandOutput() ?: return@command
        val players = LobbyRanking.lobbyPlayerUuids()
        estimatedRuntime(players.size)
        val ranking = IndexedStringSorter().sortByLeadingIndexSafe(LobbyRanking.rankByPurse(players))
        say(LINE)
        for (entry in ranking) {
            val value = entry.substring(0, entry.indexOf(":"))
            val name = entry.substring(entry.indexOf(":") + 1)
            val purse = when (value) {
                "-2" -> "Staff"
                "-1" -> "Key Throttled!"
                else -> formatNumber(value.toDouble())
            }
            val text = "§b$name - §6§l$purse"
            ChatUtils.addMessage(opensOutput(text))
            output.println(Utils.stripFormatting(text))
        }
        output.close()
        say(LINE)
    }

    OeCommands.command(
        "skillslb", "skillslb [NONE/skillName]", "Returns skill information for entire lobby",
        completions = completion { literal("minions", "farming", "mining", "combat", "foraging", "fishing", "enchanting", "alchemy") },
    ) { args ->
        when (args.size) {
            0 -> lobbySkillAverages()
            1 -> lobbySkill(args[0])
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "gxp", "", "Returns guild exp for guild members", defaultToSelf = true,
        completions = completion { player() },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        ChatUtils.addMessage(Component.literal("Running /gxp " + args[0]).withStyle(ChatFormatting.GOLD))
        LobbyRanking.reset()
        val output = PrintWriter(commandOutputFile.toFile(), "UTF-8")
        val guild = LobbyRanking.guildExp(args[0])
        if (!LobbyRanking.running) return@command
        if (guild == null) {
            say("§cInvalid Player Name!")
            return@command
        }
        if (guild[0].contains("ess\":tru")) {
            say("§c§lNot in a Guild!")
            return@command
        }
        val guildName = guild.removeAt(0)
        val ranking = IndexedStringSorter().sortByLeadingIndexSafe(guild)
        fun line(text: String) {
            ChatUtils.addMessage(opensOutput(text))
            output.println(text)
        }
        line("§a§l$guildName's XP Leaderboards:")
        var total = 0.0
        for (entry in ranking) {
            val value = entry.substring(0, entry.indexOf(":"))
            val name = entry.substring(entry.indexOf(":") + 1)
            total += value.toDouble()
            line("§a$name - §2§l" + formatNumber(value.toInt().toLong()))
        }
        line("§bTotal Guild XP Last 7 Days: §6§l" + formatNumber(total))
        line("§bAverage XP Per Player: §6§l" + formatNumber(total / ranking.size))
        line("§bNumber of Members: §6§l" + ranking.size)
        output.close()
    }

    OeCommands.command("reparty", "reparty", "Disbands and reparties players in current party") {
        if (!OerConfig.allowRepartyCommand) {
            ChatUtils.sendError("You do not have this option enabled!\n §cTurn this on in §a/oe §c-> §aQOL §c-> §a Use At Your Own Risk")
            return@command
        }
        if (RepartyHandler.isRunning) return@command
        RepartyHandler.start()
    }

    OeCommands.command("cmdstop", "", "Stops all running commands") {
        LobbyRanking.requestStop()
        ChatUtils.sendInfo("Stopped all running commands!")
    }

    OeCommands.command(
        "userlist", "userlist [NONE/add/remove]",
        "Allows the user to add to a whitelist or blacklist to auto rejoin parties. This is use at your own risk.",
        completions = completion {
            literal("add") { player() }
            literal("remove") { oneOf({ OerConfig.autoRejoinList }) }
        },
    ) { args ->
        val list = OerConfig.autoRejoinList
        when {
            args.isEmpty() -> ChatUtils.addMessage(legacy(OpenExtrasReborn.CHAT_PREFIX + list.toString()))
            args[0] == "remove" && args.size == 2 -> {
                val name = args[1].lowercase()
                if (list.remove(name)) {
                    ChatUtils.sendInfo("Removed $name from the list")
                    ConfigManager.save()
                } else {
                    ChatUtils.sendInfo("$name is not in the list!")
                }
            }
            args[0] == "add" && args.size == 2 -> {
                val name = args[1].lowercase()
                if (list.contains(name)) {
                    ChatUtils.sendInfo("$name is already in the list!")
                } else {
                    list.add(name)
                    ChatUtils.sendInfo("Added $name to the list")
                    ConfigManager.save()
                }
            }
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "streamhide", "streamhide [on/off/CUSTOM_TAG]",
        "Allows for hiding of server tag on scoreboard (allows custom tags!)",
        completions = completion {
            literal("on", "off")
            placeholder("customTag")
        },
    ) { args ->
        when {
            args.isEmpty() -> CachedData.streamHideEnabled = !CachedData.streamHideEnabled
            args.size != 1 -> throw CommandUsageException()
            args[0] == "on" -> {
                CachedData.streamHideEnabled = true
                CachedData.streamHideTag = ""
            }
            args[0] == "off" -> CachedData.streamHideEnabled = false
            else -> {
                CachedData.streamHideEnabled = true
                CachedData.streamHideTag = args[0]
            }
        }
        if (CachedData.streamHideEnabled) {
            ChatUtils.sendInfo("StreamHider is active")
        } else {
            ChatUtils.sendInfo("StreamHider is inactive and will be updated on next lobby swap")
        }
    }
}

/** /skillslb without a skill: everyone's skill average. */
private fun lobbySkillAverages() {
    say(LINE)
    say("§6Running /skillslb")
    LobbyRanking.reset()
    val output = openCommandOutput() ?: return
    val players = LobbyRanking.lobbyPlayerUuids()
    estimatedRuntime(players.size)
    val ranking = IndexedStringSorter().sortByLeadingIndexSafe(LobbyRanking.rankBySkillAverage(players))
    say(LINE)
    say("§2Lobby Skill Levels:")
    output.println("Lobby Skill Levels:")
    val total = printRanking(ranking, output) { name, value -> "§a$name - §2§l$value" }
    // As in OpenExtras, an empty lobby's "NaN" is too short to cut and fails the command.
    val average = "§bAverage Skill Level: §6§l" + (total / ranking.size).toString().substring(0, 5)
    ChatUtils.addMessage(opensOutput(average))
    output.println(Utils.stripFormatting(average))
    val count = "§bNumber of Players: §6§l" + ranking.size
    ChatUtils.addMessage(opensOutput(count))
    say(LINE)
    output.println(Utils.stripFormatting(count))
    output.close()
}

private val SKILLS_BY_NAME = listOf("minions", "farming", "mining", "combat", "foraging", "fishing", "enchanting", "alchemy")

/** /skillslb with a skill: everyone's level in it (the minions "skill" is unique minions crafted). */
private fun lobbySkill(skillName: String) {
    val running = Component.literal("Running /skillslb for Skill: $skillName").withStyle(ChatFormatting.GOLD)
    LobbyRanking.reset()
    say(LINE)
    ChatUtils.addMessage(running)
    val players = LobbyRanking.lobbyPlayerUuids()
    val output = openCommandOutput() ?: return
    estimatedRuntime(players.size)
    val skill = SKILLS_BY_NAME.indexOfFirst { it.equals(skillName, ignoreCase = true) }
    if (skill < 0) {
        output.close()
        ChatUtils.sendError("Invalid Skill!")
        return
    }
    val ranking = IndexedStringSorter().sortByLeadingIndexSafe(LobbyRanking.rankBySkill(players, skill))
    say(LINE)
    say("§2Lobby's $skillName Skill Levels:")
    output.println("Lobby's $skillName Skill Levels:")
    val total = printRanking(ranking, output) { name, value -> "§a$name - §2§l$value" }
    var average = (total / ranking.size).toString()
    try {
        average = average.substring(0, 5)
    } catch (_: Exception) {
    }
    val averageText = "§bAverage $skillName Skill Level: §6§l$average"
    say(LINE)
    ChatUtils.addMessage(opensOutput(averageText))
    output.println(Utils.stripFormatting(averageText))
    val count = "§bNumber of Players: §6§l" + ranking.size
    ChatUtils.addMessage(opensOutput(count))
    say(LINE)
    output.println(Utils.stripFormatting(count))
    output.close()
}
