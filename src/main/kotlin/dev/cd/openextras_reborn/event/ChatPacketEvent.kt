package dev.cd.openextras_reborn.event

import net.minecraft.network.chat.Component

/**
 * A chat packet from the server. [type] keeps 1.8.9's values: 0 for chat, 2 for the action bar
 * (26.3's `overlay` flag).
 *
 * Ported from OpenExtras event.ChatPacketEvent.
 */
open class ChatPacketEvent(@JvmField val type: Byte, @JvmField var message: Component) : Event()
