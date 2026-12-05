package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The cancellable particle event. */
@Mixin(ParticleEngine.class)
public abstract class MixinParticleEngine {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void oer$onCreateParticle(ParticleOptions options, double x, double y, double z, double xa, double ya, double za, CallbackInfoReturnable<Particle> cir) {
        if (GameEventHooks.onSpawnParticle(options, x, y, z, xa, ya, za)) {
            cir.setReturnValue(null);
        }
    }
}
