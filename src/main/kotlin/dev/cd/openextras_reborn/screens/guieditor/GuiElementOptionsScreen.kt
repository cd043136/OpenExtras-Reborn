package dev.cd.openextras_reborn.screens.guieditor

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.config.gui.SliderButton
import dev.cd.openextras_reborn.config.gui.SliderListener
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.TextAlignment
import dev.cd.openextras_reborn.skyblock.hud.TextStyle
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * A slider over an option list that shows the chosen option's name in vanilla button colours.
 * Ported from OpenExtras screens.guieditor.TextStyleSlider and AlignmentSlider.
 */
private class OptionSlider(
    x: Double, y: Double, width: Int, height: Int, value: Float, max: Float,
    private val label: () -> String, onSet: (Int) -> Unit,
) : SliderButton(x, y, width, height, value, 0.0f, max, 1.0f, object : SliderListener {
    override fun onValueChanged(position: Float) {}

    override fun onValueSet(value: Int) = onSet(value)
}) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, Color(8, 244, 252, 150).rgb)
        mouseDragged(g, mouseX, mouseY)
        LegacyGui.drawCenteredString(g, label(), xPosition + width / 2, yPosition + (height - 8) / 2, textColor())
    }
}

/**
 * A HUD element's text style and alignment, with its preview in the middle. Closing goes back to
 * the HUD editor.
 *
 * Quirk kept: the dark backdrop is drawn over the sliders.
 *
 * Ported from OpenExtras screens.guieditor.GuiElementOptionsScreen.
 */
class GuiElementOptionsScreen(private val element: HudElement, private val parentScreen: Screen?) : LegacyScreen() {
    override fun initGui() {
        buttonList.add(
            OptionSlider(
                (width / 2 - 40).toDouble(), height / 2.0 + 20.0, 80, 15, element.textStyle.toFloat(), (TextStyle.NAMES.size - 1).toFloat(),
                { TextStyle.NAMES[element.textStyle] }, { element.textStyle = it },
            ),
        )
        buttonList.add(
            OptionSlider(
                (width / 2 - 40).toDouble(), height / 2.0 + 40.0, 80, 15, element.alignment.toFloat(), 2.0f,
                { TextAlignment.NAMES[element.alignment] }, { element.alignment = it },
            ),
        )
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        super.drawScreen(g, mouseX, mouseY, partialTicks)
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 48).rgb, Color(0, 0, 0, 96).rgb)
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(width / 2.0f, height / 2.0f)
        pose.translate(-element.getWidth() / 2.0f, -element.getHeight().toFloat())
        LegacyGui.drawRect(g, 0, 0, element.getWidth(), element.getHeight(), Color(255, 255, 255, 40).rgb)
        HudManager.drawTo(g) { element.renderPreview() }
        pose.popMatrix()
    }

    override fun onGuiClosed() {
        DelayedTask({ mc.gui.setScreen(parentScreen) }, 1)
    }
}
