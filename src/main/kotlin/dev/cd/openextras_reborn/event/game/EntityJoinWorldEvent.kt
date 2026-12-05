package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.entity.Entity

/** Forge's `EntityJoinWorldEvent`, client side: an entity was added to the level. */
class EntityJoinWorldEvent(@JvmField val entity: Entity, @JvmField val world: ClientLevel) : Event()
