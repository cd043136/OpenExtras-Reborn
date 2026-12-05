package dev.cd.openextras_reborn.screens.menus.custommenu

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * A screen laid out at GUI scale 2 whatever the real scale is: `width`/`height` and the mouse are
 * in those units, drawing is scaled by [guiScale]. Draws a light dark gradient behind everything.
 *
 * Ported from OpenExtras screens.menus.custommenu.SbeScreen.
 */
abstract class OerScreen : LegacyScreen() {
    protected var guiScale = 1.0f

    override val mouseScale: Float get() = guiScale

    override fun initGui() {
        val window = LegacyGui.mc.window
        guiScale = 2.0f / window.guiScale
        width = (window.guiScaledWidth / guiScale).toInt()
        height = (window.guiScaledHeight / guiScale).toInt()
        buttonList.clear()
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val mx = (mouseX / guiScale).toInt()
        val my = (mouseY / guiScale).toInt()
        val pose = g.pose()
        pose.pushMatrix()
        pose.scale(guiScale, guiScale)
        LegacyGui.drawGradientRect(g, 0, 0, width, height, BACKGROUND_GRADIENT_TOP, BACKGROUND_GRADIENT_BOTTOM)
        drawBackground(g, mx, my, partialTicks)
        super.drawScreen(g, mx, my, partialTicks)
        drawForeground(g, mx, my, partialTicks)
        pose.popMatrix()
    }

    abstract fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float)

    open fun drawForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {}

    private companion object {
        val BACKGROUND_GRADIENT_TOP = Color(0, 0, 0, 32).rgb
        val BACKGROUND_GRADIENT_BOTTOM = Color(0, 0, 0, 64).rgb
    }
}
