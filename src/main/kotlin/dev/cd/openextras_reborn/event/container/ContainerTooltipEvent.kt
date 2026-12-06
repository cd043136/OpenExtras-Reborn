package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

/**
 * A container screen is about to show the tooltip of the hovered item; cancelling hides it.
 * Ported from OpenExtras event.container.ContainerTooltipEvent.
 */
@Cancelable
class ContainerTooltipEvent(
    val mouseX: Int,
    val mouseY: Int,
    val container: AbstractContainerScreen<*>,
    /** The screen's draw context, for drawing another tooltip (1.8.9 drew straight to the screen). */
    val graphics: GuiGraphicsExtractor? = null,
) : Event()
