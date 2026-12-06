package dev.cd.openextras_reborn.common.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.util.Util
import org.lwjgl.sdl.SDLMouse
import java.nio.FloatBuffer

/**
 * 1.8.9's LWJGL 2 input codes and state, for the screens ported from OpenExtras, which compare
 * key codes against LWJGL's `Keyboard.KEY_*` values and poll `Mouse`/`Keyboard` state.
 *
 * 26.3 reports SDL scancodes (physical keys, like LWJGL 2's codes) and SDL mouse buttons
 * (1 left, 2 middle, 3 right).
 */
object LegacyInput {
    const val KEY_NONE = 0
    const val KEY_ESCAPE = 1
    const val KEY_BACK = 14
    const val KEY_TAB = 15
    const val KEY_RETURN = 28
    const val KEY_LCONTROL = 29
    const val KEY_A = 30
    const val KEY_E = 18
    const val KEY_O = 24
    const val KEY_F = 33
    const val KEY_LSHIFT = 42
    const val KEY_C = 46
    const val KEY_V = 47
    const val KEY_X = 45
    const val KEY_RSHIFT = 54
    const val KEY_LMENU = 56
    const val KEY_NUMPADENTER = 156
    const val KEY_RCONTROL = 157
    const val KEY_RMENU = 184
    const val KEY_HOME = 199
    const val KEY_UP = 200
    const val KEY_LEFT = 203
    const val KEY_RIGHT = 205
    const val KEY_END = 207
    const val KEY_DOWN = 208
    const val KEY_DELETE = 211
    const val KEY_LMETA = 219
    const val KEY_RMETA = 220

    /** SDL scancode → LWJGL 2 key code. */
    private val SCANCODE_TO_LWJGL: Map<Int, Int> = buildMap {
        // letters: SDL 4..29 are A..Z
        val letters = intArrayOf(
            30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50, // A-M
            49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44, // N-Z
        )
        letters.forEachIndexed { i, code -> put(InputConstants.KEY_A + i, code) }
        // digits: SDL 30..38 are 1..9, 39 is 0
        for (i in 0 until 9) put(InputConstants.KEY_1 + i, 2 + i)
        put(InputConstants.KEY_0, 11)
        for (i in 0 until 10) put(InputConstants.KEY_F1 + i, 59 + i)
        put(InputConstants.KEY_F11, 87)
        put(InputConstants.KEY_F12, 88)
        put(InputConstants.KEY_ESCAPE, KEY_ESCAPE)
        put(InputConstants.KEY_MINUS, 12)
        put(InputConstants.KEY_EQUALS, 13)
        put(InputConstants.KEY_BACKSPACE, KEY_BACK)
        put(InputConstants.KEY_TAB, KEY_TAB)
        put(InputConstants.KEY_LBRACKET, 26)
        put(InputConstants.KEY_RBRACKET, 27)
        put(InputConstants.KEY_RETURN, KEY_RETURN)
        put(InputConstants.KEY_LCONTROL, KEY_LCONTROL)
        put(InputConstants.KEY_SEMICOLON, 39)
        put(InputConstants.KEY_APOSTROPHE, 40)
        put(InputConstants.KEY_GRAVE, 41)
        put(InputConstants.KEY_LSHIFT, KEY_LSHIFT)
        put(InputConstants.KEY_BACKSLASH, 43)
        put(InputConstants.KEY_COMMA, 51)
        put(InputConstants.KEY_PERIOD, 52)
        put(InputConstants.KEY_SLASH, 53)
        put(InputConstants.KEY_RSHIFT, KEY_RSHIFT)
        put(InputConstants.KEY_MULTIPLY, 55)
        put(InputConstants.KEY_LALT, KEY_LMENU)
        put(InputConstants.KEY_SPACE, 57)
        put(InputConstants.KEY_CAPSLOCK, 58)
        put(InputConstants.KEY_NUMLOCK, 69)
        put(InputConstants.KEY_SCROLLLOCK, 70)
        put(InputConstants.KEY_NUMPAD7, 71)
        put(InputConstants.KEY_NUMPAD8, 72)
        put(InputConstants.KEY_NUMPAD9, 73)
        put(InputConstants.KEY_NUMPAD4, 75)
        put(InputConstants.KEY_NUMPAD5, 76)
        put(InputConstants.KEY_NUMPAD6, 77)
        put(InputConstants.KEY_ADD, 78)
        // SDL keypad scancodes InputConstants has no names for: minus, divide, period
        put(86, 74)
        put(84, 181)
        put(99, 83)
        put(InputConstants.KEY_NUMPAD1, 79)
        put(InputConstants.KEY_NUMPAD2, 80)
        put(InputConstants.KEY_NUMPAD3, 81)
        put(InputConstants.KEY_NUMPAD0, 82)
        put(InputConstants.KEY_NUMPADENTER, KEY_NUMPADENTER)
        put(InputConstants.KEY_RCONTROL, KEY_RCONTROL)
        put(InputConstants.KEY_RALT, KEY_RMENU)
        put(InputConstants.KEY_PAUSE, 197)
        put(InputConstants.KEY_HOME, KEY_HOME)
        put(InputConstants.KEY_UP, KEY_UP)
        put(InputConstants.KEY_PAGEUP, 201)
        put(InputConstants.KEY_LEFT, KEY_LEFT)
        put(InputConstants.KEY_RIGHT, KEY_RIGHT)
        put(InputConstants.KEY_END, KEY_END)
        put(InputConstants.KEY_DOWN, KEY_DOWN)
        put(InputConstants.KEY_PAGEDOWN, 209)
        put(InputConstants.KEY_INSERT, 210)
        put(InputConstants.KEY_DELETE, KEY_DELETE)
        put(InputConstants.KEY_LGUI, KEY_LMETA)
        put(InputConstants.KEY_RGUI, KEY_RMETA)
    }

