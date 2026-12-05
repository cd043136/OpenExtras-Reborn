package dev.cd.openextras_reborn.event.entity

import net.minecraft.world.entity.LivingEntity

/** The server says an entity died. Ported from OpenExtras event.entity.EntityDeathStatusEvent. */
class EntityDeathStatusEvent(entity: LivingEntity) : EntityStatusEvent(entity)
