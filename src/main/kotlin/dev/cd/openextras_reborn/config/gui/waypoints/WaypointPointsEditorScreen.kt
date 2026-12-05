package dev.cd.openextras_reborn.config.gui.waypoints

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.config.gui.ListButton
import dev.cd.openextras_reborn.config.gui.ListEditorScreen
import dev.cd.openextras_reborn.config.gui.TextInputScreen
import dev.cd.openextras_reborn.skyblock.misc.waypoints.Waypoint
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.util.Objects

/**
 * A waypoint row: name and coordinates either side of a thin line, each cut to 85 pixels with
 * ".." added once it is 80 or wider. Rows compare equal by their waypoint.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointPointButton.
 */
class WaypointPointButton(id: Int, x: Int, y: Int, width: Int, height: Int, val point: Waypoint) :
    ListButton(id, x, y, width, height) {
    private val name = point.name
    private val coords = point.coordsString

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        drawSelection(g)
        val color = 14737632
        var nameText = LegacyGui.trimStringToWidth(name, 85)
        if (LegacyGui.font.width(nameText) >= 80) nameText += ".."
        var coordsText = LegacyGui.trimStringToWidth(coords, 85)
        if (LegacyGui.font.width(coordsText) >= 80) coordsText += ".."
        LegacyGui.drawCenteredString(g, nameText, xPosition + width / 2 - 50, yPosition + (height - 12) / 2, color)
        LegacyGui.drawRect(g, xPosition + width / 2, yPosition + (height - 20) / 2 + 1, xPosition + width / 2 + 1, yPosition + (height + 10) / 2, -2039584)
        LegacyGui.drawCenteredString(g, coordsText, xPosition + width / 2 + 50, yPosition + (height - 12) / 2, color)
    }

    override fun equals(other: Any?): Boolean = this === other || other is WaypointPointButton && point == other.point

    override fun hashCode(): Int = Objects.hash(point)
}

/**
 * Edits a folder's waypoints. Clicking a row selects it, clicking it again (or Edit Setting) opens
 * [WaypointEntryScreen]; Add Setting opens it empty; Remove Setting removes the selected one.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointPointsEditorScreen.
 */
class WaypointPointsEditorScreen(
    title: String, parentScreen: Screen?, keyLabel: String, valueLabel: String, points: MutableList<Waypoint>,
) : ListEditorScreen<Waypoint>(title, parentScreen, keyLabel, valueLabel, points) {
    override fun addCustomButtons() {
        for ((i, point) in entries.withIndex()) {
            val n = i + 1
            buttonList.add(WaypointPointButton(100 + n, width / 2 - 100, 25 * n + 30, 200, 20, point))
        }
    }

    override fun onCustomButton(button: LegacyButton) {
        when {
            button.id > 100 -> {
                val row = button as WaypointPointButton
                if (row.selected) openEditor(row.point) else selectRow(row)
            }
            button.id == 1 -> openEditor(null)
            button.id == 2 -> openEditor((selectedRow as? WaypointPointButton ?: return).point)
            button.id == 3 -> {
                val row = selectedRow as? WaypointPointButton ?: return
                entries.remove(row.point)
                buttonList.clear()
                initGui()
                selectedRow = null
            }
        }
    }

    private fun openEditor(point: Waypoint?) {
        displayGuiScreen(WaypointEntryScreen(this, entries, point))
    }
}

/**
 * Adds or edits one waypoint: name (optional) and position. Done is enabled while there is a
 * position; it replaces the waypoint with the parsed one (an unreadable position just removes it).
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointEntryScreen.
 */
class WaypointEntryScreen(parentScreen: Screen?, private val points: MutableList<Waypoint>, point: Waypoint?) :
    TextInputScreen(parentScreen, "Waypoint Name (or leave empty)", "Position (X,Y,Z)") {
    private val isNew = point == null
    private val point = point ?: Waypoint(0, 0, 0, "")

    override fun initGui() {
        super.initGui()
        key.setText(point.name)
        value.setText(point.coordsString)
        doneButton.enabled = true
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        super.keyTyped(typedChar, keyCode)
        doneButton.enabled = value.text != ""
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button.id == 200) {
            if (!isNew) points.remove(point)
            Waypoint.parse(value.text, key.text)?.let { points.add(it) }
        }
        super.actionPerformed(button)
    }
}
