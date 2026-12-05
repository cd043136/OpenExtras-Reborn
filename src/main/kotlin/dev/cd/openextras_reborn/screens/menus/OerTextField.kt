package dev.cd.openextras_reborn.screens.menus

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyTextField
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * OpenExtras's text box: a flat grey box with a cyan underline (fainter when unfocused), green
 * text, and [prefix] in front when unfocused or as the prompt of an empty box. It always draws
 * from the start of the text (OpenExtras read a scroll offset of its own that never moved).
 *
 * Ported from OpenExtras screens.menus.SbeTextField.
 */
open class OerTextField(id: Int, x: Int, y: Int, width: Int, height: Int, private val prefix: String = "") :
    LegacyTextField(id, x, y, width, height) {
    @JvmField var backgroundColor = Color(163, 163, 163, 230).rgb

    init {
        maxStringLength = 256
    }

    override fun drawTextBox(g: GuiGraphicsExtractor) {
        if (!visible) return
        val unfocused = !focused
        if (enableBackgroundDrawing) {
            if (!unfocused) {
                LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height - 4, backgroundColor)
                LegacyGui.drawRect(g, xPosition, yPosition + height - 2, xPosition + width, yPosition + (height - 4), Color(8, 244, 252, 255).rgb)
            } else {
                LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height - 4, Color(163, 163, 163, 100).rgb)
                LegacyGui.drawRect(g, xPosition, yPosition + height - 2, xPosition + width, yPosition + (height - 4), Color(8, 244, 252, 100).rgb)
            }
        }
        val shown = if (unfocused) prefix + text else text
        drawFlatText(g, shown, 0, VALID_COLOR, VALID_COLOR, prefix)
    }

    private companion object {
        val VALID_COLOR = Color(57, 252, 8).rgb
    }
}
