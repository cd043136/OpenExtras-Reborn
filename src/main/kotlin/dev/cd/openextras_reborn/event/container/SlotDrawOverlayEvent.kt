package dev.cd.openextras_reborn.event.container

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot

/**
 * A slot is drawn, after its item and before the count/durability decorations.
 * Ported from OpenExtras event.container.SlotDrawOverlayEvent.
 */
class SlotDrawOverlayEvent(slot: Slot, container: AbstractContainerScreen<*>) : SlotEvent(slot, container) {
    init {
        type = SlotEventType.TOP
    }
}
