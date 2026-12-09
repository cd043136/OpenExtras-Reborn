package dev.cd.openextras_reborn.command

import com.mojang.blaze3d.Blaze3D
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.XpTables
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.config.gui.settings.ProfilesScreen
import dev.cd.openextras_reborn.config.gui.waypoints.WaypointFoldersScreen
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.screens.PatchNotesScreen
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonIsleFeatures
import java.nio.file.Path
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import dev.cd.openextras_reborn.config.core.DebugInfoDump
import dev.cd.openextras_reborn.config.core.SettingsTransferScreen
import dev.cd.openextras_reborn.features.DevTools
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.entity.player.Player

/** The separator line around most command output. */
internal const val LINE = "§c§m--------------------"

internal val mc: Minecraft get() = Minecraft.getInstance()

internal fun legacy(text: String): MutableComponent = TextCompat.fromLegacy(text)

internal fun say(text: String) = ChatUtils.addMessage(legacy(text))

internal fun withHover(component: MutableComponent, hover: String): MutableComponent =
    component.withStyle { it.withHoverEvent(HoverEvent.ShowText(legacy(hover))) }

internal fun withHover(text: String, hover: String): MutableComponent = withHover(legacy(text), hover)

internal fun runsCommand(text: String, command: String): MutableComponent =
    legacy(text).withStyle { it.withClickEvent(ClickEvent.RunCommand(command.removePrefix("/"))) }

internal fun formatNumber(value: Long): String = HypixelApi.NUMBER_FORMAT.format(value)

internal fun formatNumber(value: Double): String = HypixelApi.NUMBER_FORMAT.format(value)

/** Opens [screen] on the next tick, as OpenExtras's commands did. */
internal fun openNextTick(screen: () -> Screen?) {
    DelayedTask({ mc.gui.setScreen(screen()) }, 1)
}

/** Shows a file or folder in the system's file browser. */
internal fun openPath(path: Path) {
    mc.execute { Blaze3D.openPath(path) }
}

/** Where the lobby and guild rankings are written as well as shown. */
internal val commandOutputFile: Path get() = OpenExtrasReborn.dataDir.resolve("CommandOutput.txt")

/** A line of a ranking: clicking it opens [commandOutputFile]. */
internal fun opensOutput(text: String): MutableComponent =
    legacy(text).withStyle { it.withClickEvent(ClickEvent.OpenFile(commandOutputFile.toString())) }

/**
 * The mod's commands. Each takes the text after its name split on spaces (see [OeCommand]); the
 * player-lookup ones default to the player's own name.
 *
 * Ported from OpenExtras command.SbeCommands, Sbe1Command and the custom command registration.
 */
object OeCommands {
    val commands = ArrayList<OeCommand>()

    internal fun command(
        name: String,
        usage: String,
        description: String,
        alias: String = "",
        defaultToSelf: Boolean = false,
        profileArgument: Boolean = false,
        hidden: Boolean = false,
        completions: Completion = completion {},
        body: (Array<String>) -> Unit,
    ) {
        val command = OeCommand(name, usage, defaultToSelf, completions, body)
        command.description = description
        if (alias.isNotEmpty()) command.addAlias(alias)
        if (profileArgument) command.addProfileArgument()
        command.hidden = hidden
        commands.add(command)
    }

