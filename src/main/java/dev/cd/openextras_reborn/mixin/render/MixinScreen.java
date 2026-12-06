package dev.cd.openextras_reborn.mixin.render;

import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge's GuiScreenEvent.DrawScreenEvent.Pre, which can skip drawing the screen. */
@Mixin(Screen.class)
public abstract class MixinScreen {
    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true)
    private void oer$onDrawScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if (GameEventHooks.onDrawScreenPre((Screen) (Object) this, graphics, mouseX, mouseY, a)) {
            // what a handler drew instead still gets its tooltips
            graphics.extractDeferredElements(mouseX, mouseY, a);
            ci.cancel();
        }
    }
}
