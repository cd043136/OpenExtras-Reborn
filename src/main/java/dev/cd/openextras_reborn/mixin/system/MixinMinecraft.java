package dev.cd.openextras_reborn.mixin.system;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ported from OpenExtras system.MixinMinecraft: left and middle click events. */
@Mixin(Minecraft.class)
public abstract class MixinMinecraft {
    @Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", shift = At.Shift.AFTER))
    private void oer$onLeftClick(CallbackInfoReturnable<Boolean> cir) {
        GameEventHooks.onLeftClick();
    }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void oer$onMiddleClick(CallbackInfo ci) {
        if (GameEventHooks.onMiddleClick()) {
            ci.cancel();
        }
    }
}