    /**
     * Registers every command, then the player's custom commands from the settings. OpenExtras read
     * the custom commands once at start-up; here they are read each time the game builds its
     * command list (joining a world).
     */
    fun init() {
        registerCalculatorCommands()
        registerProfileCommands()
        registerLobbyCommands()
        registerTrackerCommands()
        registerItemCommands()
        registerWaypointCommands()
        registerMainCommand()
        // Ported from OpenExtras config.core.SetKeyCommandHandler.
        command(
            "setkey", "setkey [key]", "Sets the Hypixel API Key",
            completions = completion { placeholder("apiKey") },
        ) { args ->
            if (args.size != 1) throw CommandUsageException()
            if (args[0].matches(Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))) {
                HypixelApi.setDeveloperApiKey(args[0])
            } else {
                ChatUtils.addMessage(legacy("§cInvalid Usage! Pass in a Hypixel API key"))
            }
        }
        val secondary = OeCommand("oe1", "oe1 [waypoint]", completions = completion { literal("waypoint") }) { args ->
            when {
                args.isEmpty() -> DelayedTask(::openSettings, 1)
                args[0] == "waypoint" -> openNextTick { WaypointFoldersScreen(null) }
                else -> throw CommandUsageException()
            }
        }
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            commands.forEach { it.register(dispatcher) }
            secondary.register(dispatcher)
            OerConfig.commands.forEach { CustomCommand(it).register(dispatcher) }
        }
    }

    private fun openSettings() {
        RenderUtils.animateNextGuiOpen = true
        mc.gui.setScreen(OerConfig.settingsScreen)
        DungeonFeatures.pendingSolverCheck = true
    }

    private fun registerMainCommand() = command(
        "oe",
        "oe [NONE/cosmetics/taming/crest/reset/help/waypoint/config/dev/settings/update/profiles/gui]",
        "Main Command. Allows for gui editing and help commands.",
        completions = completion {
            literal("taming") { placeholder("level") }
            literal("crest") { placeholder("percent") }
            literal("reset", "help", "config", "settings", "update", "profiles", "waypoint", "gui", "cosmetics")
        },
    ) { args ->
        if (args.isEmpty()) {
            DelayedTask(::openSettings, 1)
            return@command
        }
        val sub = args[0]
        when {
            sub.equals("taming", ignoreCase = true) -> {
                val level = args.getOrNull(1)?.toIntOrNull() ?: throw CommandUsageException()
                PersistentValues.tamingLevel = level
                PersistentValues.tamingMultiplier = 1.0 + level / 100.0
                ConfigManager.save()
                say("§3[OE] Your taming level has been updated!")
            }
            sub.equals("reset", ignoreCase = true) -> {
                HudManager.elements.forEach { it.resetPosition() }
                ConfigManager.save()
            }
            sub.equals("help", ignoreCase = true) -> showHelp()
            sub.equals("config", ignoreCase = true) -> {
                try {
                    ChatUtils.sendInfo("Attempting to open config locations.")
                    openPath(OpenExtrasReborn.dataDir)
                    openPath(ConfigManager.configFile)
                } catch (_: Exception) {
                    ChatUtils.sendError("Unable to open config file locations")
                }
            }
            sub.equals("crest", ignoreCase = true) -> {
                PersistentValues.crestBonus = args.getOrNull(1)?.toDoubleOrNull() ?: throw CommandUsageException()
                ConfigManager.save()
                say("§3[OE] Your crest percent has been updated!")
            }
            sub.equals("dev", ignoreCase = true) -> {
                OerConfig.devMode = !OerConfig.devMode
                ConfigManager.save()
                ChatUtils.sendInfo(if (OerConfig.devMode) "Dev mode has been enabled!" else "Dev mode has been disabled.")
                if (OerConfig.devMode) DevTools.load()
            }
            sub == "settings" -> openNextTick { SettingsTransferScreen() }
            sub == "displaySettings" -> DebugInfoDump.debugLines.forEach { ChatUtils.addMessage(it) }
            sub == "update" -> openNextTick { PatchNotesScreen.instance }
            sub == "profiles" -> openNextTick { ProfilesScreen.instance }
            sub == "mob" -> if (OerConfig.devMode) logNearbyPlayerProfiles()
            sub == "waypoint" -> openNextTick { WaypointFoldersScreen(null) }
            sub == "confirmMatriarch" -> CrimsonIsleFeatures.markMatriarchDone()
            sub == "undoMatriarch" -> CrimsonIsleFeatures.unmarkMatriarchDone()
            sub == "gui" -> OerConfig.editGuiButton = true
            sub == "cosmetics" -> DelayedTask({
                RenderUtils.animateNextGuiOpen = true
                mc.gui.setScreen(OerConfig.cosmeticsScreen)
                DungeonFeatures.pendingSolverCheck = true
            }, 1)
            else -> throw CommandUsageException()
        }
    }

    private fun showHelp() {
        ChatUtils.addMessage(legacy("§c§m--------------§c[ §dOpenExtras Reborn §c]").append(legacy("§r§c§m--------------")))
        for (command in commands) {
            if (command.hidden) continue
            val line = withHover(" §a◆ /" + command.name + " §8(Hover for usage)", "§e" + command.usage)
            line.append(legacy(" §7↣" + command.description))
            ChatUtils.addMessage(line)
        }
        say("§c§m--------------------------------------------")
    }

    /** The developer "mob" check: logs the skin properties of the players within 5 blocks. */
    private fun logNearbyPlayerProfiles() {
        val self = mc.player ?: return
        val players = mc.level?.players()?.filter { it.distanceToSqr(self) < 25.0 }.orEmpty()
        if (players.isEmpty()) {
            ChatUtils.sendError("No mobs found.")
            return
        }
        for (player: Player in players) {
            if (player === self) continue
            for ((key, values) in player.gameProfile.properties().asMap()) {
                OpenExtrasReborn.LOGGER.info(key)
                for (property in values) OpenExtrasReborn.LOGGER.info(property.name() + " - " + property.value())
            }
        }
    }
}

