package dev.cd.openextras_reborn.mixin.render;

import com.llamalad7.mixinextras.sugar.Local;
import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The Three Weirdos' right chest in red and mimic chests in purple (from OpenExtras render.MixinTileEntityChestRenderer). */
@Mixin(ChestRenderer.class)
public abstract class MixinChestRenderer {
    @ModifyArg(
        method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"),
        index = 5
    )
    private int oer$chestTint(int tint, @Local(argsOnly = true) ChestRenderState state) {
        return RenderHooks.chestTint(state, tint);
    }
}
