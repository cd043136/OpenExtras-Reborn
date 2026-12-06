package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.misc.PartyFeatures
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import java.util.ArrayDeque
import java.util.Queue

/**
 * The mod's own chat output. Messages sent before the player exists wait in [pendingMessages]
 * (GeneralFeatures shows them on join).
 *
 * Ported from OpenExtras common.data.ChatUtils.
 */
object ChatUtils {
    val pendingMessages: Queue<Component> = ArrayDeque()

    fun addMessage(component: Component) {
        if (Minecraft.getInstance().player != null) displayMessage(component) else pendingMessages.add(component)
    }

    /** OpenExtras's ObjectChatComponent: the object's toString as a message. */
    fun addMessage(obj: Any) {
        addMessage(TextCompat.fromLegacy(obj.toString()))
    }

    fun sendError(text: String) {
        addMessage(TextCompat.fromLegacy(OpenExtrasReborn.CHAT_PREFIX + "§c" + text))
    }

    fun sendInfo(text: String) {
        addMessage(TextCompat.fromLegacy(OpenExtrasReborn.CHAT_PREFIX + text))
    }

    /** Shows [component] in chat; without timestamps it goes through ClientChatReceivedEvent (type 1). */
    fun displayMessage(component: Component) {
        val mc = Minecraft.getInstance()
        if (!mc.isSameThread) {
            // Commands run on threads of their own; chat is only safe to touch on the client thread.
            mc.execute { displayMessage(component) }
            return
        }
        val player = mc.player ?: return
        if (!OerConfig.timestamps) {
            val event = ClientChatReceivedEvent(1, component)
            EventBus.post(event)
            if (!event.isCanceled) player.sendSystemMessage(component)
            return
        }
        player.sendSystemMessage(component)
    }

    /** Sends [text] once the queued commands before it have gone out (one per second). */
    fun queueCommand(text: String) {
        PartyFeatures.commandQueue.add(text)
    }

    /** Takes the newest message out of the chat history and keeps the scroll position. */
    fun removeNewestLine() {
        val chat = Minecraft.getInstance().gui.hud.chat
        if (chat.allMessages.isEmpty()) return
        chat.allMessages.removeAt(0)
        val scrollPos = chat.chatScrollbarPos
        chat.rescaleChat()
        chat.scrollChat(scrollPos - 1)
    }
}
