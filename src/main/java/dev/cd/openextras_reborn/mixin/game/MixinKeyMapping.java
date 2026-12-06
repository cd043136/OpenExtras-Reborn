package dev.cd.openextras_reborn.mixin.game;

import com.mojang.blaze3d.platform.InputConstants;
import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lock Movement Keys. Ported from OpenExtras game.MixinKeyBinding. */
@Mixin(KeyMapping.class)
public abstract class MixinKeyMapping {
    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void oer$onSet(InputConstants.Key key, boolean state, CallbackInfo ci) {
        if (FeatureHooks.shouldBlockKey(key, state)) {
            ci.cancel();
        }
    }
}
