package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge's EntityJoinWorldEvent on the client: posted before an entity is added, and able to keep it out. */
@Mixin(ClientLevel.class)
public abstract class MixinClientLevel {
    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void oer$onAddEntity(Entity entity, CallbackInfo ci) {
        if (GameEventHooks.onEntityJoin((ClientLevel) (Object) this, entity)) ci.cancel();
    }
}
