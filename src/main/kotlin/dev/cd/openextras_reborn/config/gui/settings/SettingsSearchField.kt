package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyTextField
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * The settings search box (id 0) and the colour picker's hex box: a 1.8.9 text field with a flat
 * grey box and a cyan underline, a "Search: " prompt, and a green (results) or red (no results)
 * text colour. Its quirks are kept: when it is empty the prompt blinks with the cursor, and when
 * it is unfocused the prompt is drawn twice, one pixel apart.
 *
 * Ported from OpenExtras config.gui.settings.SettingsSearchField.
 */
class SettingsSearchField(id: Int, x: Int, y: Int) : LegacyTextField(id, x, y, 100, 20) {
    /** Green text when set, red otherwise. */
    @JvmField var highlighted = false
    @JvmField var placeholderColor = Color(163, 163, 163, 230).rgb

    init {
        focused = true
        maxStringLength = 128
        enabledColor = Color(57, 252, 8).rgb
        disabledColor = Color(250, 52, 2).rgb
    }

    override fun drawTextBox(g: GuiGraphicsExtractor) {
        if (!visible) return
        val unfocused = !focused
        if (enableBackgroundDrawing) {
            LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height - 4, placeholderColor)
            LegacyGui.drawRect(g, xPosition, yPosition + height - 2, xPosition + width, yPosition + (height - 4), Color(8, 244, 252, 255).rgb)
        }
        val color = if (highlighted) enabledColor else disabledColor
        val shown = if (unfocused && id == 0) "Search: §r$text" else text
        drawFlatText(g, shown, lineScrollOffset, color, if (id == 0) color else Color.gray.rgb, "Search: ")
    }

    /** Takes the mouse in GUI coordinates; the field lives at GUI scale 2. */
    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        super.mouseClicked((mouseX / SettingsScreen.scale).toInt(), (mouseY / SettingsScreen.scale).toInt(), mouseButton)
    }
}
