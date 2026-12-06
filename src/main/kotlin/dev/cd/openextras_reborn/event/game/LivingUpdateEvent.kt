package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.LivingEntity

/** Forge's `LivingUpdateEvent`, client side: a living entity is about to tick; cancelling skips the tick. */
@Cancelable
class LivingUpdateEvent(val entity: LivingEntity) : Event()
