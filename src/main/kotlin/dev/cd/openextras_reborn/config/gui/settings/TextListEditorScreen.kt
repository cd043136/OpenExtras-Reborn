package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.config.gui.ListButton
import dev.cd.openextras_reborn.config.gui.ListEditorScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.util.Objects

/**
 * A text row: the trimmed text centred, cut to 170 pixels with ".." added once it is 165 or
 * wider. Rows compare equal by their text.
 *
 * Ported from OpenExtras config.gui.settings.TextListButton.
 */
class TextListButton(id: Int, x: Int, y: Int, width: Int, height: Int, text: String) :
    ListButton(id, x, y, width, height) {
    val text: String = text.trim()

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        drawSelection(g)
        var shown = LegacyGui.trimStringToWidth(text, 170)
        if (LegacyGui.font.width(shown) >= 165) shown += ".."
        LegacyGui.drawCenteredString(g, shown, xPosition + width / 2, yPosition + (height - 12) / 2, 14737632)
    }

    override fun equals(other: Any?): Boolean = this === other || other is TextListButton && text == other.text

    override fun hashCode(): Int = Objects.hash(text)
}

/**
 * Edits a list of strings. Clicking a row selects it, clicking it again (or Edit Setting) opens
 * [TextEntryScreen]; Add Setting opens it empty; Remove Setting removes the selected row's text.
 *
 * Quirks kept: rows start at id 100, so the first row can't be moved; Remove removes the trimmed
 * text, so an entry with spaces around it stays.
 *
 * Ported from OpenExtras config.gui.settings.TextListEditorScreen.
 */
class TextListEditorScreen(
    title: String, parentScreen: Screen?, keyLabel: String, valueLabel: String?, values: MutableList<String>,
) : ListEditorScreen<String>(title, parentScreen, keyLabel, valueLabel.orEmpty(), values) {
    override fun addCustomButtons() {
        for ((i, text) in entries.withIndex()) {
            buttonList.add(TextListButton(100 + i, width / 2 - 100, 25 * i + 30, 200, 20, text))
        }
    }

    override fun onCustomButton(button: LegacyButton) {
        when {
            button.id > 99 -> {
                val row = button as TextListButton
                if (row.selected) openEditor(row.text) else selectRow(row)
            }
            button.id == 1 -> openEditor(null)
            button.id == 2 -> openEditor((selectedRow as? TextListButton ?: return).text)
            button.id == 3 -> {
                val row = selectedRow as? TextListButton ?: return
                entries.remove(row.text)
                buttonList.clear()
                initGui()
                selectedRow = null
            }
        }
    }

    private fun openEditor(text: String?) {
        displayGuiScreen(TextEntryScreen(this, entries, keyLabel, text))
    }
}
