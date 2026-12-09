package dev.cd.openextras_reborn.command

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.CopyNotifyClickEvent
import dev.cd.openextras_reborn.common.data.SkillLevel
import dev.cd.openextras_reborn.common.data.SlayerLevel
import dev.cd.openextras_reborn.common.data.TrackedClickEvent
import dev.cd.openextras_reborn.common.data.XpTables
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.exceptions.InvalidProfileNameException
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.tracker.TrophyFish
import dev.cd.openextras_reborn.common.tracker.TrophyFishTracker
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.screens.menus.ViewOnlyChestScreen
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.service.InventoryViewer
import dev.cd.openextras_reborn.service.ProfileStats
import dev.cd.openextras_reborn.skyblock.skills.mining.CrystalData
import dev.cd.openextras_reborn.skyblock.skills.mining.GemstoneType
import dev.cd.openextras_reborn.skyblock.skills.mining.PowderData
import net.minecraft.ChatFormatting
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import java.net.URI

private val SKILL_NAMES = listOf("Farming", "Mining", "Combat", "Foraging", "Fishing", "Enchanting", "Alchemy", "Taming", "Carpentry")
private val SLAYER_NAMES = listOf("Zombie", "Spider", "Wolf", "Enderman", "Blaze", "Vampire")

/** The inventory of the last /player lookup, which its "Click Here" line (/displayinv) opens. */
private var inventoryViewer: ViewOnlyChestScreen? = null

/** "[username] [profileName]": one or two arguments. */
private fun requireNameAndProfile(args: Array<String>) {
    if (args.size != 1 && args.size != 2) throw CommandUsageException()
}

/** The profile named by the second argument, or the selected one. */
private fun profileFor(uuid: String, args: Array<String>): JsonObject =
    (if (args.size == 2) HypixelApi.fetchProfileByName(uuid, args[1]) else HypixelApi.fetchSelectedProfile(uuid))
        ?: throw InvalidProfileNameException()

/** "12,345.6" with the decimals in grey bold, as the wealth lines show money. */
private fun greyDecimals(text: String): String {
    if (!text.contains(".")) return text
    val parts = text.split(".", limit = 2)
    return parts[0] + "§7§l." + parts[1]
}

private fun levelLine(text: String, level: SkillLevel): MutableComponent =
    withHover(text + Utils.truncate(level.exactLevel.toString(), 5), level.progressText ?: "")

/** "1] value" lines under [title], without the last line break: a floor-by-floor hover. */
private fun floorList(title: String, count: Int, value: (Int) -> String): String {
    val builder = StringBuilder(title)
    for (i in 0 until count) builder.append("§e").append(i + 1).append("] §a").append(value(i)).append("\n")
    return builder.substring(0, builder.length - 1)
}

