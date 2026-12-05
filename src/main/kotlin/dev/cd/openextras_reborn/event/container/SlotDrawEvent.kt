package dev.cd.openextras_reborn.event.container

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot

/** A slot is drawn, before its item. Ported from OpenExtras event.container.SlotDrawEvent. */
open class SlotDrawEvent(slot: Slot, container: AbstractContainerScreen<*>) : SlotEvent(slot, container) {
    init {
        type = SlotEventType.DEFAULT
    }
}
