package dev.cd.openextras_reborn.mixin.game;

import dev.cd.openextras_reborn.event.hooks.FeatureHooks;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Maddox call click and copying chat lines. Ported from OpenExtras game.MixinGuiChat. */
@Mixin(ChatScreen.class)
public abstract class MixinChatScreen {
    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void oer$onMouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        FeatureHooks.onChatClick((ChatScreen) (Object) this, event);
    }
}
