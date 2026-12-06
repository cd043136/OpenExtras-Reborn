package dev.cd.openextras_reborn.mixin.system;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cd.openextras_reborn.event.hooks.GameEventHooks;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Forge's InputEvent.KeyInputEvent: key events that arrive while no screen is open; and typed
 * characters, which a handler may take from the open screen.
 */
@Mixin(KeyboardHandler.class)
public abstract class MixinKeyboardHandler {
    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapMethod(method = "keyPress")
    private void oer$onKeyPress(long handle, int action, KeyEvent event, Operation<Void> original) {
        boolean inGame = handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null;
        original.call(handle, action, event);
        if (inGame) {
            GameEventHooks.onKeyInput(event.key(), event.keycode(), action, event.modifiers());
        }
    }

    @WrapOperation(
        method = "charTyped",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z")
    )
    private boolean oer$onCharTyped(Screen screen, CharacterEvent event, Operation<Boolean> original) {
        if (GameEventHooks.onCharTyped(screen, event.codepoint())) {
            return true;
        }
        return original.call(screen, event);
    }
}
