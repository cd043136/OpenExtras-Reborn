package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.tracker.AbstractTracker
import dev.cd.openextras_reborn.common.tracker.DianaTracker
import dev.cd.openextras_reborn.common.tracker.DragonTracker
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.tracker.DungeonSplitsTracker
import dev.cd.openextras_reborn.common.tracker.GhostTracker
import dev.cd.openextras_reborn.common.tracker.GiantsTracker
import dev.cd.openextras_reborn.common.tracker.GolemTracker
import dev.cd.openextras_reborn.common.tracker.HoppityTracker
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.tracker.SeaCreatureTracker
import dev.cd.openextras_reborn.common.tracker.SlayerTracker
import dev.cd.openextras_reborn.common.tracker.TarantulaTracker
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.skyblock.skills.farming.ChocolateFactoryHelper
import kotlin.reflect.KMutableProperty0
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component

private const val DRAG_LINE = "§b-----------------------------------------------------"

/** "[reset/start/stop/edit]" for a tracker: the second argument of /counter. */
private fun handleTrackerCommand(tracker: AbstractTracker, args: Array<String>) {
    when (args[1]) {
        "reset" -> tracker.reset()
        "start" -> tracker.startSession()
        "stop" -> tracker.endSession()
        "edit" -> try {
            ChatUtils.sendInfo("Attempting to open config location. Close your game and edit after to save values.")
            openPath(OpenExtrasReborn.dataDir.resolve(tracker.name))
        } catch (_: Exception) {
            ChatUtils.sendError("Unable to open config file location")
        }
        else -> throw CommandUsageException()
    }
}

private fun toggle(setting: KMutableProperty0<Boolean>) {
    setting.set(!setting.get())
    ConfigManager.save()
}

/** A /counter tracker: alone it toggles the counter's display, with an action it runs that. */
private fun counter(args: Array<String>, setting: KMutableProperty0<Boolean>, tracker: AbstractTracker) {
    if (args.size == 1) toggle(setting) else handleTrackerCommand(tracker, args)
}

private fun dragLines(vararg lines: String) {
    say(DRAG_LINE)
    say("")
    lines.forEach(::say)
    say("")
    say(DRAG_LINE)
    DragonTracker.saveFile()
}

/** "label: value" in a /loot list: label in its colour, value gold and bold. */
private fun lootLine(label: String, labelColor: ChatFormatting, value: String, labelBold: Boolean = true) {
    val labelPart = Component.literal(label).withStyle(labelColor)
    if (labelBold) labelPart.withStyle(ChatFormatting.BOLD)
    ChatUtils.addMessage(labelPart.append(Component.literal(value).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)))
}

private fun lootSeparator() = ChatUtils.addMessage(Component.literal("-----------------------------------------------------").withStyle(ChatFormatting.AQUA))

/** "N (x64) + R" for a stackable drop, or the plain count under a stack. */
private fun stacks(value: Int): String = if (value / 64 == 0) value.toString() else formatNumber((value / 64).toLong()) + " (x64) + " + value % 64

private fun count(value: Int) = formatNumber(value.toLong())

/** One slayer's /loot summary: bosses and minibosses, estimated value, then each drop. */
private fun slayerLoot(header: List<Pair<String, Int>>, value: Long, drops: List<Triple<String, ChatFormatting, String>>) {
    lootSeparator()
    say("")
    for ((label, amount) in header) lootLine(label, ChatFormatting.AQUA, count(amount), labelBold = false)
    lootLine("Total Estimated Value of Loot: ", ChatFormatting.AQUA, formatNumber(value), labelBold = false)
    say("")
    for ((label, color, amount) in drops) lootLine(label, color, amount)
    say("")
    lootSeparator()
}

private var lootResetPending = false
private var lastLootResetRequestTime = -1L

