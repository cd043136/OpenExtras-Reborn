package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.BestiaryMob
import dev.cd.openextras_reborn.common.data.BestiaryProgress
import dev.cd.openextras_reborn.common.data.BestiaryUtils
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.CopyNotifyClickEvent
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.waypoint.CrystalNucleusWaypoint
import dev.cd.openextras_reborn.common.data.waypoint.SpiderRelic
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.settings.KeyValueInputScreen
import dev.cd.openextras_reborn.features.LabeledWaypoint
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.service.ProfileSync
import dev.cd.openextras_reborn.skyblock.skills.mining.MiningFeatures
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.MutableComponent

/** What starts a shared Crystal Hollows waypoint list in chat (read back by the Mining features). */
const val CRYSTAL_WAYPOINT_PREFIX = "\$OECHWP:"

private fun copies(text: String, payload: String): MutableComponent =
    legacy(text).withStyle { it.withClickEvent(CopyNotifyClickEvent(payload).clickEvent) }

/** Adds a crystal waypoint, replacing the one of the same name. */
private fun addCrystalWaypoint(entry: KeyValueEntry) {
    if (OerConfig.hollowWaypoints.removeIf { it.key == entry.key }) {
        WaypointFeatures.crystalHollowWaypoints.removeIf { it.custom && it.sourceEntry?.key == entry.key }
    }
    OerConfig.hollowWaypoints.add(entry)
    WaypointFeatures.crystalHollowWaypoints.add(LabeledWaypoint(entry))
}

/** The waypoint and bestiary commands. Ported from OpenExtras SbeCommands. */
internal fun registerWaypointCommands() {
    OeCommands.command(
        "crystalwaypoint", "crystalwaypoint [NONE/help/send/<NAME>/parse <TEXT>]",
        "Allows for the quick creation of crystal waypoints",
        completions = completion {
            literal("help", "send")
            literal("parse") { placeholder("text") }
            placeholder("name")
        },
    ) { args -> crystalWaypointCommand(args) }

    OeCommands.command(
        "trackbestiary", "trackbestiary [FAMILY_NAME/clear/list]", "Allows user to track bestiary families",
        completions = completion {
            literal("clear", "list")
            phrase { BestiaryMob.entries.map { it.displayName }.distinct() }
        },
    ) { args ->
        if (!OerConfig.bestiaryTracker) {
            ChatUtils.sendError("You must enable §aBestiary Tracker §cto use this command.")
            return@command
        }
        if (args.isEmpty()) throw CommandUsageException()
        when (args[0]) {
            "undo" -> {}
            "clear" -> {
                OerConfig.bestiaryFamilies.clear()
                BestiaryUtils.PROGRESS_BY_MOB.clear()
            }
            "list" -> {
                say(LINE)
                if (BestiaryUtils.PROGRESS_BY_MOB.isEmpty()) {
                    say("§aNo tracked families")
                } else {
                    say("§aTracked Families: " + BestiaryUtils.PROGRESS_BY_MOB.values.joinToString(", ") { it.mob.displayName })
                }
                say(LINE)
            }
            else -> {
                val mob = BestiaryMob.fromNameFuzzy(args.joinToString(" "))
                if (mob == null) {
                    ChatUtils.sendError("Unable to find closest bestiary family to search criteria.")
                    return@command
                }
                if (OerConfig.bestiaryFamilies.contains(mob.apiId)) {
                    OerConfig.bestiaryFamilies.remove(mob.apiId)
                    BestiaryUtils.PROGRESS_BY_MOB.remove(mob.apiId)
                    ConfigManager.save()
                    ChatUtils.sendInfo("Removed " + mob.displayName + " from tracked bestiary families.")
                    return@command
                }
                OerConfig.bestiaryFamilies.add(mob.apiId)
                BestiaryUtils.PROGRESS_BY_MOB[mob.apiId] = BestiaryProgress(0, 0, 0, mob)
                ConfigManager.save()
                ChatUtils.sendInfo("Added " + mob.displayName + " to tracked bestiary families. Run this command again to remove it.")
            }
        }
    }

    OeCommands.command("refreshdiana", "", "Refreshes Diana Waypoints.") {
        if (!OerConfig.allowDianaRefresh) {
            ChatUtils.sendError("You do not have the Diana waypoints feature enabled!")
            return@command
        }
        val now = System.currentTimeMillis()
        if (now - WaypointFeatures.lastBurrowFetchTime < 120000L) {
            val count = WaypointFeatures.burrowWaypoints.size
            WaypointFeatures.lastBurrowSearchTime = now
            ChatUtils.sendInfo("Searching for burrows...")
            DelayedTask({
                if (count != 0) {
                    ChatUtils.sendInfo("$count burrows registered. If these burrows are incorrect, try swapping lobbies.")
                } else {
                    ChatUtils.sendError("Hypixel API does not have any more burrows. Swap lobbies or wait for burrows to update.")
                }
            }, 50)
        } else if (!WaypointFeatures.burrowFetchPending) {
            ChatUtils.sendInfo("Searching for burrows...")
            OpenExtrasReborn.runAsync {
                ProfileSync.loadProfileData(HypixelApi.fetchUuid(Minecraft.getInstance().user.name))
            }
        }
    }

    OeCommands.command("resetdenpoints", "", "Resets waypoints (for lazy people who don't want to use the menu)") {
        val entries = ArrayList<KeyValueEntry>()
        for (relic in SpiderRelic.entries) {
            entries.add(KeyValueEntry(relic))
            WaypointFeatures.spiderDenWaypoints.add(LabeledWaypoint(relic))
        }
        OerConfig.spiderDenWaypoints = entries
        ConfigManager.save()
    }
}

