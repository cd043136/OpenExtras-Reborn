package dev.cd.openextras_reborn.screens.guieditor

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * A flat blue-grey gradient button; the short constructor centres it on x and sizes it to its text.
 * Ported from OpenExtras screens.guieditor.AutoWidthFlatButton.
 */
open class AutoWidthFlatButton(id: Int, x: Int, y: Int, width: Int, height: Int, text: String) :
    LegacyButton(id, x, y, width, height, text) {

    constructor(id: Int, centerX: Int, y: Int, text: String) :
        this(id, centerX - LegacyGui.font.width(text) / 2 - 10, y, LegacyGui.font.width(text) + 20, 20, text)

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        if (hovered && enabled) {
            LegacyGui.drawGradientRect(g, xPosition, yPosition, xPosition + width, yPosition + height, HOVER_GRADIENT_TOP, HOVER_GRADIENT_BOTTOM)
        } else {
            LegacyGui.drawGradientRect(g, xPosition, yPosition, xPosition + width, yPosition + height, GRADIENT_TOP, GRADIENT_BOTTOM)
        }
        mouseDragged(g, mouseX, mouseY)
        LegacyGui.drawCenteredString(g, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, textColor())
    }

    private companion object {
        val GRADIENT_TOP = Color(89, 125, 143, 205).rgb
        val GRADIENT_BOTTOM = Color(89, 125, 143, 95).rgb
        val HOVER_GRADIENT_TOP = Color(89, 125, 143, 255).rgb
        val HOVER_GRADIENT_BOTTOM = Color(89, 125, 143, 145).rgb
    }
}
