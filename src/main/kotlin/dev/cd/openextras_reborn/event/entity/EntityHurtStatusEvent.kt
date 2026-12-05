package dev.cd.openextras_reborn.event.entity

import net.minecraft.world.entity.LivingEntity

/** The server says an entity was hurt. Ported from OpenExtras event.entity.EntityHurtStatusEvent. */
class EntityHurtStatusEvent(entity: LivingEntity) : EntityStatusEvent(entity)
