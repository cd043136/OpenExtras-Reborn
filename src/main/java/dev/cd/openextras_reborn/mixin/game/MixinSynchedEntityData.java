package dev.cd.openextras_reborn.mixin.game;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Ported from OpenExtras game.MixinDataWatcher: the armour stand rename event. */
@Mixin(SynchedEntityData.class)
public abstract class MixinSynchedEntityData {
    @Shadow
    @Final
    private SyncedDataHolder entity;

    @WrapOperation(method = "assignValues", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData;assignValue(Lnet/minecraft/network/syncher/SynchedEntityData$DataItem;Lnet/minecraft/network/syncher/SynchedEntityData$DataValue;)V"))
    private void oer$onAssignValue(SynchedEntityData data, SynchedEntityData.DataItem<?> item, SynchedEntityData.DataValue<?> value, Operation<Void> original) {
        original.call(data, item, GameEventHooks.onAssignValue(this.entity, value));
    }
}