/** The player-lookup commands. Ported from OpenExtras SbeCommands. */
internal fun registerProfileCommands() {
    OeCommands.command(
        "wealth", "wealth [username]", "Returns banking and purse info for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val rank = HypixelApi.fetchFormattedRank(uuid)
        val profile = profileFor(uuid, args)
        val bankText = ProfileStats.bankText(profile)
        val bank = greyDecimals(if (bankText == "Banking Api Off") bankText else formatNumber(bankText.toDouble()))
        val purse = greyDecimals(formatNumber(ProfileStats.purseText(profile, uuid).toDouble()))
        say(LINE)
        say("§b§bWealth for: $rank")
        say("§bBank: §6§l$bank")
        say("§bPurse: §6§l$purse")
        say(LINE)
    }

    OeCommands.command(
        "cata", "cata [username]", "Returns catacombs data for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val profile = profileFor(uuid, args)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        val catacombs = ProfileStats.catacombsLevel(profile, uuid)!!
        val classes = ProfileStats.dungeonClassLevels(profile, uuid)!!
        val floors = ProfileStats.floorCompletions(profile, uuid, true)!!
        val masterFloors = ProfileStats.masterFloorCompletions(profile, uuid, true)!!
        val fastestS = ProfileStats.fastestFloorTimes(profile, uuid, 1, false)!!
        val fastestSPlus = ProfileStats.fastestFloorTimes(profile, uuid, 2, false)!!
        val masterS = ProfileStats.fastestFloorTimes(profile, uuid, 1, true)!!
        val masterSPlus = ProfileStats.fastestFloorTimes(profile, uuid, 2, true)!!
        val perks = ProfileStats.essencePerksText(profile, uuid)
        val secrets = HypixelApi.fetchSecretsFound(uuid)

        say(LINE)
        say("§b Data For: $rank")
        ChatUtils.addMessage(levelLine("§d ☠ Cata Level: §e", catacombs))
        say("")
        val classAverage = classes.take(5).sumOf { it.cappedLevel } / 5.0
        say("§2 ⚛ Class Average: §e" + Utils.truncate(classAverage.toString(), 5))
        ChatUtils.addMessage(levelLine("§6 ☣ Archer Level: §e", classes[0]))
        ChatUtils.addMessage(levelLine("§c ⚔ Berserk Level: §e", classes[3]))
        ChatUtils.addMessage(levelLine("§a ❤ Healer Level: §e", classes[1]))
        ChatUtils.addMessage(levelLine("§b ✎ Mage Level: §e", classes[2]))
        ChatUtils.addMessage(levelLine("§7 ❈ Tank Level: §e", classes[4]))
        say("")
        ChatUtils.addMessage(withHover("§b Floor Completions: §7(Hover)", floorList("§cCompletions:\n", floors.size) { formatNumber(floors[it].toLong()) }))
        // The normal floors' fastest times are listed for as many floors as have completion counts.
        ChatUtils.addMessage(withHover("§b Fastest §6S  §bCompletions: §7(Hover)", floorList("§cS:\n", floors.size) { fastestS[it] }))
        ChatUtils.addMessage(withHover("§b Fastest §6S+ §bCompletions: §7(Hover)", floorList("§cS+:\n", floors.size) { fastestSPlus[it] }))
        say("")
        say("§4 --Master Mode--")
        ChatUtils.addMessage(
            withHover("§b Floor §bCompletions: §7(Hover)", floorList("§4Master §cCompletions:\n", masterFloors.size) { formatNumber(masterFloors[it].toLong()) }),
        )
        ChatUtils.addMessage(withHover("§b Fastest §6S  §bCompletions: §7(Hover)", floorList("§cS:\n", masterS.size) { masterS[it] }))
        ChatUtils.addMessage(withHover("§b Fastest §6S+ §bCompletions: §7(Hover)", floorList("§cS+:\n", masterSPlus.size) { masterSPlus[it] }))
        say("§a Total Secrets Found: §e$secrets")
        ChatUtils.addMessage(withHover(" §8Wither Perks: §7(Hover)", perks.toString()))
        say(LINE)
    }

    OeCommands.command(
        "crimson", "crimson [username]", "Returns crimson isle data for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        if (args.size != 1 && args.size != 2) return@command
        val uuid = HypixelApi.fetchUuid(args[0])
        val profile = profileFor(uuid, args)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        val kuudra = ProfileStats.kuudraCompletions(profile, uuid)
        val dojo = ProfileStats.dojoScores(profile, uuid)
        val reputation = ProfileStats.factionReputationText(profile, uuid)

        val tiers = listOf("§aBasic", "§eHot", "§6Burning", "§cFiery", "§4Infernal")
        val kuudraText = StringBuilder()
        for ((i, tier) in tiers.withIndex()) {
            kuudraText.append(" ").append(tier).append(": §b").append(formatNumber(kuudra[i].toLong()))
                .append(" §c[§d").append(kuudra[i + tiers.size]).append("§c]\n")
        }

        val tests = listOf("Force", "Stamina", "Mastery", "Discipline", "Swiftness", "Control", "Tenacity")
        val dojoText = StringBuilder()
        var dojoTotal = 0
        for ((i, score) in dojo.withIndex()) {
            dojoTotal += score
            val (color, grade) = when {
                score >= 1000 -> "6" to "S"
                score >= 800 -> "d" to "A"
                score >= 600 -> "9" to "B"
                score >= 400 -> "a" to "C"
                score == 0 -> "c" to "N/A"
                else -> "a" to if (score >= 200) "D" else "F"
            }
            dojoText.append(" §").append(color).append(tests[i]).append("§f: §").append(color).append(grade)
                .append(" §8(").append(formatNumber(score.toLong())).append(")\n")
        }
        val belt = when {
            dojoTotal >= 7000 -> "§8Black"
            dojoTotal >= 6000 -> "§6Brown"
            dojoTotal >= 4000 -> "§9Blue"
            dojoTotal >= 2000 -> "§aGreen"
            dojoTotal >= 1000 -> "§eYellow"
            else -> "§fWhite"
        }

        say(LINE)
        say("§b Data For: $rank")
        say("")
        say("§d Kuudra Runs:")
        ChatUtils.addMessage(kuudraText)
        say("§d Dojo Points:")
        say(" $belt§f: §7" + formatNumber(dojoTotal.toLong()))
        ChatUtils.addMessage(dojoText)
        ChatUtils.addMessage(reputation)
        say(LINE)
    }

    OeCommands.command(
        "trophyfish", "trophyfish [import/PLAYER_NAME]", "Returns information on trophy fishing loot",
        defaultToSelf = true,
        completions = completion {
            literal("import")
            player()
        },
    ) { args ->
        if (args.isEmpty()) throw CommandUsageException()
        val importing = args[0] == "import"
        val name = if (importing) mc.player!!.gameProfile.name() else args[0]
        val uuid = HypixelApi.fetchUuid(name)
        val profile = HypixelApi.fetchSelectedProfile(uuid)
        if (profile == null) {
            ChatUtils.sendError("Unable to grab profile.")
            return@command
        }
        val json = profile.getAsJsonObject("members").getAsJsonObject(uuid).getAsJsonObject("trophy_fish")
        if (json == null) {
            ChatUtils.sendError("Unable to grab trophy fish data.")
            return@command
        }
        val tierColors = listOf("8", "7", "6", "b")
        val tierNames = listOf("bronze", "silver", "gold", "diamond")
        val text = StringBuilder()
        var total = 0L
        val missing = ArrayList<TrophyFish>()
        for (fish in TrophyFish.entries.reversed()) {
            if (!json.has(fish.apiName)) {
                missing.add(fish)
                // Every lookup clears the tracked catches of fish the player has none of, as in OpenExtras.
                for (tier in 0 until 4) {
                    fish.caught[tier] = false
                    fish.count[tier] = 0
                }
                continue
            }
            val tiers = StringBuilder()
            var fishTotal = 0
            for (tier in 0 until 4) {
                val key = fish.apiName + "_" + tierNames[tier]
                val count = if (json.has(key)) json.get(key).asInt else 0
                fishTotal += count
                if (importing) {
                    fish.caught[tier] = count != 0
                    fish.count[tier] = count
                }
                tiers.append("§").append(tierColors[tier]).append(formatNumber(count.toLong())).append("§f-")
            }
            tiers.setLength(tiers.length - 3)
            text.append(fish.rarity.chatColor.toString()).append(fish.catchName)
                .append(" §7(").append(formatNumber(fishTotal.toLong())).append(")§f: ").append(tiers).append("\n")
            total += fishTotal
        }
        if (importing) {
            TrophyFish.sortList()
            DataFileManager.save(TrophyFishTracker)
            ChatUtils.sendInfo("Imported trophy fishing data.")
            return@command
        }
        for (fish in missing) text.append(fish.rarity.chatColor.toString()).append(fish.catchName).append("§c - NOT FOUND\n")
        text.append("§bTotal Fish: §e§l").append(formatNumber(total))
        val rank = HypixelApi.fetchFormattedRank(uuid)
        say(LINE)
        say("§b§bData for: $rank")
        ChatUtils.addMessage(text)
        say(LINE)
    }

    OeCommands.command("getkey", "", "Returns your Hypixel API Key") { args ->
        if (args.isNotEmpty()) throw CommandUsageException()
        val key = PersistentValues.apiKey ?: return@command
        // OpenExtras replaced the key's hover style with the click one, so only the click is left.
        val keyText = legacy("§3§k$key").withStyle { it.withClickEvent(CopyNotifyClickEvent(Utils.stripFormatting(key)).clickEvent) }
        ChatUtils.addMessage(legacy("§eHypixel Api Key: §7(Hover)").append(keyText))
    }

    OeCommands.command(
        "ginfo", "ginfo [playerName]", "Returns guild data for a player\n\n§bSkyblock Commands:\n",
        defaultToSelf = true,
        completions = completion { player() },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        val uuid = HypixelApi.fetchUuid(args[0])
        val response = HypixelApi.fetchGuild(uuid)
        if (response == null) {
            say("§cAn Error Occurred")
            return@command
        }
        if (response.get("guild").isJsonNull) {
            val rank = HypixelApi.fetchFormattedRank(uuid)
            say(LINE)
            say("§b$rank is not in a Guild!")
            say(LINE)
            return@command
        }
        val guild = response.getAsJsonObject("guild")
        val guildName = guild.get("name").asString
        for (element in guild.getAsJsonArray("members")) {
            val member = element.asJsonObject
            if (member.get("rank").asString != "Guild Master") continue
            val master = HypixelApi.fetchFormattedRank(member.get("uuid").asString)
            val rank = HypixelApi.fetchFormattedRank(uuid)
            say(LINE)
            say("§bGuild Data for: $rank")
            say("§bGuild: §a$guildName")
            say("§bGuild Master: §a$master")
            say(LINE)
            break
        }
    }

    OeCommands.command(
        "ms", "ms [username]", "Returns fishing and mining milestones data for player",
        alias = "milestones", defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val milestones = ProfileStats.petMilestones(profileFor(uuid, args), uuid)!!
        say(LINE)
        milestones.forEachIndexed { i, line -> say((if (i == 0) "§c" else "§b") + line) }
        say(LINE)
    }

    OeCommands.command(
        "sbpets", "sbpets [username]", "Returns information on pets for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val profile = profileFor(uuid, args)
        val pets = ProfileStats.petSummary(profile, uuid)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        if (pets == null) {
            say(LINE)
            say("§cInvalid Player Name!")
            say(LINE)
            return@command
        }
        if (pets.firstOrNull() == "Staff") {
            say(LINE)
            say("§cInvalid Name or Player is Staff!")
            say(LINE)
            return@command
        }
        say(LINE)
        say("§b§bPet Data for: $rank")
        for (line in pets) ChatUtils.addMessage(petLine(line))
        say(LINE)
    }

    OeCommands.command(
        "sbhotm", "sbhotm [username] <profile>", "Returns information on a player's Heart of the Mountain.",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val miningCore = ProfileStats.miningCore(profileFor(uuid, args), uuid)
        if (miningCore == null) {
            ChatUtils.sendError("Unable to find Heart of the Mountain stats for this player.")
            return@command
        }
        val level = ProfileStats.hotmLevelText(miningCore)
        val perks = StringBuilder()
        ProfileStats.hotmNodes(miningCore).forEach { (node, nodeLevel) -> perks.append("§a").append(node).append("§f: §3").append(nodeLevel).append("\n") }
        perks.setLength(perks.length - 1)

        val crystals = CrystalData.of(miningCore)
        val crystalText = StringBuilder()
        for (type in GemstoneType.entries.take(7)) {
            crystalText.append(" §3- ").append(type.color).append(type.displayName)
            if (type != GemstoneType.RUBY && type != GemstoneType.JASPER) {
                crystalText.append(" (").append(formatNumber(crystals.getPlaced(type))).append(")")
            }
            crystalText.append("§3 - §").append(if (crystals.isFound(type)) "aFound!" else "cNot Found!").append("\n")
        }
        crystalText.append(" §3- §cTotal Runs: §a").append(formatNumber(crystals.nucleusRuns))

        val powder = PowderData(miningCore)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        say(LINE)
        say("§bHOTM Data for: $rank")
        say(level)
        ChatUtils.addMessage(legacy("§2Tree Perks: ").append(withHover("§7(Hover)", perks.toString())))
        say("§dCrystals:")
        say(crystalText.toString())
        say("§aPowder §6[§aAvailable§6/§bTotal§6]§a:")
        say(
            " §3- §2Mithril: §6[§a" + formatNumber(powder.mithril) + "§6/§b" + formatNumber(powder.totalMithril) +
                "§6]\n §3- §dGemstone: §6[§a" + formatNumber(powder.gemstone) + "§6/§b" + formatNumber(powder.totalGemstone) + "§6]",
        )
        say(LINE)
    }

    OeCommands.command(
        "targetpractice", "targetpractice [username] <profile>", "Returns a player's fastest target practice time.",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val profile = profileFor(uuid, args)
        val time = try {
            profile.getAsJsonObject("members").getAsJsonObject(uuid).get("fastest_target_practice").asDouble
        } catch (_: Exception) {
            0.0
        }
        say(LINE)
        say("§aBest Time: " + if (time == 0.0) "?" else time.toString() + "s")
        say(LINE)
    }

    OeCommands.command(
        "essence", "essence [username] <profile>", "Returns a player's dungeon essence values.",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val profile = profileFor(uuid, args)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        val member = profile.getAsJsonObject("members").getAsJsonObject(uuid)
        // OpenExtras only read the essence while the inventory API was on.
        if (!member.has("inv_contents")) {
            say(LINE)
            ChatUtils.sendError("Inventory API not enabled for: $rank!")
            say(LINE)
            return@command
        }
        fun essence(type: String): String =
            formatNumber((if (member.has("essence_$type")) member.get("essence_$type").asInt else 0).toLong())
        say(LINE)
        say("Essence for $rank")
        say("§8Wither Essence: §a" + essence("wither"))
        say("§cUndead Essence: §a" + essence("undead"))
        say("§dDragon Essence: §a" + essence("dragon"))
        say("§bIce Essence: §a" + essence("ice"))
        say("§6Spider Essence: §a" + essence("spider"))
        say("§3Diamond Essence: §a" + essence("diamond"))
        say("§eGold Essence: §a" + essence("gold"))
        say("§cCrimson Essence: §a" + essence("crimson"))
        say(LINE)
    }

    OeCommands.command(
        "player", "player [username]", "Returns general stats for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args -> playerCommand(args) }

    OeCommands.command(
        "weight", "weight [username]", "Returns weight for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args -> weightCommand(args) }

    OeCommands.command(
        "nw", "nw [username] <profileName>", "Returns networth for player. Uses Maro API",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val name = args[0]
        val uuid = HypixelApi.fetchUuid(name)
        ChatUtils.sendInfo("Attempting to search for $name's networth.")
        if (args.size == 2) HypixelApi.fetchProfileByName(uuid, args[1])
        // The networth service is gone: every lookup fails without a reason, between two lines.
        say(LINE)
        say(LINE)
    }

    OeCommands.command(
        "slayer", "slayer [username]", "Returns information on slayer for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val slayers = ProfileStats.slayers(profileFor(uuid, args), uuid)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        if (slayers == null) {
            ChatUtils.sendError("Invalid Player Name")
            return@command
        }
        say(LINE)
        say("§b§bSlayer Data for: $rank")
        say("§bTotal Slayer XP: §6§l" + SlayerLevel.sumXpText(*slayers) + "\n")
        for ((i, name) in SLAYER_NAMES.withIndex()) {
            ChatUtils.addMessage(withHover("§b$name XP: §9§l" + slayers[i].xpText + "\n§7(Hover for tier analysis)", slayers[i].tooltip))
        }
        say("§3Approximate Coins Spent: §a" + SlayerLevel.sumCurrencySpentText(*slayers))
        say(LINE)
    }

    OeCommands.command(
        "ahstats", "", "Returns previous auction purchases for player",
        defaultToSelf = true,
    ) { ChatUtils.sendError("This command is currently disabled, and may be removed.") }

    OeCommands.command(
        "sbskills", "sbskills [username]", "Returns information on skills for player",
        defaultToSelf = true, profileArgument = true,
        completions = completion { player { placeholder("profileName") } },
    ) { args ->
        requireNameAndProfile(args)
        val uuid = HypixelApi.fetchUuid(args[0])
        val skills = ProfileStats.skills(profileFor(uuid, args), uuid)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        if (skills[0] == null) {
            ChatUtils.addMessage(Component.literal("Invalid Name or Player is Staff!").withStyle(ChatFormatting.RED))
            say(LINE)
            return@command
        }
        say(LINE)
        say("§b§bSkills for: $rank")
        for ((i, name) in SKILL_NAMES.withIndex()) {
            val level = skills[i]!!
            val value = withHover(level.levelText + " §7(Hover)", level.progressText ?: "").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD)
            ChatUtils.addMessage(Component.literal("$name: ").withStyle(ChatFormatting.GREEN).append(value))
        }
        val average = Component.literal(Utils.truncate(SkillLevel.averageLevel(*skills.requireNoNulls()).toString(), 5))
            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
        ChatUtils.addMessage(Component.literal("Average Skill Level: ").withStyle(ChatFormatting.AQUA).append(average))
        say(LINE)
    }

    OeCommands.command(
        "sbprofiles", "sbprofiles [username]", "Returns profiles for given player",
        defaultToSelf = true,
        completions = completion { player() },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        val uuid = HypixelApi.fetchUuid(args[0])
        val profiles = HypixelApi.fetchProfiles(uuid)
        if (profiles == null) {
            ChatUtils.sendError("An Error Occurred")
            return@command
        }
        val text = StringBuilder("\n")
        val rank = HypixelApi.fetchFormattedRank(uuid)
        say(LINE)
        say("§b§bProfiles for: $rank")
        for (profile in profiles) {
            text.append("§b").append(profile.get("cute_name").asString).append(": §e")
            text.append(if (profile.get("selected").asBoolean) "§aSelected" else "§cNot Selected").append("\n")
        }
        say(text.toString())
        say(LINE)
    }

    OeCommands.command(
        "bestiarydata", "bestiarydata [name]", "Returns level and next fastest bestiary milestones for a player.",
        defaultToSelf = true,
        completions = completion { player() },
    ) { args -> bestiaryDataCommand(args) }

    OeCommands.command(
        "inventory", "inventory [player]", "",
        defaultToSelf = true,
        completions = completion { player() },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        val viewer = InventoryViewer.openInventoryViewer(args[0])
        openNextTick { viewer }
    }

    OeCommands.command("displayinv", "", "Displays the inventory for a player", hidden = true) {
        val viewer = inventoryViewer ?: return@command
        openNextTick { viewer }
    }

    OeCommands.command("copynotify", "", "", hidden = true) { args ->
        when {
            // A message's copy click: copies with Ctrl held.
            args.size == 1 -> {
                if (!LegacyInput.isKeyDown(LegacyInput.KEY_LCONTROL)) return@command
                val payload = TrackedClickEvent.PAYLOADS[args[0].toInt()]
                mc.execute {
                    mc.keyboardHandler.setClipboard(payload)
                    ChatUtils.addMessage(Component.literal("Copied the Chat Message!").withStyle(ChatFormatting.GOLD))
                }
            }
            // A copy-to-clipboard click (see CopyNotifyClickEvent).
            args.size == 2 && args[0] == CopyNotifyClickEvent.COPY_ARGUMENT -> {
                val payload = TrackedClickEvent.PAYLOADS[args[1].toInt()]
                mc.execute { Utils.copyToClipboard(payload, "Copied to clipboard!") }
            }
            else -> {
                val text = CopyNotifyClickEvent.lastCopiedText ?: return@command
                mc.execute { Utils.copyToClipboard(text, "Copied to clipboard!") }
            }
        }
    }
}

