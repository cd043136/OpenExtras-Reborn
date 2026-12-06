package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Custom and highlighted skull textures on head items. Ported from OpenExtras game.MixinItemStack. */
@Mixin(PlayerHeadSpecialRenderer.class)
public abstract class MixinPlayerHeadSpecialRenderer {
    @Redirect(method = "extractArgument", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object oer$getProfile(ItemStack stack, DataComponentType<?> type) {
        return FeatureHooks.skullProfile(stack, (ResolvableProfile) stack.get(type));
    }
}
