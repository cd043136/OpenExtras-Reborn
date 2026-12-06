package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.ContainerScreenHooks;
import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ported from OpenExtras render.MixinGuiContainer and MixinGuiContainerPets: slot draw, slot
 * click and tooltip events, and the container screen features; and the reward chest profit title
 * (from OpenExtras render.MixinGuiChest).
 */
@Mixin(AbstractContainerScreen.class)
public abstract class MixinAbstractContainerScreen {
    private AbstractContainerScreen<?> oer$self() {
        return (AbstractContainerScreen<?>) (Object) this;
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void oer$onInit(CallbackInfo ci) {
        ContainerScreenHooks.onInit(oer$self());
    }

    @Inject(method = "extractContents", at = @At("HEAD"))
    private void oer$beforeContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        ContainerScreenHooks.beforeContents(oer$self(), graphics);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void oer$afterRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        ContainerScreenHooks.afterRender(oer$self(), graphics, mouseX, mouseY);
    }

    @Inject(
        method = "extractSlot",
        at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;III)V")
        },
        cancellable = true
    )
    private void oer$beforeSlotItem(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (ContainerScreenHooks.beforeSlotItem(oer$self(), graphics, slot)) {
            ci.cancel();
        }
    }

    @Inject(
        method = "extractSlot",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"),
        cancellable = true
    )
    private void oer$beforeSlotDecorations(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (ContainerScreenHooks.beforeSlotDecorations(oer$self(), graphics, slot)) {
            ci.cancel();
        }
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void oer$onSlotClicked(Slot slot, int slotId, int buttonNum, ContainerInput input, CallbackInfo ci) {
        if (ContainerScreenHooks.onSlotClicked(oer$self(), slot, slotId, buttonNum, input)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void oer$onTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (ContainerScreenHooks.onTooltip(oer$self(), graphics, mouseX, mouseY)) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void oer$onMouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        ContainerScreenHooks.onMouseClicked(oer$self(), event);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void oer$onKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ContainerScreenHooks.onKeyPressed(oer$self(), event)) {
            cir.setReturnValue(true);
        }
    }

    @Shadow
    @Final
    protected Component playerInventoryTitle;

    @Shadow
    protected int imageHeight;

    @Inject(method = "extractLabels", at = @At("HEAD"))
    private void oer$beforeLabels(GuiGraphicsExtractor graphics, int xm, int ym, CallbackInfo ci) {
        RenderHooks.onContainerLabels(oer$self(), graphics, this.playerInventoryTitle, this.imageHeight);
    }
}
