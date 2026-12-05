package dev.cd.openextras_reborn.screens.menus

import dev.cd.openextras_reborn.common.util.TextCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.SimpleContainer
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * A 54-slot chest filled by the mod (the inventory viewer); once [lock]ed its slots don't change.
 *
 * Ported from OpenExtras screens.menus.FakeInventory.
 */
class LockedContainer(val title: String) : SimpleContainer(54) {
    private var locked = false

    override fun setItem(slot: Int, itemStack: ItemStack) {
        if (!locked) super.setItem(slot, itemStack)
    }

    fun lock(): LockedContainer {
        locked = true
        return this
    }
}

/**
 * A chest screen for a [LockedContainer] where clicks do nothing.
 *
 * Ported from OpenExtras screens.menus.FakeGuiChest.
 */
class ViewOnlyChestScreen(container: LockedContainer) : ContainerScreen(
    ChestMenu.sixRows(0, Minecraft.getInstance().player!!.inventory, container),
    Minecraft.getInstance().player!!.inventory,
    TextCompat.fromLegacy(container.title),
) {
    override fun slotClicked(slot: Slot, slotId: Int, buttonNum: Int, containerInput: ContainerInput) {}
}
