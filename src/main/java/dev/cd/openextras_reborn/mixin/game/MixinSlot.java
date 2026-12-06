package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras MixinSlot: recolours a slot when its item changes. */
@Mixin(Slot.class)
public abstract class MixinSlot {
    @Inject(method = "setChanged", at = @At("HEAD"))
    private void oer$onSetChanged(CallbackInfo ci) {
        SlotHighlighter.updateSlot((Slot) (Object) this);
    }
}
