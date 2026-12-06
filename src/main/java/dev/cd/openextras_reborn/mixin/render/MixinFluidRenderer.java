package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Change Lava Texture: lava drawn with water's textures (from OpenExtras render.MixinBlockFluidRenderer). */
@Mixin(FluidRenderer.class)
public abstract class MixinFluidRenderer {
    @Redirect(
        method = "tesselate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/FluidStateModelSet;get(Lnet/minecraft/world/level/material/FluidState;)Lnet/minecraft/client/renderer/block/FluidModel;")
    )
    private FluidModel oer$lavaModel(FluidStateModelSet models, FluidState fluid) {
        return RenderHooks.fluidModel(models, fluid);
    }
}
