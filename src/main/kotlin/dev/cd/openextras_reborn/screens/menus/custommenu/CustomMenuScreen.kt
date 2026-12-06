package dev.cd.openextras_reborn.screens.menus.custommenu

import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.inventory.ContainerInput

/**
 * The screen a [CustomMenuHandler] draws over its chest. It is never opened itself: the handler
 * draws it and hands it the mouse and keys. It is laid out in GUI-scale-2 units and drawn
 * [guiScale] times that.
 *
 * Ported from OpenExtras screens.menus.custommenu.CustomMenuScreen.
 */
abstract class CustomMenuScreen protected constructor(protected val handler: CustomMenuHandler) : LegacyScreen() {
    var guiScale = 1.0f

    /** The monitor's height over 1080 (OpenExtras used the desktop display mode). */
    var heightScale = 1.0f
    protected var lastClickTime = -1L

    override fun initGui() {
        val height = mc.window.findBestMonitor()?.currentMode?.height ?: 1080
        heightScale = height / 1080.0f
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val mx = (mouseX / guiScale).toInt()
        val my = (mouseY / guiScale).toInt()
        val pose = g.pose()
        pose.pushMatrix()
        pose.scale(guiScale, guiScale)
        drawMenuBackground(g, mx, my, partialTicks)
        super.drawScreen(g, mx, my, partialTicks)
        drawMenuForeground(g, mx, my, partialTicks)
        pose.popMatrix()
    }

    // OpenExtras divided by the scale here although the mouse already came in GUI-scale-2 units
    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        super.mouseReleased((mouseX / guiScale).toInt(), (mouseY / guiScale).toInt(), state)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_E || keyCode == LegacyInput.KEY_ESCAPE) {
            mc.player?.closeContainer()
            onMenuClosed()
            return
        }
        onKeyTyped(typedChar, keyCode)
        super.keyTyped(typedChar, keyCode)
    }

    /** 1.8.9's `handleMouseInput`: the mouse in this screen's units, presses, releases and the wheel. */
    fun handleMouseInput(event: GuiScreenEvent.MouseInputEvent) = forwardMouseInput(event, guiScale)

    /** 1.8.9's `handleKeyboardInput`: a key press (the typed character isn't known here). */
    fun handleKeyboardInput(event: GuiScreenEvent.KeyboardInputEvent) {
        keyTyped(0.toChar(), LegacyInput.keyCode(event.key))
    }

    /** Left-clicks [slot] of the chest underneath, at most once every 50 ms. */
    protected fun clickSlot(slot: Int) {
        val now = System.currentTimeMillis()
        if (now - lastClickTime < 50L) return
        lastClickTime = now
        val player = mc.player ?: return
        mc.gameMode?.handleContainerInput(handler.windowId, slot, 0, ContainerInput.PICKUP, player)
    }

    protected open fun onMenuClosed() {}

    abstract fun onItemsUpdated()

    protected abstract fun onKeyTyped(typedChar: Char, keyCode: Int)

    abstract fun drawMenuBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float)

    abstract fun drawMenuForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float)
}

/**
 * 1.8.9's `handleMouseInput` for a screen drawn by a menu handler: the mouse in this screen's
 * units ([guiScale] times smaller than the GUI's), presses, releases and the wheel.
 */
fun LegacyScreen.forwardMouseInput(event: GuiScreenEvent.MouseInputEvent, guiScale: Float) {
    val x = (event.mouseX / guiScale).toInt()
    val y = (event.mouseY / guiScale).toInt()
    when {
        event.dWheel != 0 -> mouseWheel(x, y, event.dWheel)
        event.buttonState -> mouseClicked(x, y, event.button)
        else -> mouseReleased(x, y, event.button)
    }
}
