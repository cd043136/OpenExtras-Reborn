package dev.cd.openextras_reborn.event.entity

import dev.cd.openextras_reborn.event.Event
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket

/** Ported from OpenExtras event.entity.EntitiesDestroyedEvent. */
class EntitiesDestroyedEvent(packet: ClientboundRemoveEntitiesPacket) : Event() {
    @JvmField val entityIds: IntArray = packet.entityIds.toIntArray()
}
