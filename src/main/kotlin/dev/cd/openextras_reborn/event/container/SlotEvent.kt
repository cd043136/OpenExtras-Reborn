package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot

/**
 * Something happens to a slot of a container screen. Draw events carry the [graphics] to draw
 * with (1.8.9 drew straight to the screen; 26.3 needs the extractor).
 *
 * Ported from OpenExtras event.container.SlotEvent.
 */
@Cancelable
open class SlotEvent(@JvmField var slot: Slot, @JvmField var container: AbstractContainerScreen<*>) : Event() {
    @JvmField var type: SlotEventType = SlotEventType.NONE

    /** Set for draw events. */
    @JvmField var graphics: GuiGraphicsExtractor? = null

    /** Fills the slot's 16×16 area with [color] (ARGB), under the item. */
    fun highlightSlot(slot: Slot, color: Int) {
        val g = graphics ?: return
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color)
    }

    fun highlightSlotRgba(slot: Slot, red: Int, green: Int, blue: Int, alpha: Int) {
        highlightSlot(slot, (alpha shl 24) or (red shl 16) or (green shl 8) or blue)
    }
}
