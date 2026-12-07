package dev.cd.openextras_reborn.command

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.exceptions.HttpResponseCodeException
import dev.cd.openextras_reborn.common.exceptions.InvalidPlayerNameException
import dev.cd.openextras_reborn.common.exceptions.InvalidProfileNameException
import dev.cd.openextras_reborn.config.core.OerConfig
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.Minecraft

/**
 * A client command of the mod. Its arguments are the text after the name split on spaces, as
 * 1.8.9's command handler did; it runs on a thread of its own, and a missing argument means the
 * player's own name when [defaultToSelf] is set. Errors become chat messages. A lone argument is
 * completed with the names in the tab list.
 *
 * Ported from OpenExtras command.SbeCommand (with CommandExecutor and its reflective executors).
 */
open class OeCommand(
    val name: String,
    usage: String,
    private val defaultToSelf: Boolean = false,
    private val executor: (Array<String>) -> Unit,
) {
    var usage: String = usage
        private set
    var description = "N/A"
    var hidden = false
    val aliases = ArrayList<String>()

    val usageMessage: String get() = "Improper Usage. /$usage"

    /** Adds an alias, which also goes into the usage: "(name|alias) arguments". */
    fun addAlias(alias: String) {
        aliases.add(alias)
        val names = (listOf(name) + aliases).joinToString("|")
        usage = if (usage.contains(" ")) String.format("(%s) %s", names, usage.split(" ", limit = 2)[1]) else "($names)"
    }

    fun addProfileArgument() {
        usage += " (profileName)"
    }

    fun run(arguments: Array<String>) {
        if (Minecraft.getInstance().player == null) return
        val args = if (arguments.isEmpty() && defaultToSelf) arrayOf(OpenExtrasReborn.username) else arguments
        Thread {
            try {
                executor(args)
            } catch (_: CommandUsageException) {
                ChatUtils.sendInfo("§c$usageMessage")
            } catch (_: InvalidProfileNameException) {
                ChatUtils.sendError("Improper Profile Name. Use /sbprofiles [username] to find active profiles.")
            } catch (_: InvalidPlayerNameException) {
                ChatUtils.sendError("Invalid Username!")
            } catch (e: HttpResponseCodeException) {
                ChatUtils.sendError(e.message ?: "")
            } catch (e: Throwable) {
                if (OerConfig.devMode) e.printStackTrace()
                ChatUtils.sendError("§cAn Error Occurred")
            }
        }.start()
    }

    /** Names in the tab list starting with [prefix] (any case), without Hypixel's "!" entries. */
    open fun tabCompletions(prefix: String): List<String> {
        val connection = Minecraft.getInstance().connection ?: return emptyList()
        return connection.onlinePlayers.map { it.profile.name() }
            .filter { !it.startsWith("!") && it.lowercase().startsWith(prefix.lowercase()) }
    }

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        val suggestions = SuggestionProvider<FabricClientCommandSource> { _, builder ->
            val text = builder.remaining
            if (!text.contains(" ")) tabCompletions(text).forEach(builder::suggest)
            builder.buildFuture()
        }
        for (literal in listOf(name) + aliases) {
            dispatcher.register(
                ClientCommands.literal(literal)
                    .executes { run(emptyArray()); 1 }
                    .then(
                        ClientCommands.argument("arguments", StringArgumentType.greedyString())
                            .suggests(suggestions)
                            .executes { run(splitArguments(it)); 1 },
                    ),
            )
        }
    }

    private fun splitArguments(context: CommandContext<FabricClientCommandSource>): Array<String> =
        StringArgumentType.getString(context, "arguments").split(" ").dropLastWhile { it.isEmpty() }.toTypedArray()
}

/**
 * A command the player made in the settings' custom command list: runs "/value arguments" (another
 * client command or the server's).
 *
 * Ported from OpenExtras command.CustomCommand and CustomCommandExecutor.
 */
class CustomCommand(entry: KeyValueEntry) : OeCommand(entry.key, entry.key, executor = { args ->
    val text = "/" + (listOf(entry.value) + args).joinToString(" ")
    val mc = Minecraft.getInstance()
    mc.execute { mc.player?.connection?.sendCommand(text.substring(1)) }
})
