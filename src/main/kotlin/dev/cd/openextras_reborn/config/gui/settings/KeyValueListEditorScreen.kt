package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.config.gui.ListButton
import dev.cd.openextras_reborn.config.gui.ListEditorScreen
import dev.cd.openextras_reborn.config.gui.TextInputScreen
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.util.Objects

/**
 * A key/value row: the key and the value centred either side of a thin line, each cut to 85
 * pixels with ".." added once it is 80 or wider. Rows compare equal by their entry.
 *
 * Ported from OpenExtras config.gui.settings.KeyValueListButton.
 */
class KeyValueListButton(id: Int, x: Int, y: Int, width: Int, height: Int, val entry: KeyValueEntry) :
    ListButton(id, x, y, width, height) {
    private val key = entry.key
    // OpenExtras threw drawing an entry without a value; it is shown empty instead.
    private val value = entry.value.orEmpty()

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        drawSelection(g)
        val color = 14737632
        var keyText = LegacyGui.trimStringToWidth(key, 85)
        if (LegacyGui.font.width(keyText) >= 80) keyText += ".."
        var valueText = LegacyGui.trimStringToWidth(value, 85)
        if (LegacyGui.font.width(valueText) >= 80) valueText += ".."
        LegacyGui.drawCenteredString(g, keyText, xPosition + width / 2 - 50, yPosition + (height - 12) / 2, color)
        // Gui.drawVerticalLine(x, top, bottom): one pixel wide, from top + 1 to bottom
        LegacyGui.drawRect(g, xPosition + width / 2, yPosition + (height - 20) / 2 + 1, xPosition + width / 2 + 1, yPosition + (height + 10) / 2, -2039584)
        LegacyGui.drawCenteredString(g, valueText, xPosition + width / 2 + 50, yPosition + (height - 12) / 2, color)
    }

    override fun equals(other: Any?): Boolean = this === other || other is KeyValueListButton && entry == other.entry

    override fun hashCode(): Int = Objects.hash(entry)
}

/**
 * Edits a list of [KeyValueEntry]s. Clicking a row selects it, clicking it again (or Edit
 * Setting) opens [KeyValueInputScreen]; Add Setting opens it empty; Remove Setting removes the
 * selected row.
 *
 * Ported from OpenExtras config.gui.settings.KeyValueListEditorScreen.
 */
open class KeyValueListEditorScreen(
    title: String, parentScreen: Screen?, keyLabel: String, valueLabel: String, entries: MutableList<KeyValueEntry>,
) : ListEditorScreen<KeyValueEntry>(title, parentScreen, keyLabel, valueLabel, entries) {
    override fun addCustomButtons() {
        for ((i, entry) in entries.withIndex()) {
            val n = i + 1
            buttonList.add(KeyValueListButton(100 + n, width / 2 - 100, 25 * n + 30, 200, 20, entry))
        }
    }

    override fun onCustomButton(button: LegacyButton) {
        when {
            button.id > 100 -> {
                val row = button as KeyValueListButton
                if (row.selected) openEditor(row.entry) else selectRow(row)
            }
            button.id == 1 -> openEditor(null)
            button.id == 2 -> openEditor((selectedRow as? KeyValueListButton ?: return).entry)
            button.id == 3 -> {
                val row = selectedRow as? KeyValueListButton ?: return
                entries.remove(row.entry)
                buttonList.clear()
                initGui()
                selectedRow = null
            }
        }
    }

    private fun openEditor(entry: KeyValueEntry?) {
        displayGuiScreen(KeyValueInputScreen(this, entries, entry, keyLabel, valueLabel))
    }
}

/**
 * A [KeyValueListEditorScreen] with an on/off box right of each row that flips the entry's
 * enabled flag.
 *
 * Ported from OpenExtras config.gui.settings.ToggleableKeyValueListEditorScreen.
 */
class ToggleableKeyValueListEditorScreen(
    title: String, parentScreen: Screen?, keyLabel: String, valueLabel: String, entries: MutableList<KeyValueEntry>,
) : KeyValueListEditorScreen(title, parentScreen, keyLabel, valueLabel, entries) {
    override fun addCustomButtons() {
        super.addCustomButtons()
        for ((i, entry) in entries.withIndex()) {
            val n = i + 1
            buttonList.add(OerButton(1000 + n, width / 2 + 120, 25 * n + 30, "", entry.isEnabled))
        }
    }

    override fun drawListButtons() {
        placeRows { it is ListButton }
        placeRows { it is OerButton }
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button.id >= 1000) onCustomButton(button) else super.actionPerformed(button)
    }

    override fun onCustomButton(button: LegacyButton) {
        if (button.id < 1000) {
            super.onCustomButton(button)
            return
        }
        if (button !is OerButton) return
        val rowId = button.id - 900
        val entry = buttonList.firstOrNull { it.id == rowId && it is KeyValueListButton }
            ?.let { (it as KeyValueListButton).entry } ?: return
        entry.isEnabled = !entry.isEnabled
        button.toggled = entry.isEnabled
    }
}

/**
 * Adds or edits one [KeyValueEntry] of a list; Done writes the boxes into it (adding it to the
 * list if new). The boxes are refilled from the entry on every layout, so Done starts disabled.
 *
 * Ported from OpenExtras config.gui.settings.KeyValueInputScreen.
 */
class KeyValueInputScreen(
    screen: Screen?,
    private val entries: MutableList<KeyValueEntry>,
    entry: KeyValueEntry?,
    keyLabel: String,
    valueLabel: String,
) : TextInputScreen(screen, keyLabel, valueLabel) {
    private val entry = entry ?: KeyValueEntry("", "")

    override fun initGui() {
        super.initGui()
        key.setText(entry.key)
        value.setText(entry.value.orEmpty())
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button.id == 200) {
            if (!entries.contains(entry)) entries.add(entry)
            entry.key = key.text
            entry.value = value.text
        }
        super.actionPerformed(button)
    }
}
