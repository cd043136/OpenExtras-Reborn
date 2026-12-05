package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ported from OpenExtras game.MixinWorld: the block change event. */
@Mixin(Level.class)
public abstract class MixinLevel {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"))
    private void oer$onSetBlock(BlockPos pos, BlockState state, int flags, int updateLimit, CallbackInfoReturnable<Boolean> cir) {
        GameEventHooks.onSetBlock((Level) (Object) this, pos, state, flags);
    }
}
