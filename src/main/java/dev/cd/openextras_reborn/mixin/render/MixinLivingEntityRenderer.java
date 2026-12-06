package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge's RenderLivingEvent.Pre, posted before the entity is copied into its render state; and the
 * custom and highlighted skull textures of worn heads (from OpenExtras game.MixinItemStack).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRenderer {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At("HEAD")
    )
    private void oer$onExtractRenderState(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        GameEventHooks.onRenderLivingPre(entity);
    }

    @Redirect(
        method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;")
    )
    private Object oer$getWornHeadProfile(ItemStack stack, DataComponentType<?> type) {
        Object value = stack.get(type);
        return type == DataComponents.PROFILE ? FeatureHooks.skullProfile(stack, (ResolvableProfile) value) : value;
    }
}
