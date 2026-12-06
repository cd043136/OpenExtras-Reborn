package dev.cd.openextras_reborn.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide Displayed Armor: heads and blocks players wear (from OpenExtras render.MixinLayerCustomHead). */
@Mixin(CustomHeadLayer.class)
public abstract class MixinCustomHeadLayer {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V", at = @At("HEAD"), cancellable = true)
    private void oer$hideHead(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, LivingEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (RenderHooks.hideHeadLayer(state)) ci.cancel();
    }
}
