package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Dyed Armor, for the item icon and the worn armour. Ported from OpenExtras game.MixinItemArmor. */
@Mixin(DyedItemColor.class)
public abstract class MixinDyedItemColor {
    @Inject(method = "getOrDefault", at = @At("HEAD"), cancellable = true)
    private static void oer$getOrDefault(ItemStack stack, int defaultColor, CallbackInfoReturnable<Integer> cir) {
        Integer color = FeatureHooks.customArmorColor(stack);
        if (color != null) {
            cir.setReturnValue(color);
        }
    }
}
