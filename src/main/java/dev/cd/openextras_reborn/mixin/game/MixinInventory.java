package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras game.MixinInventoryPlayer: a slot of the player's inventory is about to change. */
@Mixin(Inventory.class)
public abstract class MixinInventory {
    @Inject(method = "setItem", at = @At("HEAD"))
    private void oer$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        Inventory inventory = (Inventory) (Object) this;
        GameEventHooks.onInventorySetItem(inventory, inventory.getItem(slot), stack);
    }
}