/** A /sbpets line: coloured by rarity, the active pet bold and marked "<<<", the held item on hover. */
private fun petLine(line: String): MutableComponent {
    var name = line
    var heldItem: String? = null
    var text = line
    if (line.contains("*")) {
        val parts = line.split("*")
        name = parts[0]
        heldItem = parts[1]
        text = "**$name"
    }
    val color = when {
        name.contains("Mythic") -> ChatFormatting.LIGHT_PURPLE
        name.contains("Legendary") -> ChatFormatting.GOLD
        name.contains("Epic") -> ChatFormatting.DARK_PURPLE
        name.contains("Rare") -> ChatFormatting.BLUE
        name.contains("Uncommon") -> ChatFormatting.GREEN
        name.contains("Common") -> ChatFormatting.WHITE
        else -> ChatFormatting.RED
    }
    val active = name.contains("Active")
    if (active) text = text.substring(0, text.indexOf(" - Active")) + " <<<"
    var component = legacy(text).withStyle(color)
    if (active) component = component.withStyle(ChatFormatting.BOLD)
    if (heldItem != null) component = withHover(component, "§bHeld Item: $heldItem")
    return component
}

private fun playerCommand(args: Array<String>) {
    requireNameAndProfile(args)
    val name = args[0]
    val uuid = HypixelApi.fetchUuid(name)
    val profile = profileFor(uuid, args)
    val summary = ProfileStats.slayerAndCoinSummary(profile, uuid)
    val skyblockXp = ProfileStats.skyblockLevelXp(profile, uuid)
    val skills = ProfileStats.skills(profile, uuid)
    val slayers = ProfileStats.slayers(profile, uuid)
    val bestiary = ProfileStats.bestiaryLevels(profile, uuid)
    val catacombsLevel = Utils.truncate(XpTables.xpToCatacombsLevel(ProfileStats.catacombsXp(profile, uuid)).toString(), 7)
    val ironman = profile.has("game_mode") && profile.get("game_mode").asString == "ironman"
    if (summary == null) {
        ChatUtils.sendError("Invalid Player Name")
        return
    }
    val rank = HypixelApi.fetchFormattedRank(uuid)
    inventoryViewer = InventoryViewer.createInventoryViewer(profile, uuid, rank)

    val url = "https://sky.shiiyu.moe/stats/$name"
    say(LINE)
    ChatUtils.addMessage(
        Component.literal(url).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
            .withStyle { it.withClickEvent(ClickEvent.OpenUrl(URI.create(url))) },
    )
    say("§b§bData for: " + rank + if (ironman) " §7♲" else "")
    val levelColors = listOf("7", "f", "e", "a", "2", "b", "3", "9", "d", "5", "6", "c", "4")
    val level = skyblockXp / 100
    say("§eLevel§f: §" + levelColors[minOf(level, 480) / 40] + level + " §7(" + formatNumber(skyblockXp.toLong()) + ")")
    for ((i, skillName) in SKILL_NAMES.withIndex()) {
        ChatUtils.addMessage(withHover("§a$skillName: §2§l" + skills[i]!!.levelText, skills[i]!!.progressText ?: ""))
    }
    say("§bAverage Skill Level: §6§l" + Utils.truncate(SkillLevel.averageLevel(*skills.requireNoNulls()).toString(), 5))
    say("§bTotal Slayer XP: §6§l" + summary[10])
    for ((i, slayerName) in SLAYER_NAMES.withIndex()) {
        ChatUtils.addMessage(withHover("§b$slayerName XP: §9§l" + slayers!![i].xpText, slayers[i].tooltip))
    }
    say("§dCata Level: §e$catacombsLevel")
    say("§bPurse: §6§l" + summary[15])
    say("§bBank: §6§l" + summary[16])
    val bestiaryLevel = Math.round(bestiary.keys.sumOf { 0.1 * it.level } * 10.0) / 10.0
    say("§aBestiary Level: §e§l$bestiaryLevel")
    val loading = "§aLoading §5Networth..."
    if (OerConfig.showNetworthInPlayerCmd) {
        say(loading)
        say("§aPowered by §5Maro§a API")
    }
    if (inventoryViewer != null) ChatUtils.addMessage(runsCommand("§aClick Here to view inventory!", "/displayinv"))
    say(LINE)
    // The networth service is gone, so the loading line always becomes an empty networth.
    if (OerConfig.showNetworthInPlayerCmd) mc.execute { replaceChatLine(loading, "§6Networth: $") }
}

