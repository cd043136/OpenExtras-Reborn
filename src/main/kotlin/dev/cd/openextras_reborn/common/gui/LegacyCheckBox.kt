package dev.cd.openextras_reborn.common.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier

/**
 * Forge 1.8.9's `GuiCheckBox`: an 11 by 11 dark button box, an "x" when checked, and the label
 * to its right. Clicking it toggles [isChecked].
 */
class LegacyCheckBox(id: Int, x: Int, y: Int, text: String, var isChecked: Boolean) :
    LegacyButton(id, x, y, BOX_SIZE + 2 + LegacyGui.mc.font.width(text), BOX_SIZE, text) {

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        width = BOX_SIZE + 2 + LegacyGui.mc.font.width(displayString)
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BOX_SPRITE, xPosition, yPosition, BOX_SIZE, height)
        mouseDragged(g, mouseX, mouseY)
        val color = when {
            packedFGColour != 0 -> packedFGColour
            !enabled -> 10526880
            else -> 14737632
        }
        if (isChecked) LegacyGui.drawCenteredString(g, "x", xPosition + BOX_SIZE / 2 + 1, yPosition + 1, 14737632)
        LegacyGui.drawString(g, displayString, xPosition + BOX_SIZE + 2, yPosition + 2, color)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        if (!super.mousePressed(mouseX, mouseY)) return false
        isChecked = !isChecked
        return true
    }

    private companion object {
        const val BOX_SIZE = 11
        val BOX_SPRITE: Identifier = Identifier.withDefaultNamespace("widget/button_disabled")
    }
}
