package dev.cd.openextras_reborn.screens.guieditor

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * A 16×16 on/off box: green when on, red when off, with a dark border and its text in green to
 * the right. Clicking flips it.
 *
 * Ported from OpenExtras screens.guieditor.SbeButton.
 */
open class OerButton(id: Int, x: Int, y: Int, text: String, var toggled: Boolean) : LegacyButton(id, x, y, 16, 16, text) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        val fill = if (toggled) Color(0, 250, 0).rgb else Color(250, 0, 0).rgb
        LegacyGui.drawRect(g, xPosition - 1, yPosition - 1, xPosition + width + 1, yPosition + height + 1, Color(66, 67, 84).rgb)
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, fill)
        LegacyGui.drawString(g, displayString, xPosition + width + 5, yPosition + height / 2 - 4, 65280)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val pressed = super.mousePressed(mouseX, mouseY)
        if (pressed) toggled = !toggled
        return pressed
    }
}
