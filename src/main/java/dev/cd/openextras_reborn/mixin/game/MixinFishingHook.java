package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Fix Lava Bobbers. Ported from OpenExtras game.MixinEntityFishHook. */
@Mixin(FishingHook.class)
public abstract class MixinFishingHook {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 2)
    private boolean oer$fluidIs(FluidState state, TagKey<Fluid> tag) {
        return FeatureHooks.fishingHookFluidIs(state, tag);
    }
}
