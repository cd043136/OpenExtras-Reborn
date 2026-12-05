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
    var armorStand: ArmorStand,
    var newName: String,
    vararg previous: String,
) : Event() {
    var firstName: Boolean = previous.isEmpty()
    var oldName: String = previous.firstOrNull() ?: ""
}
