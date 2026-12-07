package dev.cd.openextras_reborn.config.gui

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.gui.settings.SettingsListPanel
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color
import java.util.Collections

/** A row of a [ListEditorScreen]: flat grey with a cyan underline while selected. Ported from OpenExtras config.gui.ListButton. */
abstract class ListButton(id: Int, x: Int, y: Int, width: Int, height: Int) : LegacyButton(id, x, y, width, height, "") {
    @JvmField var selected = false

    abstract override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int)

    /** The selected look: a grey box and a cyan underline. */
    protected fun drawSelection(g: GuiGraphicsExtractor) {
        if (!selected) return
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height - 4, COLOR_GRAY)
        LegacyGui.drawRect(g, xPosition, yPosition + height - 2, xPosition + width, yPosition + (height - 4), COLOR_CYAN)
    }

    protected companion object {
        val COLOR_GRAY = Color(163, 163, 163, 230).rgb
        val COLOR_CYAN = Color(8, 244, 252, 255).rgb
    }
}

/**
 * Edits a list shown as a scrolling column of [ListButton]s: Add, Edit, Remove, Move Up and Move
 * Down along the bottom. Escape goes back to [parentScreen] a tick later and runs the save
 * callback; closing saves the config. Subclasses add the rows ([addCustomButtons], ids above 100)
 * and handle Add/Edit/Remove and row clicks ([onCustomButton]).
 *
 * Quirk kept: rows are only moved, and Move Up/Down only updated, for ids above 100, so a row
 * with id 100 (a text list's first) can't be moved.
 *
 * Ported from OpenExtras config.gui.ListEditorScreen.
 */
