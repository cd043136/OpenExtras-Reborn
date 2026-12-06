package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import dev.cd.openextras_reborn.features.ContainerScreenFeatures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item names, the glint, durability and hidden tooltips. Ported from OpenExtras game.MixinItemStack. */
@Mixin(ItemStack.class)
public abstract class MixinItemStack {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void oer$getHoverName(CallbackInfoReturnable<Component> cir) {
        Component name = FeatureHooks.hoverName((ItemStack) (Object) this, cir.getReturnValue());
        if (name != null) {
            cir.setReturnValue(name);
        }
    }

    @Inject(method = "isDamaged", at = @At("HEAD"), cancellable = true)
    private void oer$isDamaged(CallbackInfoReturnable<Boolean> cir) {
        if (FeatureHooks.hidesDurability()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hasFoil", at = @At("HEAD"), cancellable = true)
    private void oer$hasFoil(CallbackInfoReturnable<Boolean> cir) {
        Boolean foil = FeatureHooks.foil((ItemStack) (Object) this);
        if (foil != null) {
            cir.setReturnValue(foil);
        }
    }

    @Inject(method = "getTooltipLines", at = @At("HEAD"), cancellable = true)
    private void oer$getTooltipLines(Item.TooltipContext context, @Nullable Player player, TooltipFlag flag, CallbackInfoReturnable<List<Component>> cir) {
        if (ContainerScreenFeatures.hidesTooltip((ItemStack) (Object) this)) {
            cir.setReturnValue(new ArrayList<>());
        }
    }
}
