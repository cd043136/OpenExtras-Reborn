package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

/** Forge's screen events, posted from Fabric's screen callbacks. */
open class GuiScreenEvent(val gui: Screen) : Event() {
    open class InitGuiEvent(gui: Screen) : GuiScreenEvent(gui) {
        class Pre(gui: Screen) : InitGuiEvent(gui)
        class Post(gui: Screen) : InitGuiEvent(gui)
    }

    /** The screen is drawn. [graphics] is 26.3's GUI draw context. */
    open class DrawScreenEvent(
        gui: Screen,
        val graphics: GuiGraphicsExtractor,
        val mouseX: Int,
        val mouseY: Int,
        val renderPartialTicks: Float,
    ) : GuiScreenEvent(gui) {
        /** Cancelling skips the screen's own drawing (posted from MixinScreen). */
        @Cancelable
        class Pre(gui: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) :
            DrawScreenEvent(gui, graphics, mouseX, mouseY, partialTicks)

        class Post(gui: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) :
            DrawScreenEvent(gui, graphics, mouseX, mouseY, partialTicks)
    }

    /**
     * A key press in a screen. 1.8.9 handlers read LWJGL's `Keyboard` state; here the key is in
     * the event: [key] is the SDL scancode (`InputConstants.KEY_*`, or LWJGL 2 codes through
     * `LegacyInput.keyCode`), [scanCode] the SDL keycode. Character typing is not part of this event.
     */
    open class KeyboardInputEvent(
        gui: Screen,
        val key: Int,
        val scanCode: Int,
        val modifiers: Int,
    ) : GuiScreenEvent(gui) {
        /** Always true: only presses (and repeats) are posted, as 1.8.9 screens acted on presses. */
        val keyState: Boolean = true

        @Cancelable
        class Pre(gui: Screen, key: Int, scanCode: Int, modifiers: Int) : KeyboardInputEvent(gui, key, scanCode, modifiers)

        class Post(gui: Screen, key: Int, scanCode: Int, modifiers: Int) : KeyboardInputEvent(gui, key, scanCode, modifiers)
    }

    /**
     * A character typed in a screen (1.8.9 handed it to `keyTyped` with the key; 26.3 sends it
     * separately, after the key press).
     */
    open class CharTypedEvent(gui: Screen, val typedChar: Char) : GuiScreenEvent(gui) {
        @Cancelable
        class Pre(gui: Screen, typedChar: Char) : CharTypedEvent(gui, typedChar)
    }

    /**
     * Mouse input in a screen. [button] is 0 left, 1 right, 2 middle, or -1 for a scroll;
     * [buttonState] is true for a press; [dWheel] keeps LWJGL's scale (±120 per notch).
     * [mouseX] and [mouseY] are in GUI coordinates.
     */
    open class MouseInputEvent(
        gui: Screen,
        val button: Int,
        val buttonState: Boolean,
        val dWheel: Int,
        val mouseX: Double,
        val mouseY: Double,
    ) : GuiScreenEvent(gui) {
        @Cancelable
        class Pre(gui: Screen, button: Int, buttonState: Boolean, dWheel: Int, mouseX: Double, mouseY: Double) :
            MouseInputEvent(gui, button, buttonState, dWheel, mouseX, mouseY)

        class Post(gui: Screen, button: Int, buttonState: Boolean, dWheel: Int, mouseX: Double, mouseY: Double) :
            MouseInputEvent(gui, button, buttonState, dWheel, mouseX, mouseY)
    }
}
