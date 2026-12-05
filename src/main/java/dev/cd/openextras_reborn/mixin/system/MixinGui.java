package dev.cd.openextras_reborn.mixin.system;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cd.openextras_reborn.event.game.GuiOpenEvent;
import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Ported from OpenExtras system.MixinMinecraft (displayGuiScreen) plus Forge's GuiOpenEvent. */
@Mixin(Gui.class)
public abstract class MixinGui {
    @Shadow
    public abstract @Nullable Screen screen();

    @WrapMethod(method = "setScreen")
    private void oer$onSetScreen(@Nullable Screen screen, Operation<Void> original) {
        GuiOpenEvent event = GameEventHooks.onSetScreen(this.screen(), screen);
        if (!event.isCanceled()) {
            original.call(event.gui);
        }
    }
}