/** Replaces the newest chat message reading [oldText] (formatting ignored) with [newText]. */
private fun replaceChatLine(oldText: String, newText: String) {
    val chat = mc.gui.hud.chat
    val plain = Utils.stripFormatting(oldText)
    val messages = chat.allMessages
    val index = messages.indexOfFirst { it.content().string == plain }
    if (index < 0) return
    val old = messages[index]
    messages[index] = GuiMessage(old.addedTime(), legacy(newText), old.signature(), old.source(), old.tag())
    val scroll = chat.chatScrollbarPos
    chat.rescaleChat()
    chat.chatScrollbarPos = scroll
}

private fun weightCommand(args: Array<String>) {
    requireNameAndProfile(args)
    val uuid = HypixelApi.fetchUuid(args[0])
    val profile = profileFor(uuid, args)
    val summary = ProfileStats.slayerAndCoinSummary(profile, uuid)
    val skills = ProfileStats.skills(profile, uuid)
    val slayers = ProfileStats.slayers(profile, uuid)
    val classes = ProfileStats.dungeonClassLevels(profile, uuid)
    val catacombsXp = ProfileStats.catacombsXp(profile, uuid)
    val weight = HypixelApi.calculateWeight(profile, uuid, skills, slayers, catacombsXp)
    if (summary == null) {
        ChatUtils.sendError("Invalid Player Name")
        return
    }
    val rank = HypixelApi.fetchFormattedRank(uuid)
    say(LINE)
    say("§b§bData for: $rank")

    val skillText = (0 until 8).joinToString("\n") { "§a" + SKILL_NAMES[it] + ": §2§l" + skills[it]!!.levelText }
    ChatUtils.addMessage(withHover("§bAverage Skill Level: §6§l" + Utils.truncate(SkillLevel.averageLevel(*skills.requireNoNulls()).toString(), 5), skillText))

    val slayerText = (0 until 4).joinToString("\n") { "§b" + SLAYER_NAMES[it] + " XP: §9§l" + slayers!![it].xpText }
    ChatUtils.addMessage(withHover("§bTotal Slayer XP: §6§l" + summary[10], slayerText))

    if (classes != null) {
        val classText = "§6 ☣ Archer Level: §e" + Utils.truncate(classes[0].exactLevel.toString(), 5) +
            "\n§c ⚔ Berserk Level: §e" + Utils.truncate(classes[3].exactLevel.toString(), 5) +
            "\n§a ❤ Healer Level: §e" + Utils.truncate(classes[1].exactLevel.toString(), 5) +
            "\n§b ✎ Mage Level: §e" + Utils.truncate(classes[2].exactLevel.toString(), 5) +
            "\n§7 ❈ Tank Level: §e" + Utils.truncate(classes[4].exactLevel.toString(), 5)
        ChatUtils.addMessage(withHover("§bCatacombs Level: §6§l" + XpTables.xpToCatacombsLevel(catacombsXp), classText))
    }

    val weightText = StringBuilder("§a§m--------------------\n§3Weight System\n")
    weight.entries.forEach { (key, value) -> weightText.append("§a").append(key).append(": §3").append(value).append("\n") }
    weightText.append("§cSystem provided by LappySheep\n§a§m--------------------")
    ChatUtils.addMessage(withHover("§bTotal Weight: §6§l" + weight.totalText, weightText.toString()))
    say(LINE)
}

