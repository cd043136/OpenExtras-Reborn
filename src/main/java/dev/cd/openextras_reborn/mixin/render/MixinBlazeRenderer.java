package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The blaze solver's white blazes (from OpenExtras render.MixinRenderBlaze). */
@Mixin(BlazeRenderer.class)
public abstract class MixinBlazeRenderer {
    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
    private void oer$blankBlaze(LivingEntityRenderState state, CallbackInfoReturnable<Identifier> cir) {
        Identifier texture = RenderHooks.blazeTexture();
        if (texture != null) cir.setReturnValue(texture);
    }
}