private fun crystalWaypointCommand(args: Array<String>) {
    if (!OerConfig.showCrystalHollowWaypoints) {
        ChatUtils.sendError("You must have §aShow Crystal Hollow Waypoints §cturned on to use this command.")
        return
    }
    if (args.isEmpty()) {
        OerConfig.editCrystalHollowWaypointsButton = true
        return
    }
    when (args[0]) {
        "help" -> ChatUtils.sendInfo(
            "Type §e/crystalwaypoint§a to open current crystal waypoints. Type §e/crystalwaypoint send§a to get a copy-able list of all custom waypoints set. Type §e/crystalwaypoint parse <TEXT>§a to parse in data. Type §e/crystalwaypoint <NAME> §ato add a waypoint with the given name at your current location.",
        )
        "undolastparse" -> {
            OerConfig.hollowWaypoints = MiningFeatures.hollowWaypoints
            WaypointFeatures.crystalHollowWaypoints = OerConfig.hollowWaypoints
                .map(::LabeledWaypoint)
                .filterTo(Collections.newSetFromMap(ConcurrentHashMap())) { it.custom && it.enabled }
            ChatUtils.sendInfo("Successfully undid last automatic add.")
        }
        "parse" -> {
            val text = args.drop(1).joinToString(" ")
            val added = StringBuilder("§aAdded Waypoints For:")
            if (text.contains("\\n")) {
                for (line in text.split("\\n")) {
                    val entry = KeyValueEntry.parse(line) ?: continue
                    added.append(" §b- ").append(entry.key).append("\n")
                    addCrystalWaypoint(entry)
                }
                added.setLength(added.length - 1)
            } else {
                val entry = KeyValueEntry.parse(text) ?: return
                added.append(" §b- ").append(entry.key)
                addCrystalWaypoint(entry)
            }
            say(added.toString())
            ConfigManager.save()
        }
        "send" -> sendCrystalWaypoints()
        else -> {
            if (args[0] == "create" && args.size == 2) {
                val screen = KeyValueInputScreen(null, OerConfig.hollowWaypoints, KeyValueEntry("", args[1]), "Location Name", "Position (x,y,z)")
                    .withSaveCallback { WaypointFeatures.reloadCrystalHollowWaypoints() }
                openNextTick { screen }
                return
            }
            val name = args.joinToString(" ")
            val pos = mc.player!!.blockPosition().below()
            val entry = KeyValueEntry(name, pos.x.toString() + "," + pos.y + "," + pos.z)
            addCrystalWaypoint(entry)
            ChatUtils.sendInfo("Added new $name waypoint.")
            val shared = CRYSTAL_WAYPOINT_PREFIX + entry.serialize()
            ChatUtils.addMessage(
                legacy("§eClick to:").append(copies(" §e[Copy]", shared))
                    .append(runsCommand(" §3[All Chat]", "/ac $shared"))
                    .append(runsCommand(" §3[Party Chat]", "/pc $shared")),
            )
            ConfigManager.save()
        }
    }
}

/** The custom crystal waypoints as text to paste in chat, in messages under 240 characters. */
private fun sendCrystalWaypoints() {
    val entries = OerConfig.hollowWaypoints
        .filter { entry -> CrystalNucleusWaypoint.entries.none { it.waypointName == entry.key } }
        .map { it.serialize() }
    val chunks = ArrayList<String>()
    var next = 0
    while (next < entries.size) {
        val chunk = StringBuilder()
        var length = 0
        while (next < entries.size && length + entries[next].length + 2 < 240) {
            length += entries[next].length + 2
            chunk.append(entries[next]).append("\\n")
            next++
        }
        chunk.setLength(chunk.length - 2)
        chunks.add(chunk.toString())
    }
    if (chunks.size == 1) {
        val shared = CRYSTAL_WAYPOINT_PREFIX + chunks[0]
        say(LINE)
        ChatUtils.addMessage(
            legacy(OpenExtrasReborn.CHAT_PREFIX + "Custom Crystal Hollow Waypoints")
                .append(copies("\n§eClick Here To Copy", shared))
                .append(runsCommand("\n§eSend to §3All Chat", "/ac $shared"))
                .append(runsCommand("\n§eSend to §3Party Chat", "/pc $shared")),
        )
        say(LINE)
        return
    }
    if (chunks.isEmpty()) return
    say(LINE)
    ChatUtils.addMessage(copies("§eCopy Entire String", CRYSTAL_WAYPOINT_PREFIX + entries.joinToString("\\n")))
    for ((i, chunk) in chunks.withIndex()) {
        val shared = CRYSTAL_WAYPOINT_PREFIX + chunk
        ChatUtils.addMessage(
            legacy("§a[" + (i + 1) + "] ").append(copies("§e[Copy] ", shared))
                .append(runsCommand("§3[All Chat] ", "/ac $shared"))
                .append(runsCommand("§3[Party Chat]", "/pc $shared")),
        )
    }
    say(LINE)
}
