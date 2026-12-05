package dev.cd.openextras_reborn.event

import net.minecraft.network.chat.Component

/**
 * Posted before a chat packet is handled; cancelling it drops the packet.
 * Ported from OpenExtras event.ChatPacketReceivedEvent.
 */
@Cancelable
class ChatPacketReceivedEvent(type: Byte, message: Component) : ChatPacketEvent(type, message)
