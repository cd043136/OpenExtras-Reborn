package dev.cd.openextras_reborn.common.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

/**
 * A 26.3 screen that behaves like 1.8.9's `GuiScreen`, so OpenExtras's screens keep their own
 * layout, drawing and input handling: a button list, `actionPerformed`, `keyTyped` with LWJGL 2
 * key codes, `mouseClicked`/`mouseReleased`/`mouseClickMove`, `updateScreen` every tick and
 * `onGuiClosed`. 26.3's own widgets, focus navigation and menu background are not used.
 */
abstract class LegacyScreen(title: Component = Component.empty()) : Screen(title) {
    protected val buttonList: MutableList<LegacyButton> = ArrayList()
    protected var selectedButton: LegacyButton? = null

    val mc: Minecraft get() = Minecraft.getInstance()

    /** 1.8.9 mapped mouse events through `width`/`height`; screens laid out at another scale divide by this. */
    protected open val mouseScale: Float get() = 1.0f

    private fun mx(x: Double): Int = (x / mouseScale).toInt()
    private fun my(y: Double): Int = (y / mouseScale).toInt()

    private var lastMouseButton = -1
    private var lastMouseEventTime = 0L

    final override fun init() {
        buttonList.clear()
        initGui()
    }

    open fun initGui() {}

    open fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        for (i in buttonList.indices) buttonList[i].drawButton(g, mouseX, mouseY)
    }

    final override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        drawScreen(graphics, mouseX, mouseY, a)
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {}

    /** 1.8.9 closes the screen on Escape. */
    open fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) displayGuiScreen(null)
    }

    open fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        var i = 0
        while (i < buttonList.size) {
            val button = buttonList[i]
            if (button.mousePressed(mouseX, mouseY)) {
                selectedButton = button
                button.playPressSound()
                actionPerformed(button)
            }
            i++
        }
    }

    open fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        val button = selectedButton
        if (button != null && state == 0) {
            button.mouseReleased(mouseX, mouseY)
            selectedButton = null
        }
    }

    open fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {}

    /** A wheel turn, in LWJGL 2's units (±120 per notch). */
    open fun mouseWheel(mouseX: Int, mouseY: Int, dWheel: Int) {}

    open fun actionPerformed(button: LegacyButton) {}

    open fun updateScreen() {}

    open fun onGuiClosed() {}

    fun displayGuiScreen(screen: Screen?) {
        mc.gui.setScreen(screen)
    }

    // 26.3 → 1.8.9 input

    final override fun keyPressed(event: KeyEvent): Boolean {
        keyTyped(0.toChar(), LegacyInput.keyCode(event.key))
        return true
    }

    final override fun charTyped(event: CharacterEvent): Boolean {
        val codepoint = event.codepoint
        if (codepoint <= 0xFFFF) keyTyped(codepoint.toChar(), LegacyInput.KEY_NONE)
        return true
    }

    final override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        lastMouseButton = LegacyInput.mouseButton(event.button())
        lastMouseEventTime = System.currentTimeMillis()
        mouseClicked(mx(event.x), my(event.y), lastMouseButton)
        return true
    }

    final override fun mouseReleased(event: MouseButtonEvent): Boolean {
        lastMouseButton = -1
        mouseReleased(mx(event.x), my(event.y), LegacyInput.mouseButton(event.button()))
        return true
    }

    final override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (lastMouseButton != -1) {
            mouseClickMove(mx(event.x), my(event.y), lastMouseButton, System.currentTimeMillis() - lastMouseEventTime)
        }
        return true
    }

    final override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        val dWheel = Math.round(scrollY * 120).toInt()
        if (dWheel != 0) mouseWheel(mx(x), my(y), dWheel)
        return true
    }

    final override fun tick() = updateScreen()

    final override fun removed() = onGuiClosed()
}
