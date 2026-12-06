package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.entity.GuardianRenderer;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.world.entity.monster.Guardian;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide Beam Attack: guardian lasers in the End (from OpenExtras render.MixinRenderGuardian). */
@Mixin(GuardianRenderer.class)
public abstract class MixinGuardianRenderer {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Guardian;Lnet/minecraft/client/renderer/entity/state/GuardianRenderState;F)V", at = @At("RETURN"))
    private void oer$hideBeam(Guardian guardian, GuardianRenderState state, float partialTicks, CallbackInfo ci) {
        if (RenderHooks.hideGuardianBeam(guardian)) state.attackTargetPosition = null;
    }
}
