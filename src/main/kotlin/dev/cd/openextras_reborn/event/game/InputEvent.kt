package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event

/** Forge's input events, outside screens. */
open class InputEvent : Event() {
    /**
     * A key was pressed, repeated or released while no screen was open. [key] is a GLFW key code;
     * [action] is GLFW's press (1), release (0) or repeat (2).
     */
    class KeyInputEvent(
        @JvmField val key: Int,
        @JvmField val scanCode: Int,
        @JvmField val action: Int,
        @JvmField val modifiers: Int,
    ) : InputEvent() {
        /** 1.8.9's `Keyboard.getEventKeyState()`: true unless the key was released. */
        val keyState: Boolean get() = action != 0
    }
}
