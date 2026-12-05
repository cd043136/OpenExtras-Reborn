package dev.cd.openextras_reborn.event.container

import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.inventory.Slot

/**
 * A chest slot is drawn, before its item. [chestName] is the window title as plain text, as
 * 1.8.9's `lowerChestInventory.getName()` gave it.
 *
 * Ported from OpenExtras event.container.ChestSlotDrawEvent.
 */
class ChestSlotDrawEvent(slot: Slot, @JvmField var chest: ContainerScreen) : SlotDrawEvent(slot, chest) {
    @JvmField var chestName: String = chest.title.string

    init {
        type = SlotEventType.CHEST
    }
}
