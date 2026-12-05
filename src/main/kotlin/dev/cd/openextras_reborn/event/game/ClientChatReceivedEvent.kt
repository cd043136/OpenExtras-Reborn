package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.network.chat.Component

/**
 * Forge's `ClientChatReceivedEvent`: a server message is about to be shown, on the main thread.
 * [type] is 0 for chat and 2 for the action bar. Handlers may replace [message] or cancel.
 */
@Cancelable
class ClientChatReceivedEvent(@JvmField val type: Byte, @JvmField var message: Component) : Event()
