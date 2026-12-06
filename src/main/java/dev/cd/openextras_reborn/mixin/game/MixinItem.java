package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Pickonimbus's durability bar. Ported from OpenExtras game.MixinItem. */
@Mixin(Item.class)
public abstract class MixinItem {
    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true)
    private void oer$isBarVisible(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (FeatureHooks.pickonimbusWear(stack) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getBarWidth", at = @At("HEAD"), cancellable = true)
    private void oer$getBarWidth(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        Double wear = FeatureHooks.pickonimbusWear(stack);
        if (wear != null) {
            cir.setReturnValue(FeatureHooks.durabilityBarWidth(wear));
        }
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true)
    private void oer$getBarColor(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        Double wear = FeatureHooks.pickonimbusWear(stack);
        if (wear != null) {
            cir.setReturnValue(FeatureHooks.durabilityBarColor(wear));
        }
    }
}
