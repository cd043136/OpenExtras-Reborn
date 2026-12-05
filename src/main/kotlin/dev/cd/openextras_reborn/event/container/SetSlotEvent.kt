package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Event
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.world.item.ItemStack

/** The server set one slot. Ported from OpenExtras event.container.SetSlotEvent. */
class SetSlotEvent(packet: ClientboundContainerSetSlotPacket) : Event() {
    val windowId: Int = packet.containerId
    val stack: ItemStack = packet.item
    val slot: Int = packet.slot
}
