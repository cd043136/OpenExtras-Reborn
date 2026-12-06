package dev.cd.openextras_reborn.event.hooks

import dev.cd.openextras_reborn.common.data.BackpackPreview
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.features.ContainerScreenFeatures
import dev.cd.openextras_reborn.features.PetSwapMenu
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot

/**
 * The container screen mixin's bodies: the slot events first, then the container features and
 * the pets chest, in OpenExtras's order (a cancelled click still reaches the container rules,
 * but not the pets chest).
 *
 * Ported from OpenExtras render.MixinGuiContainer and MixinGuiContainerPets.
 */
object ContainerScreenHooks {
    @JvmStatic
    fun onInit(screen: AbstractContainerScreen<*>) {
        ContainerScreenFeatures.onInit(screen)
        PetSwapMenu.onInit(screen)
    }

    @JvmStatic
    fun beforeSlotItem(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, slot: Slot): Boolean {
        val cancel = PacketEventHooks.onDrawSlot(g, slot, screen, false)
        return PetSwapMenu.onSlotItem(screen, g, slot) || cancel
    }

    @JvmStatic
    fun beforeSlotDecorations(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, slot: Slot): Boolean {
        val cancel = PacketEventHooks.onDrawSlot(g, slot, screen, true)
        return ContainerScreenFeatures.onSlotOverlay(screen, g, slot) || cancel
    }

    @JvmStatic
    fun onSlotClicked(screen: AbstractContainerScreen<*>, slot: Slot?, slotId: Int, button: Int, input: ContainerInput): Boolean {
        var cancel = PacketEventHooks.onSlotClick(slot, screen, slotId, button, input.id())
        cancel = ContainerScreenFeatures.onSlotClicked(screen, slot, slotId, button, input.id()) || cancel
        if (cancel) return true
        return PetSwapMenu.onSlotClicked(screen, slot, button, input)
    }

    @JvmStatic
    fun onTooltip(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int): Boolean {
        // Frozen previews keep item tooltips from covering them (from OpenExtras render.MixinGuiScreenTooltip).
        if (OerConfig.freezePreviews && BackpackPreview.previewFrozen) return true
        if (GameEventHooks.onContainerTooltip(screen, g, mouseX, mouseY)) return true
        return PetSwapMenu.onTooltip(screen, g, (screen as AccessorAbstractContainerScreen).oerHoveredSlot, mouseX, mouseY)
    }

    @JvmStatic
    fun beforeContents(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor) {
        ContainerScreenFeatures.onRenderBackground(screen, g)
    }

    @JvmStatic
    fun afterRender(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        ContainerScreenFeatures.onRenderAfter(screen, g, mouseX, mouseY)
        PetSwapMenu.onRenderAfter(screen)
    }

    @JvmStatic
    fun onMouseClicked(screen: AbstractContainerScreen<*>, event: MouseButtonEvent) {
        ContainerScreenFeatures.onMouseClicked(screen, event)
    }

    @JvmStatic
    fun onKeyPressed(screen: AbstractContainerScreen<*>, event: KeyEvent): Boolean = ContainerScreenFeatures.onKeyPressed(screen, event)
}
