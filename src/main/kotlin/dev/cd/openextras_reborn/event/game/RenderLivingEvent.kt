package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.LivingEntity

/**
 * Forge's RenderLivingEvent: a living entity is drawn. [Pre] is posted while 26.3 copies the
 * entity into its render state (MixinLivingEntityRenderer), so changes made to the entity show in
 * the same frame. It can't be cancelled yet.
 */
open class RenderLivingEvent(val entity: LivingEntity) : Event() {
    class Pre(entity: LivingEntity) : RenderLivingEvent(entity)
}
