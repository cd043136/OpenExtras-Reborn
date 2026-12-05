package dev.cd.openextras_reborn.skyblock.hud.dispatch

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.listener.ActionBarListener
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import net.minecraft.client.Minecraft

/**
 * Hands every incoming chat line to the [ChatListener]s, and every action bar line to the
 * [ActionBarListener]s, before any other handler and even when cancelled.
 *
 * Ported from OpenExtras skyblock.hud.dispatch.ChatDispatcher.
 */
object ChatDispatcher {
    private val chatListeners: MutableSet<ChatListener> = HashSet()
    private val actionBarListeners: MutableSet<ChatListener> = HashSet()

    fun register(listener: ChatListener) {
        if (listener is ActionBarListener) actionBarListeners.add(listener) else chatListeners.add(listener)
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        val text = TextCompat.formattedText(event.message)
        val cleanText = Utils.stripFormatting(text)
        val containsColon = cleanText.contains(":")
        val (listeners, kind) = if (event.type == 2.toByte()) actionBarListeners to "hotbar" else chatListeners to "chat"
        for (listener in listeners) {
            try {
                listener.onChatMessage(event, cleanText, text, containsColon)
            } catch (e: Exception) {
                if (!OerConfig.showErrorMessage) continue
                OpenExtrasReborn.LOGGER.error("${e.cause} caught at class: ${listener.javaClass}")
                // OpenExtras's message starts with a NUL and a literal "a7c" instead of a colour code.
                val message = "\u0000a7cAn error was caught while attempting to handle $kind messages. Please send the log file in support. You can disable this message by turning off §a\"Show Error Messages\"§c, but some features may not work as intended."
                Minecraft.getInstance().player?.sendSystemMessage(TextCompat.fromLegacy(message))
            }
        }
    }
}