    /** The LWJGL 2 code of a 26.3 key event's scancode, or [KEY_NONE]. */
    fun keyCode(scancode: Int): Int = SCANCODE_TO_LWJGL[scancode] ?: KEY_NONE

    /** `Keyboard.isKeyDown(keyCode)` with an LWJGL 2 key code. */
    fun isKeyDown(keyCode: Int): Boolean = SCANCODE_TO_LWJGL.entries.any { it.value == keyCode && down(it.key) }

    /** 26.3 (SDL) mouse button → LWJGL 2 button: 0 left, 1 right, 2 middle. */
    fun mouseButton(sdlButton: Int): Int = when (sdlButton) {
        InputConstants.MOUSE_BUTTON_LEFT -> 0
        InputConstants.MOUSE_BUTTON_RIGHT -> 1
        InputConstants.MOUSE_BUTTON_MIDDLE -> 2
        else -> sdlButton - 1
    }

    /** `Mouse.isButtonDown(button)` with LWJGL 2 numbering. */
    fun isMouseButtonDown(button: Int): Boolean {
        // MouseHandler's pressed flags only follow the buttons while no screen is open, so ask SDL.
        val mask = when (button) {
            0 -> SDLMouse.SDL_BUTTON_LMASK
            1 -> SDLMouse.SDL_BUTTON_RMASK
            2 -> SDLMouse.SDL_BUTTON_MMASK
            else -> return false
        }
        return SDLMouse.SDL_GetMouseState(null as FloatBuffer?, null as FloatBuffer?) and mask != 0
    }

    private fun down(scancode: Int): Boolean = InputConstants.isKeyDown(scancode)

    /** 1.8.9 `GuiScreen.isCtrlKeyDown`: Command on macOS, Control elsewhere. */
    fun isCtrlKeyDown(): Boolean = if (Util.getPlatform() == Util.OS.OSX) {
        down(InputConstants.KEY_LGUI) || down(InputConstants.KEY_RGUI)
    } else {
        down(InputConstants.KEY_LCONTROL) || down(InputConstants.KEY_RCONTROL)
    }

    fun isShiftKeyDown(): Boolean = down(InputConstants.KEY_LSHIFT) || down(InputConstants.KEY_RSHIFT)

    fun isAltKeyDown(): Boolean = down(InputConstants.KEY_LALT) || down(InputConstants.KEY_RALT)

    fun isKeyComboCtrlA(keyCode: Int) = keyCode == KEY_A && isCtrlKeyDown() && !isShiftKeyDown() && !isAltKeyDown()
    fun isKeyComboCtrlC(keyCode: Int) = keyCode == KEY_C && isCtrlKeyDown() && !isShiftKeyDown() && !isAltKeyDown()
    fun isKeyComboCtrlV(keyCode: Int) = keyCode == KEY_V && isCtrlKeyDown() && !isShiftKeyDown() && !isAltKeyDown()
    fun isKeyComboCtrlX(keyCode: Int) = keyCode == KEY_X && isCtrlKeyDown() && !isShiftKeyDown() && !isAltKeyDown()

    var clipboard: String
        get() = Minecraft.getInstance().keyboardHandler.clipboard
        set(value) {
            Minecraft.getInstance().keyboardHandler.clipboard = value
        }
}
