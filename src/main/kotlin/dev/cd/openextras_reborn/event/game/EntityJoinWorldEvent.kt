package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.entity.Entity

/** Forge's `EntityJoinWorldEvent`, client side: an entity is about to be added; cancelling keeps it out. */
@Cancelable
class EntityJoinWorldEvent(val entity: Entity, val world: ClientLevel) : Event()
