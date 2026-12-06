package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ported from OpenExtras render.MixinEntityLivingBase (entity status events) and the armour stand
 * equipment event, and Forge's living update event.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity {
    /** Forge's LivingUpdateEvent: cancelling it skips the client entity's tick. */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void oer$onTick(CallbackInfo ci) {
        if (GameEventHooks.onLivingUpdate((LivingEntity) (Object) this)) ci.cancel();
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void oer$onEntityEvent(byte id, CallbackInfo ci) {
        GameEventHooks.onEntityEvent((LivingEntity) (Object) this, id);
    }

    @Inject(method = "handleDamageEvent", at = @At("HEAD"))
    private void oer$onDamageEvent(DamageSource source, CallbackInfo ci) {
        GameEventHooks.onDamageEvent((LivingEntity) (Object) this);
    }

    @Inject(method = "setItemSlot", at = @At("HEAD"))
    private void oer$onSetItemSlot(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        GameEventHooks.onSetItemSlot((LivingEntity) (Object) this, slot, stack);
    }
}
