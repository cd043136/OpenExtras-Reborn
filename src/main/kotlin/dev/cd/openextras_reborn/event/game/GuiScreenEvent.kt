package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

/** Forge's screen events, posted from Fabric's screen callbacks. */
open class GuiScreenEvent(@JvmField val gui: Screen) : Event() {
    open class InitGuiEvent(gui: Screen) : GuiScreenEvent(gui) {
        class Pre(gui: Screen) : InitGuiEvent(gui)
        class Post(gui: Screen) : InitGuiEvent(gui)
    }

    /** The screen is drawn. [graphics] is 26.3's GUI draw context. */
    open class DrawScreenEvent(
        gui: Screen,
        @JvmField val graphics: GuiGraphicsExtractor,
        @JvmField val mouseX: Int,
        @JvmField val mouseY: Int,
        @JvmField val renderPartialTicks: Float,
    ) : GuiScreenEvent(gui) {
        /** TODO(port): cancelling does not skip the screen yet (no handler needed it so far). */
        @Cancelable
        class Pre(gui: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) :
            DrawScreenEvent(gui, graphics, mouseX, mouseY, partialTicks)

        class Post(gui: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) :
            DrawScreenEvent(gui, graphics, mouseX, mouseY, partialTicks)
    }

    /**
     * A key press in a screen. 1.8.9 handlers read LWJGL's `Keyboard` state; here the key is in
     * the event: [key] is a GLFW key code. Character typing is not part of this event.
     */
    open class KeyboardInputEvent(
        gui: Screen,
        @JvmField val key: Int,
        @JvmField val scanCode: Int,
        @JvmField val modifiers: Int,
    ) : GuiScreenEvent(gui) {
        /** Always true: only presses (and repeats) are posted, as 1.8.9 screens acted on presses. */
        @JvmField val keyState: Boolean = true

        @Cancelable
        class Pre(gui: Screen, key: Int, scanCode: Int, modifiers: Int) : KeyboardInputEvent(gui, key, scanCode, modifiers)

        class Post(gui: Screen, key: Int, scanCode: Int, modifiers: Int) : KeyboardInputEvent(gui, key, scanCode, modifiers)
    }

    /**
     * Mouse input in a screen. [button] is 0 left, 1 right, 2 middle, or -1 for a scroll;
     * [buttonState] is true for a press; [dWheel] keeps LWJGL's scale (±120 per notch).
     * [mouseX] and [mouseY] are in GUI coordinates.
     */
    open class MouseInputEvent(
        gui: Screen,
        @JvmField val button: Int,
        @JvmField val buttonState: Boolean,
        @JvmField val dWheel: Int,
        @JvmField val mouseX: Double,
        @JvmField val mouseY: Double,
    ) : GuiScreenEvent(gui) {
        @Cancelable
        class Pre(gui: Screen, button: Int, buttonState: Boolean, dWheel: Int, mouseX: Double, mouseY: Double) :
            MouseInputEvent(gui, button, buttonState, dWheel, mouseX, mouseY)

        class Post(gui: Screen, button: Int, buttonState: Boolean, dWheel: Int, mouseX: Double, mouseY: Double) :
            MouseInputEvent(gui, button, buttonState, dWheel, mouseX, mouseY)
    }
}