abstract class ListEditorScreen<T>(
    protected val title: String,
    protected val parentScreen: Screen?,
    protected val keyLabel: String,
    protected val valueLabel: String,
    protected val entries: MutableList<T>,
) : OerScreen() {
    protected var selectedRow: ListButton? = null
    private var previousSelectedRow: ListButton? = null
    protected var listPanel: SettingsListPanel? = null
    private var saveCallback: (() -> Unit)? = null
    private lateinit var moveUpButton: LegacyButton
    private lateinit var moveDownButton: LegacyButton

    /** The list's top is at least this far down. */
    protected open val minListTop = 45

    /** Rows are hidden this far from the bottom (and lower). */
    protected open val rowsBottomMargin = 45

    protected val listTop: Int get() = maxOf((LIST_TOP_FRACTION * height).toInt(), minListTop)

    override fun initGui() {
        super.initGui()
        layoutEditor()
    }

    /** The bottom buttons, the list panel and the rows. */
    protected open fun layoutEditor() {
        val scroll = listPanel?.scrollDistance ?: 0f
        val bottomButtons = layoutBottomButtons()
        moveUpButton = bottomButtons[3]
        moveDownButton = bottomButtons[4]
        buttonList.addAll(bottomButtons)
        listPanel = SettingsListPanel(
            (LIST_WIDTH_FRACTION * width).toInt(), listTop, minOf((height * LIST_BOTTOM_FRACTION).toInt(), height - 35),
            (LIST_LEFT_FRACTION * width).toInt(), 15, entries.size * 2 + 1,
        ).also { it.scrollDistance = scroll }
        addCustomButtons()
        val previous = previousSelectedRow ?: return
        for (button in buttonList) {
            if (previous != button) continue
            selectedRow = button as ListButton
            button.selected = true
            previousSelectedRow = null
            break
        }
    }

    /**
     * Add, Edit, Remove, Move Up and Move Down (ids 1-5) along the bottom: OpenExtras's 90-wide
     * buttons 95 apart (470 wide, from the middle - 240) when the screen has room. On narrower
     * screens they shrink to fit with [BOTTOM_MARGIN] at the sides, and a label that no longer
     * fits drops to its short form ("Remove Setting" → "Remove", "Move Down" → "Down").
     */
    private fun layoutBottomButtons(): List<LegacyButton> {
        val y = height - 38
        if (width / 2 - 240 >= BOTTOM_MARGIN) {
            return BOTTOM_LABELS.mapIndexed { i, (label, _) -> LegacyButton(i + 1, width / 2 - 240 + 95 * i, y, 90, 20, label) }
        }
        val gap = 5
        val buttonWidth = (width - 2 * BOTTOM_MARGIN - gap * (BOTTOM_LABELS.size - 1)) / BOTTOM_LABELS.size
        val left = (width - (buttonWidth * BOTTOM_LABELS.size + gap * (BOTTOM_LABELS.size - 1))) / 2
        return BOTTOM_LABELS.mapIndexed { i, (label, short) ->
            val shown = if (LegacyGui.font.width(label) <= buttonWidth - 4) label else short
            LegacyButton(i + 1, left + (buttonWidth + gap) * i, y, buttonWidth, 20, shown)
        }
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode != LegacyInput.KEY_ESCAPE) return
        DelayedTask({ displayGuiScreen(parentScreen) }, 1)
        saveCallback?.invoke()
    }

    override fun onGuiClosed() {
        ConfigManager.save()
    }

    override fun mouseWheel(mouseX: Int, mouseY: Int, dWheel: Int) {
        listPanel?.mouseWheel(dWheel)
    }

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 128).rgb, Color(0, 0, 0, 192).rgb)
        listPanel?.drawScreen(g, mouseX, mouseY)
        LegacyGui.drawCenteredString(g, "§f$title", width / 2, 24, 0)
        drawListButtons()
    }

    /** Places the buttons [isRow] accepts down the list, [spacing] apart, hiding those outside it. */
    protected fun placeRows(spacing: Int = 30, isRow: (LegacyButton) -> Boolean) {
        var offset = -20
        for (button in buttonList) {
            if (!isRow(button)) continue
            placeRow(button, offset)
            offset += spacing
        }
    }

    private fun placeRow(button: LegacyButton, offset: Int) {
        val panel = listPanel ?: return
        val y = offset + (listTop * 2 - panel.scrollDistance).toInt() - LegacyGui.FONT_HEIGHT / 2.0
        if (y < listTop - 2 + LegacyGui.FONT_HEIGHT * 1.0 ||
            y > minOf((height * LIST_BOTTOM_FRACTION).toInt(), height - rowsBottomMargin) - 10
        ) {
            button.visible = false
        } else {
            button.visible = true
            button.yPosition = (y - LegacyGui.FONT_HEIGHT).toInt()
        }
    }

    protected open fun drawListButtons() = placeRows { it is ListButton }

    /** Runs [callback] when Escape leaves the editor. */
    fun withSaveCallback(callback: () -> Unit): ListEditorScreen<T> {
        saveCallback = callback
        return this
    }

    protected abstract fun addCustomButtons()

    protected abstract fun onCustomButton(button: LegacyButton)

    override fun actionPerformed(button: LegacyButton) {
        when {
            button.id > 100 -> {
                val row = button as ListButton
                if (!row.selected) {
                    selectedRow = row
                    val index = buttonList.indexOf(row) - 5
                    moveUpButton.enabled = true
                    moveDownButton.enabled = true
                    if (index == 0) moveUpButton.enabled = false
                    if (index >= entries.size - 1) moveDownButton.enabled = false
                }
            }
            button.id == 4 -> {
                val row = selectedRow ?: return
                if (row.id <= 100) return
                val index = buttonList.indexOf(row) - 5
                if (index == 0) return
                Collections.swap(entries, index, index - 1)
                buttonList.clear()
                previousSelectedRow = row
                initGui()
            }
            button.id == 5 -> {
                val row = selectedRow ?: return
                if (row.id <= 100) return
                val index = buttonList.indexOf(row) - 5
                if (index >= entries.size - 1) return
                Collections.swap(entries, index, index + 1)
                buttonList.clear()
                previousSelectedRow = row
                initGui()
            }
        }
        onCustomButton(button)
    }

    /** Deselects every row and selects [row]. */
    protected fun selectRow(row: ListButton) {
        for (button in buttonList) if (button is ListButton) button.selected = false
        row.selected = true
        selectedRow = row
    }

    protected companion object {
        const val LIST_TOP_FRACTION = 0.0884086444
        const val LIST_BOTTOM_FRACTION = 0.9115913555992141
        const val LIST_WIDTH_FRACTION = 0.875
        const val LIST_LEFT_FRACTION = 0.0625

        /** Space kept at the screen's sides when the bottom buttons have to shrink. */
        private const val BOTTOM_MARGIN = 4

        /** The bottom buttons' labels, with the short form used when the full one doesn't fit. */
        private val BOTTOM_LABELS = listOf(
            "Add Setting" to "Add",
            "Edit Setting" to "Edit",
            "Remove Setting" to "Remove",
            "Move Up" to "Up",
            "Move Down" to "Down",
        )
    }
}
