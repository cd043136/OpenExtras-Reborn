package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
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
    @JvmField
    val pendingMessages: Queue<Component> = ArrayDeque()

    @JvmStatic
    fun addMessage(component: Component) {
        if (Minecraft.getInstance().player != null) displayMessage(component) else pendingMessages.add(component)
    }

    /** OpenExtras's ObjectChatComponent: the object's toString as a message. */
    @JvmStatic
    fun addMessage(obj: Any) {
        addMessage(TextCompat.fromLegacy(obj.toString()))
    }

    @JvmStatic
    fun sendError(text: String) {
        addMessage(TextCompat.fromLegacy(OpenExtrasReborn.getChatPrefix() + "§c" + text))
    }

    @JvmStatic
    fun sendInfo(text: String) {
        addMessage(TextCompat.fromLegacy(OpenExtrasReborn.getChatPrefix() + text))
    }

    /** Shows [component] in chat; without timestamps it goes through ClientChatReceivedEvent (type 1). */
    @JvmStatic
    fun displayMessage(component: Component) {
        val player = Minecraft.getInstance().player ?: return
        if (!OerConfig.timestamps) {
            val event = ClientChatReceivedEvent(1, component)
            EventBus.post(event)
            if (!event.isCanceled) player.sendSystemMessage(component)
            return
        }
        player.sendSystemMessage(component)
    }

    @JvmStatic
    fun queueCommand(text: String) {
        // TODO(port-link): PartyFeatures.getCommandQueue().add(text)
    }
}
