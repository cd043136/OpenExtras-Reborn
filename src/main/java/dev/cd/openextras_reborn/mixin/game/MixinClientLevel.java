package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge's EntityJoinWorldEvent on the client: posted before an entity is added, and able to keep it
 * out. Also Hide Block Destroy Particles (from OpenExtras render.MixinEffectRenderer) and titanium
 * tracking from block breaking progress (from OpenExtras render.MixinRenderGlobal).
 */
@Mixin(ClientLevel.class)
public abstract class MixinClientLevel {
    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void oer$onAddEntity(Entity entity, CallbackInfo ci) {
        if (GameEventHooks.onEntityJoin((ClientLevel) (Object) this, entity)) ci.cancel();
    }

    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void oer$hideDestroyParticles(CallbackInfo ci) {
        if (RenderHooks.hideBlockParticles()) ci.cancel();
    }

    @Inject(method = "addBreakingParticles", at = @At("HEAD"), cancellable = true)
    private void oer$hideBreakingParticles(CallbackInfo ci) {
        if (RenderHooks.hideBlockParticles()) ci.cancel();
    }

    @Inject(method = "destroyBlockProgress", at = @At("HEAD"))
    private void oer$onDestroyBlockProgress(int id, BlockPos pos, int progress, CallbackInfo ci) {
        RenderHooks.onDestroyBlockProgress(id, pos, progress);
    }
}
