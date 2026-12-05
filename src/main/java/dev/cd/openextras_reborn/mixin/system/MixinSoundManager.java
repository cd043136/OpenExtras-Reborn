package dev.cd.openextras_reborn.mixin.system;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ported from OpenExtras system.MixinSoundManager: the cancellable sound event. */
@Mixin(SoundManager.class)
public abstract class MixinSoundManager {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void oer$onPlay(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (GameEventHooks.onPlaySound(instance)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
    }
}
