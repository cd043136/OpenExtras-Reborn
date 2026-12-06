package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Shadow;
import dev.cd.openextras_reborn.event.hooks.ItemRenderHooks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras MixinGuiIngame: rarity backgrounds behind hotbar items; and hidden titles. */
@Mixin(Hud.class)
public abstract class MixinHud {
    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void oer$beforeHotbarSlot(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker deltaTracker, Player player, ItemStack stack, int seed, CallbackInfo ci) {
        ItemRenderHooks.beforeHotbarItem(graphics, stack, x, y);
    }

    @Shadow
    private @Nullable Component title;

    /** Hide Dicer Messages: titles with "DROP!" (from OpenExtras render.MixinGuiIngameForge). */
    @Inject(method = "extractTitle", at = @At("HEAD"), cancellable = true)
    private void oer$hideTitle(CallbackInfo ci) {
        if (RenderHooks.hideTitle(this.title)) ci.cancel();
    }
}