/** The XP calculators. Ported from OpenExtras SbeCommands calcpet, calcskill and calccata. */
private fun registerCalculatorCommands() {
    OeCommands.command(
        "calcpet",
        "calcpet [com/unc/rare/epic/leg] [startLevel] [endLevel]",
        "Returns necessary exp from starting pet level to ending level",
        completions = completion { literal("com", "unc", "rare", "epic", "leg") { placeholder("startLevel") { placeholder("endLevel") } } },
    ) { args ->
        if (args.size != 3) throw CommandUsageException()
        val offset = when {
            args[0].equals("com", ignoreCase = true) -> 0
            args[0].equals("unc", ignoreCase = true) -> 6
            args[0].equals("rare", ignoreCase = true) -> 11
            args[0].equals("epic", ignoreCase = true) -> 16
            args[0].equals("leg", ignoreCase = true) -> 20
            else -> throw CommandUsageException()
        }
        val start = args[1].toInt() + offset - 1
        val end = offset + args[2].toInt() - 1
        say(LINE)
        say("§b§lPet XP Required: §6§l" + formatNumber((XpTables.PET[end] - XpTables.PET[start]).toLong()))
        say(LINE)
    }

    OeCommands.command(
        "calcskill",
        "calcskill [startLevel] [endLevel]",
        "Returns necessary exp from starting skill level to ending level",
        completions = completion { placeholder("startLevel") { placeholder("endLevel") } },
    ) { args ->
        val start: Int
        val end: Int
        when (args.size) {
            1 -> {
                start = 0
                end = args[0].toInt()
            }
            2 -> {
                start = args[0].toInt()
                end = args[1].toInt()
            }
            else -> throw CommandUsageException()
        }
        say(LINE)
        say("§b§lSkill XP Required: §6§l" + formatNumber((XpTables.SKILL[end] - XpTables.SKILL[start]).toLong()))
        say(LINE)
    }

    OeCommands.command(
        "calccata",
        "calccata [startLevel] [endLevel]",
        "Returns necessary exp from starting catacombs level to ending level\n\n§bInformation Commands:\n",
        completions = completion { placeholder("startLevel") { placeholder("endLevel") } },
    ) { args ->
        when (args.size) {
            1 -> {
                val target = parseLevel(args[0])
                val current = HypixelApi.fetchCatacombsXp(OpenExtrasReborn.sessionUuid)
                say(LINE)
                say("§b§lCatacombs XP Required: §6§l" + formatNumber(catacombsXpAt(target) - current))
                say(LINE)
            }
            2 -> {
                val start = parseLevel(args[0])
                val end = parseLevel(args[1])
                if (start < 0.0 || start > end || end > 50.0) throw CommandUsageException()
                val startXp = if (start == 0.0) 0L else catacombsXpAt(start)
                say(LINE)
                say("§b§lCatacombs XP Required: §6§l" + formatNumber(catacombsXpAt(end) - startXp))
                say(LINE)
            }
            else -> throw CommandUsageException()
        }
    }
}

/** A level that may have decimals ("23.5"); a zero or unreadable decimal is read as a whole number. */
private fun parseLevel(text: String): Double {
    var level = 0.0
    if (text.contains(".")) {
        try {
            level = text.toDouble()
        } catch (_: Exception) {
        }
    }
    if (level == 0.0) level = text.toInt().toDouble()
    return level
}

/** The total Catacombs XP at a (possibly fractional) level, interpolated below 50. */
private fun catacombsXpAt(level: Double): Long {
    val whole = level.toInt()
    var xp = XpTables.CATACOMBS[whole - 1]
    if (whole < 50) xp = (xp + (XpTables.CATACOMBS[whole] - XpTables.CATACOMBS[whole - 1]) * (level - whole)).toLong()
    return xp
}
