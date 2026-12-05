package dev.cd.openextras_reborn.common.gui

import dev.cd.openextras_reborn.common.util.TextCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier
import org.joml.Vector2f

/**
 * 1.8.9 `Gui`/`FontRenderer` drawing as OpenExtras's screens used it, on 26.3's GUI extractor.
 */
object LegacyGui {
    /** 1.8.9 `FontRenderer.FONT_HEIGHT`. */
    const val FONT_HEIGHT = 9

    val mc: Minecraft get() = Minecraft.getInstance()
    val font: Font get() = mc.font

    /** 1.8.9 `ScaledResolution.getScaleFactor()`. */
    val scaleFactor: Int get() = mc.window.guiScale

    /** 1.8.9 `Minecraft.displayWidth` / `displayHeight` (framebuffer pixels). */
    val displayWidth: Int get() = mc.window.width
    val displayHeight: Int get() = mc.window.height

    /** 1.8.9's font renderer drew colours with no alpha bits as opaque; 26.3 would hide them. */
    fun textColor(color: Int): Int = if (color and -0x4000000 == 0) color or -0x1000000 else color

    /** `drawStringWithShadow`; returns the end x as 1.8.9 did (one past the shadow). */
    fun drawString(g: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int): Int {
        g.text(font, text, x, y, textColor(color), true)
        return x + font.width(text) + 1
    }

    /** `drawStringWithShadow` at a fractional position. */
    fun drawString(g: GuiGraphicsExtractor, text: String, x: Float, y: Float, color: Int) {
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x, y)
        g.text(font, text, 0, 0, textColor(color), true)
        pose.popMatrix()
    }

    /** `FontRenderer.drawString` without shadow; returns the end x. */
    fun drawStringNoShadow(g: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int): Int {
        g.text(font, text, x, y, textColor(color), false)
        return x + font.width(text)
    }

    fun drawCenteredString(g: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int) {
        drawString(g, text, x - font.width(text) / 2, y, color)
    }

    fun drawRect(g: GuiGraphicsExtractor, left: Int, top: Int, right: Int, bottom: Int, color: Int) {
        g.fill(minOf(left, right), minOf(top, bottom), maxOf(left, right), maxOf(top, bottom), color)
    }

    fun drawGradientRect(g: GuiGraphicsExtractor, left: Int, top: Int, right: Int, bottom: Int, startColor: Int, endColor: Int) {
        g.fillGradient(left, top, right, bottom, startColor, endColor)
    }

    /** `drawTexturedModalRect`: UVs in 1/256 units of [texture], tinted by [color] (1.8.9's GL colour). */
    fun drawTexturedModalRect(
        g: GuiGraphicsExtractor, texture: Identifier, x: Int, y: Int, u: Int, v: Int, width: Int, height: Int, color: Int = -1,
    ) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u.toFloat(), v.toFloat(), width, height, 256, 256, color)
    }

    /** `Gui.drawModalRectWithCustomSizedTexture`. */
    fun drawModalRectWithCustomSizedTexture(
        g: GuiGraphicsExtractor, texture: Identifier, x: Int, y: Int, u: Float, v: Float, width: Int, height: Int,
        textureWidth: Int, textureHeight: Int, color: Int = -1,
    ) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight, color)
    }

    /** 1.8.9 `GuiScreen.drawDefaultBackground`. */
    fun drawDefaultBackground(g: GuiGraphicsExtractor, width: Int, height: Int) {
        if (mc.level != null) {
            g.fillGradient(0, 0, width, height, -1072689136, -804253680)
        } else {
            Screen.extractMenuBackgroundTexture(g, Screen.MENU_BACKGROUND, 0, 0, 0f, 0f, width, height)
        }
    }

    /** `FontRenderer.trimStringToWidth`. */
    fun trimStringToWidth(text: String, width: Int, reverse: Boolean = false): String =
        font.plainSubstrByWidth(text, width, reverse)

    /**
     * `GuiScreen.drawHoveringText`: a vanilla tooltip at the mouse, drawn after everything else.
     * [mouseX]/[mouseY] are in the units of the current pose.
     */
    fun drawHoveringText(g: GuiGraphicsExtractor, lines: List<String>, mouseX: Int, mouseY: Int) {
        if (lines.isEmpty()) return
        val at = g.pose().transformPosition(mouseX.toFloat(), mouseY.toFloat(), Vector2f())
        g.setComponentTooltipForNextFrame(font, lines.map { TextCompat.fromLegacy(it) }, at.x.toInt(), at.y.toInt())
    }
}
