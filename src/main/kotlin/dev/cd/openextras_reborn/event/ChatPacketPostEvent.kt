package dev.cd.openextras_reborn.event

import net.minecraft.network.chat.Component

/** Posted after a chat packet was read. Ported from OpenExtras event.ChatPacketPostEvent. */
@Cancelable
class ChatPacketPostEvent(type: Byte, message: Component) : ChatPacketEvent(type, message)