private fun bestiaryDataCommand(args: Array<String>) {
    val uuid = HypixelApi.fetchUuid(args[0])
    val levels = ProfileStats.bestiaryLevels(HypixelApi.fetchSelectedProfile(uuid), uuid)
    if (levels.isEmpty()) {
        ChatUtils.sendError("Could not parse updated data. Perhaps this user has not logged in recently?")
        return
    }
    val own = uuid == HypixelApi.playerUuid
    val lines = ArrayList<Component>()
    var milestone = 0
    for ((index, progress) in levels.keys.withIndex()) {
        if (index == 0) {
            lines.add(legacy("§3--Fastest--"))
        } else if (index % 15 == 0) {
            lines.add(legacy("§3--Next-- §a(" + (index + 1) + "-" + minOf(index + 15, levels.size) + ")"))
        }
        milestone += progress.level
        val text = StringBuilder("§6").append(progress.displayName)
        if (progress.maxed) {
            text.append(": §c§lMAXED OUT!")
        } else {
            text.append("§a/").append(progress.mob.maxTier).append(": ")
                .append("§7(").append(formatNumber(progress.currentKills.toLong())).append("/")
                .append(formatNumber(progress.nextTierKills.toLong())).append("§a/")
                .append(formatNumber(progress.maxKills.toLong())).append("§7) ")
        }
        // Your own entries open the game's bestiary page for the mob.
        lines.add(if (own) runsCommand(text.toString(), "/bestiary " + progress.mob.displayName) else legacy(text.toString()))
    }
    val rank = HypixelApi.fetchFormattedRank(uuid)
    say(LINE)
    say("§dBestiary Data for $rank")
    say("§eApproximate Bestiary Milestone: " + formatNumber(milestone.toLong()))
    lines.forEach(ChatUtils::addMessage)
    say(LINE)
}
