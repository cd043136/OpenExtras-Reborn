package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The F7 arrow solver's item frames left out of what the crosshair can pick (from OpenExtras render.MixinEntityRenderer). */
@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayer {
    @ModifyArg(
        method = "pick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;"),
        index = 4
    )
    private static Predicate<Entity> oer$pickFilter(Predicate<Entity> filter) {
        return filter.and(entity -> !RenderHooks.ignorePick(entity));
    }
}
