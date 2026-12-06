package dev.cd.openextras_reborn.screens.guieditor

import com.mojang.authlib.GameProfile
import net.minecraft.client.Minecraft
import net.minecraft.client.player.RemotePlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack

/**
 * A copy of the player to draw in menus, wearing whatever armour it is given. It stands far away
 * (3,000,000 on every axis), so no name tag is drawn. The skin is the player's own, from the tab
 * list (OpenExtras loaded it from the session service).
 *
 * Ported from OpenExtras screens.guieditor.FakePlayerEntity.
 */
open class FakePlayerEntity : RemotePlayer(
    Minecraft.getInstance().level!!,
    Minecraft.getInstance().player!!.let { GameProfile(it.uuid, it.name.string) },
) {
    init {
        setPos(3000000.0, 3000000.0, 3000000.0)
    }

    /** Puts on [stack] in armour slot [index] (0 boots to 3 helmet, as 1.8.9 numbered them); null is ignored. */
    fun setArmorPiece(index: Int, stack: ItemStack?) {
        if (index in 0..3 && stack != null) setItemSlot(ARMOR_SLOTS[index], stack)
    }

    /** The armour in slot [index] (0 boots to 3 helmet), null when empty. */
    fun getCurrentArmor(index: Int): ItemStack? = getItemBySlot(ARMOR_SLOTS[index]).takeUnless { it.isEmpty }

    private companion object {
        val ARMOR_SLOTS = arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)
    }
}
