package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wither-born shadows and burning entities' fire (from OpenExtras render.MixinRender). */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {
    @Inject(method = "finalizeRenderState", at = @At("RETURN"))
    private void oer$afterFinalize(Entity entity, EntityRenderState state, CallbackInfo ci) {
        RenderHooks.finalizeEntity(entity, state);
    }
}
