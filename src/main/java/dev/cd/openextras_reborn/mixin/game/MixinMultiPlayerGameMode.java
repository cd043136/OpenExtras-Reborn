package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Letting go of a bow, for the arrow loose event 1.8.9's ItemBow fired on the client. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MixinMultiPlayerGameMode {
    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void oer$onReleaseUsingItem(Player player, CallbackInfo ci) {
        GameEventHooks.onReleaseUsingItem(player);
    }
}
