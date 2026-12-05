package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.LivingEntity

/**
 * Forge's `LivingDeathEvent` as the 1.8.9 client saw it: the server reported an entity's death
 * (entity event 3).
 */
class LivingDeathEvent(@JvmField val entity: LivingEntity) : Event()
