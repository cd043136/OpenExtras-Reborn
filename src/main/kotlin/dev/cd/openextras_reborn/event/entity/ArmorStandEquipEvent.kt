package dev.cd.openextras_reborn.event.entity

import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.ItemStack

/**
 * An armour stand got an item. [slot] keeps 1.8.9's numbering: 0 held item, 1 boots, 2 leggings,
 * 3 chestplate, 4 helmet. [skullTexture] is the head's texture value, or "".
 *
 * Ported from OpenExtras event.entity.ArmorStandEquipEvent.
 */
class ArmorStandEquipEvent(
    @JvmField val armorStand: ArmorStand,
    @JvmField val slot: Int,
    @JvmField val stack: ItemStack,
) : Event() {
    @JvmField val skullTexture: String = try {
        Utils.getSkullTexture(stack) ?: ""
    } catch (_: Exception) {
        ""
    }
}
