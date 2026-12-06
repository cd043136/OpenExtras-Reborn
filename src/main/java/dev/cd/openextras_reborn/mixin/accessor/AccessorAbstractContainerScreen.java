package dev.cd.openextras_reborn.mixin.accessor;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Ported from OpenExtras mixin.accessor.AccessorGuiContainer. */
@Mixin(AbstractContainerScreen.class)
public interface AccessorAbstractContainerScreen {
    @Accessor("leftPos")
    int getOerLeftPos();

    @Accessor("topPos")
    int getOerTopPos();

    @Accessor("imageWidth")
    int getOerImageWidth();

    @Accessor("imageHeight")
    int getOerImageHeight();

    @Accessor("hoveredSlot")
    @Nullable Slot getOerHoveredSlot();

    @Invoker("extractSlot")
    void invokeOerExtractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY);

    @Invoker("slotClicked")
    void invokeOerSlotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput);
}
