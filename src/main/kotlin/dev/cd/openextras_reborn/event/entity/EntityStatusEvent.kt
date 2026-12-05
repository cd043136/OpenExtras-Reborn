package dev.cd.openextras_reborn.event.entity

import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.LivingEntity

/** Ported from OpenExtras event.entity.EntityStatusEvent. */
open class EntityStatusEvent(@JvmField var entity: LivingEntity) : Event()
