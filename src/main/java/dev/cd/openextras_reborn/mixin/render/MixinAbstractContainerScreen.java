package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import dev.cd.openextras_reborn.event.hooks.PacketEventHooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras render.MixinGuiContainer: slot draw, slot click and tooltip events. */
@Mixin(AbstractContainerScreen.class)
public abstract class MixinAbstractContainerScreen {
    @Inject(
        method = "extractSlot",
        at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;III)V")
        },
        cancellable = true
    )
    private void oer$beforeSlotItem(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (PacketEventHooks.onDrawSlot(graphics, slot, (AbstractContainerScreen<?>) (Object) this, false)) {
            ci.cancel();
        }
    }

    @Inject(
        method = "extractSlot",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"),
        cancellable = true
    )
    private void oer$beforeSlotDecorations(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (PacketEventHooks.onDrawSlot(graphics, slot, (AbstractContainerScreen<?>) (Object) this, true)) {
            ci.cancel();
        }
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void oer$onSlotClicked(Slot slot, int slotId, int buttonNum, ContainerInput input, CallbackInfo ci) {
        if (PacketEventHooks.onSlotClick(slot, (AbstractContainerScreen<?>) (Object) this, slotId, buttonNum, input.id())) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void oer$onTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (GameEventHooks.onContainerTooltip((AbstractContainerScreen<?>) (Object) this, graphics, mouseX, mouseY)) {
            ci.cancel();
        }
    }
}
