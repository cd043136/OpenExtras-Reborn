package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

/**
 * A container screen is about to show the tooltip of the hovered item; cancelling hides it.
 * Ported from OpenExtras event.container.ContainerTooltipEvent.
 */
@Cancelable
class ContainerTooltipEvent(
    @JvmField val mouseX: Int,
    @JvmField val mouseY: Int,
    @JvmField val container: AbstractContainerScreen<*>,
) : Event()