/** The loot trackers and counters. Ported from OpenExtras SbeCommands. */
internal fun registerTrackerCommands() {
    OeCommands.command(
        "dragloot", "dragloot [summary/armor/frags/drags/misc/toggle/reload/reset]", "Returns information on dragon loot",
        alias = "dl",
        completions = completion { literal("summary", "armor", "frags", "drags", "misc", "toggle", "reload", "reset") },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        val d = DragonTracker
        when (args[0].lowercase()) {
            "summary" -> {
                say(DRAG_LINE)
                say("")
                say("§c§lTotal Drags: §6§l" + count(d.totalDragons))
                say("§c§lTotal Eyes Placed: §6§l" + count(d.totalPlacements))
                try {
                    say("§c§lAverage Dmg: §6§l" + formatNumber(d.totalDamage / d.totalDragons))
                    say("§c§lAverage Place: §6§l" + d.totalEyes / d.totalDragons)
                } catch (_: ArithmeticException) {
                    say("§c§lAverage Dmg: §6§l0")
                    say("§c§lAverage Place: §6§l0")
                }
                say("")
                say("§b§lTotal Estimated Profit: §6§l" + formatNumber(d.calculateProfit()))
                say("")
                say(DRAG_LINE)
                d.saveFile()
            }
            "armor" -> dragLines(
                "§c§lTotal Helmets: §6§l" + count(d.itemDropCounts[0]),
                "§c§lTotal Chestplates: §6§l" + count(d.itemDropCounts[1]),
                "§c§lTotal Leggings: §6§l" + count(d.itemDropCounts[2]),
                "§c§lTotal Boots: §6§l" + count(d.itemDropCounts[3]),
            )
            "frags" -> dragLines(
                "§e§lSuperior Frags: §6§l" + count(d.fragmentCounts[0]),
                "§6§lStrong Frags: §6§l" + count(d.fragmentCounts[1]),
                "§5§lUnstable Frags: §6§l" + count(d.fragmentCounts[2]),
                "§b§lWise Frags: §6§l" + count(d.fragmentCounts[3]),
                "§f§lYoung Frags: §6§l" + count(d.fragmentCounts[4]),
                "§7§lProtector Frags: §6§l" + count(d.fragmentCounts[5]),
                "§8§lOld Frags: §6§l" + count(d.fragmentCounts[6]),
            )
            "drags" -> dragLines(
                "§e§lSuperior Drags: §6§l" + count(d.placementCounts[0]),
                "§6§lStrong Drags: §6§l" + count(d.placementCounts[1]),
                "§5§lUnstable Drags: §6§l" + count(d.placementCounts[2]),
                "§b§lWise Drags: §6§l" + count(d.placementCounts[3]),
                "§f§lYoung Drags: §6§l" + count(d.placementCounts[4]),
                "§7§lProtector Drags: §6§l" + count(d.placementCounts[5]),
                "§8§lOld Drags: §6§l" + count(d.placementCounts[6]),
            )
            "misc" -> dragLines(
                "§d§lAOTDs: §6§l" + count(d.dragonTypeCounts[1]),
                "§5§lEpic Drag Pets: §6§l" + d.petCounts[1],
                "§6§lLegendary Drag Pets: §6§l" + d.petCounts[0],
            )
            "toggle" -> toggle(OerConfig::showDragonCounter)
            "reload" -> d.loadFile()
            "reset" -> d.resetAll()
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "fishing", "fishing [toggle/shark/winter/crimson/trophy/reset]", "Returns information on fishing loot",
        completions = completion { literal("toggle", "shark", "winter", "crimson", "trophy", "reset") },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        when (args[0].lowercase()) {
            "toggle" -> toggle(OerConfig::showFishingCounter)
            "shark" -> toggle(OerConfig::toggleSharkCounter)
            "winter" -> toggle(OerConfig::toggleWinterCounter)
            "crimson" -> toggle(OerConfig::toggleCrimsonFishingCounter)
            "trophy" -> toggle(OerConfig::trophyFishingTracker)
            "reset" -> SeaCreatureTracker.reset()
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "counter", "counter [fishing/frag/golem/mining/mythos/slayer/ghost/spider/split/choco] [reset/start/stop/edit]",
        "Allows for setting of individual counters",
        completions = completion {
            literal("fishing", "frag", "golem", "mining", "mythos", "slayer", "ghost", "spider", "split") {
                literal("reset", "start", "stop", "edit")
            }
            literal("choco") { literal("import", "confirm", "reset", "start", "stop", "edit") }
        },
    ) { args ->
        if (args.isEmpty()) throw CommandUsageException()
        when (args[0]) {
            "fishing" -> counter(args, OerConfig::showFishingCounter, SeaCreatureTracker)
            "frag" -> counter(args, OerConfig::showFragCounter, GiantsTracker)
            "golem" -> counter(args, OerConfig::showGolemCounter, GolemTracker)
            "mining" -> counter(args, OerConfig::showMiningTracker, MiningTracker)
            "mythos" -> if (args.size == 1) {
                OerConfig.showMythosCounter = !OerConfig.showMythosCounter
                OerConfig.showsRareMythosDrops = !OerConfig.showsRareMythosDrops
                ConfigManager.save()
            } else {
                handleTrackerCommand(DianaTracker, args)
            }
            "slayer" -> counter(args, OerConfig::showSlayerCounter, SlayerTracker)
            "ghost" -> counter(args, OerConfig::showGhostCounter, GhostTracker)
            "spider" -> counter(args, OerConfig::showArachneCounter, TarantulaTracker)
            "split" -> handleTrackerCommand(DungeonSplitsTracker, args)
            "choco" -> {
                if (args.size == 1) throw CommandUsageException()
                when (args[1]) {
                    "import" -> {
                        ChocolateFactoryHelper.totalCount.fill(0L)
                        ChocolateFactoryHelper.totalUnique.fill(0L)
                        ChatUtils.sendInfo("Please open your Hoppity's Collection and click through all the pages")
                    }
                    "confirm" -> {
                        HoppityTracker.totalUnique = ChocolateFactoryHelper.totalUnique
                        HoppityTracker.totalCount = ChocolateFactoryHelper.totalCount
                        DataFileManager.save(HoppityTracker)
                        ChatUtils.sendInfo("Updated Hoppity Collection stats!")
                    }
                    else -> handleTrackerCommand(HoppityTracker, args)
                }
            }
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "floor", "floor [number/toggle/reset]", "Returns information on dungeon loot",
        completions = completion {
            literal("toggle", "reset")
            placeholder("floorNumber")
        },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        when (args[0]) {
            "toggle" -> toggle(OerConfig::showDungeonCounter)
            "reset" -> DungeonLootTracker.normalize()
            // A floor number is accepted and does nothing.
            else -> args[0].toIntOrNull() ?: throw CommandUsageException()
        }
    }

    OeCommands.command(
        "loot", "loot [rev/tar/sven/off/reset]", "Returns information on slayer loot",
        completions = completion { literal("rev", "tar", "sven", "off", "reset") },
    ) { args ->
        if (args.size != 1) throw CommandUsageException()
        val prices = PersistentValues
        val s = SlayerTracker
        when (args[0].lowercase()) {
            "rev" -> {
                s.displayedSlayer = "rev"
                val r = s.revenantDrops
                var value = (r[0] * prices.fleshPrice).toLong()
                value += r[1].toLong() * prices.foulFleshPrice + r[2].toLong() * prices.pestRunePrice +
                    r[3].toLong() * prices.smite6BookPrice + r[4].toLong() * prices.undeadCatPrice +
                    r[5].toLong() * prices.beheadedHorrorPrice + r[6].toLong() * prices.revCatPrice +
                    r[7].toLong() * prices.snakeRunePrice + r[8].toLong() * prices.scytheBladePrice
                slayerLoot(
                    listOf("Bosses Killed: " to r[9], "Revenant Champions: " to s.champions, "Deformed Revenants: " to s.deformed),
                    value,
                    listOf(
                        Triple("Revenant Flesh: ", ChatFormatting.GREEN, stacks(r[0])),
                        Triple("Foul Flesh: ", ChatFormatting.BLUE, count(r[1])),
                        Triple("Pestilence Runes: ", ChatFormatting.DARK_GREEN, count(r[2])),
                        Triple("Smite VI Books: ", ChatFormatting.WHITE, count(r[3])),
                        Triple("Undead Catalysts: ", ChatFormatting.AQUA, count(r[4])),
                        Triple("Beheaded Horrors: ", ChatFormatting.DARK_PURPLE, count(r[5])),
                        Triple("Revenant Catalysts: ", ChatFormatting.RED, count(r[6])),
                        Triple("Snake Runes: ", ChatFormatting.DARK_GREEN, count(r[7])),
                        Triple("Scythe Blades: ", ChatFormatting.GOLD, count(r[8])),
                    ),
                )
            }
            "tar" -> {
                s.displayedSlayer = "tar"
                val t = s.tarantulaDrops
                val value = t[0].toLong() * prices.webPrice + t[1].toLong() * prices.poisonPrice +
                    t[2].toLong() * prices.biteRunePrice + t[3].toLong() * prices.bane6BookPrice +
                    t[4].toLong() * prices.spiderCatPrice + t[5].toLong() * prices.tarantulaTalismanPrice +
                    t[6].toLong() * prices.flySwatterPrice + t[7].toLong() * prices.mosquitoPrice
                slayerLoot(
                    listOf("Bosses Killed: " to t[8], "Tarantula Beasts: " to s.beasts, "Mutant Tarantulas: " to s.mutants),
                    value,
                    listOf(
                        Triple("Tarantula Web: ", ChatFormatting.GREEN, stacks(t[0])),
                        Triple("Toxic Arrow Poison: ", ChatFormatting.DARK_GREEN, count(t[1])),
                        Triple("Bite Runes: ", ChatFormatting.DARK_GRAY, count(t[2])),
                        Triple("Bane VI Books: ", ChatFormatting.WHITE, count(t[3])),
                        Triple("Spider Catalysts: ", ChatFormatting.BLUE, count(t[4])),
                        Triple("Tarantula Talismans: ", ChatFormatting.DARK_PURPLE, count(t[5])),
                        Triple("Fly Swatters: ", ChatFormatting.LIGHT_PURPLE, count(t[6])),
                        Triple("Digested Mosquitos: ", ChatFormatting.GOLD, count(t[7])),
                    ),
                )
            }
            "sven" -> {
                s.displayedSlayer = "sven"
                val w = s.svenDrops
                val value = w[0].toLong() * prices.wolfTeethPrice + w[1].toLong() * prices.hamsterWheelPrice +
                    w[2].toLong() * prices.spiritPrice + w[3].toLong() * prices.crit6Price +
                    w[4].toLong() * prices.redClawPrice + w[5].toLong() * prices.couturePrice +
                    w[6].toLong() * prices.grizzlyPrice + w[7].toLong() * prices.overfluxPrice
                slayerLoot(
                    listOf("Bosses Killed: " to w[8], "Sven Followers: " to s.svenFollowers, "Alpha Packmasters: " to s.alphas),
                    value,
                    listOf(
                        Triple("Wolf Teeth: ", ChatFormatting.GREEN, stacks(w[0])),
                        Triple("Hamster Wheels: ", ChatFormatting.BLUE, count(w[1])),
                        Triple("Spirit Runes: ", ChatFormatting.AQUA, count(w[2])),
                        Triple("Critical VI Books: ", ChatFormatting.WHITE, count(w[3])),
                        Triple("Red Claw Eggs: ", ChatFormatting.DARK_RED, count(w[4])),
                        Triple("Couture Runes: ", ChatFormatting.GOLD, count(w[5])),
                        Triple("Grizzly Baits: ", ChatFormatting.AQUA, count(w[6])),
                        Triple("Overflux Capacitors: ", ChatFormatting.DARK_PURPLE, count(w[7])),
                    ),
                )
            }
            "off" -> s.displayedSlayer = ""
            "reset" -> {
                val gold = { text: String -> ChatUtils.addMessage(Component.literal(text).withStyle(ChatFormatting.GOLD)) }
                when {
                    lootResetPending && System.currentTimeMillis() - lastLootResetRequestTime < 5000L -> {
                        gold("Reset the Loot Counter!")
                        lootResetPending = false
                        s.reset()
                        DataFileManager.saveAll()
                    }
                    !lootResetPending -> {
                        gold("Are you sure you want to reset the Loot Counter? Type /loot reset in the next 5 seconds to confirm!")
                        lootResetPending = true
                    }
                    else -> {
                        gold("Did not type quickly enough! Please try again!")
                        lootResetPending = false
                    }
                }
                lastLootResetRequestTime = System.currentTimeMillis()
            }
            else -> ChatUtils.addMessage(Component.literal("Invalid Command! Type /oe help for help!").withStyle(ChatFormatting.RED))
        }
    }

    OeCommands.command("undolastslayer", "", "", hidden = true) { SlayerTracker.undoLastBossTime() }
}
