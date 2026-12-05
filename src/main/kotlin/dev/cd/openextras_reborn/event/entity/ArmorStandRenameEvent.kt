package dev.cd.openextras_reborn.event.entity

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * An armour stand's name changed. Names are legacy `§` strings, as in 1.8.9. A handler may
 * change [newName]; cancelling removes the armour stand.
 *
 * Ported from OpenExtras event.entity.ArmorStandRenameEvent.
 */
@Cancelable
class ArmorStandRenameEvent(
    @JvmField var armorStand: ArmorStand,
    @JvmField var newName: String,
    vararg previous: String,
) : Event() {
    @JvmField var firstName: Boolean = previous.isEmpty()
    @JvmField var oldName: String = previous.firstOrNull() ?: ""
}
