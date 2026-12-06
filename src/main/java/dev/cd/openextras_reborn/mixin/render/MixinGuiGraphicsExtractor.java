package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.ItemRenderHooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ported from OpenExtras MixinRenderItem: rarity backgrounds, museum boxes and larger heads on GUI items. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class MixinGuiGraphicsExtractor {
    @Unique
    private boolean oer$headScaled;

    @Inject(
        method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
        at = @At("HEAD")
    )
    private void oer$beforeItem(@Nullable LivingEntity owner, @Nullable Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
        oer$headScaled = ItemRenderHooks.beforeGuiItem((GuiGraphicsExtractor) (Object) this, stack, x, y);
    }

    @Inject(
        method = "item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;III)V",
        at = @At("RETURN")
    )
    private void oer$afterItem(@Nullable LivingEntity owner, @Nullable Level level, ItemStack stack, int x, int y, int seed, CallbackInfo ci) {
        if (oer$headScaled) {
            oer$headScaled = false;
            ItemRenderHooks.afterGuiItem((GuiGraphicsExtractor) (Object) this);
        }
    }
}
