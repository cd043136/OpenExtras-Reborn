package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.RenderHooks;
import java.util.Collection;
import java.util.Map;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Wither Lord health and hidden F7 boss bars (from OpenExtras render.MixinBossStatus). */
@Mixin(BossHealthOverlay.class)
public abstract class MixinBossHealthOverlay {
    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<LerpingBossEvent> oer$shownBars(Map<?, LerpingBossEvent> events) {
        return RenderHooks.bossBars(events.values());
    }

    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LerpingBossEvent;getName()Lnet/minecraft/network/chat/Component;"))
    private Component oer$barName(LerpingBossEvent event) {
        return RenderHooks.bossBarName(event);
    }
}
