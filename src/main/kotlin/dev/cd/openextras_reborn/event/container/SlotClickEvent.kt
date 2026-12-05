package dev.cd.openextras_reborn.event.container

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot

/**
 * A slot was clicked. [clickType] is the click's `ContainerInput` id, which keeps 1.8.9's numbers
 * (0 pick up, 1 shift click, 2 hotbar swap, 3 middle click, 4 throw, ...).
 *
 * Ported from OpenExtras event.container.SlotClickEvent.
 */
class SlotClickEvent(
    slot: Slot,
    container: AbstractContainerScreen<*>,
    @JvmField var slotId: Int,
    @JvmField var mouseButton: Int,
    @JvmField var clickType: Int,
) : SlotEvent(slot, container) {
    init {
        type = SlotEventType.CLICK
    }
}
