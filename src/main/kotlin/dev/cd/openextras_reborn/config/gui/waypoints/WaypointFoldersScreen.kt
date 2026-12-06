package dev.cd.openextras_reborn.config.gui.waypoints

import dev.cd.openextras_reborn.skyblock.misc.waypoints.WaypointRenderer
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.tracker.WaypointStore
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.gui.ListButton
import dev.cd.openextras_reborn.config.gui.ListEditorScreen
import dev.cd.openextras_reborn.config.gui.settings.DropdownButton
import dev.cd.openextras_reborn.config.gui.settings.DropdownSide
import dev.cd.openextras_reborn.config.gui.settings.SettingsListPanel
import dev.cd.openextras_reborn.screens.menus.OerTextField
import dev.cd.openextras_reborn.skyblock.misc.waypoints.WaypointGroup
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color
import java.util.TreeSet

/** A row of the folders list. Ported from OpenExtras config.gui.waypoints.WaypointGroupButton. */
abstract class WaypointGroupButton(id: Int, x: Int, y: Int, width: Int, height: Int, val group: WaypointGroup?) :
    ListButton(id, x, y, width, height) {
    /** The mouse is over the waypoint count, which shows the folder's waypoints. */
    var toggleHovered = false
        protected set

    protected companion object {
        val BACKGROUND_COLOR = Color(163, 163, 163, 128).rgb
        val HOVER_BACKGROUND_COLOR = Color(163, 163, 163, 64).rgb
    }
}

/**
 * A folder: name, location and waypoint count in three columns, its colour as a dot, and a green
 * (on) or red (off) bar below; a red frame in delete mode. Right click turns it on or off.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointFolderButton.
 */
class WaypointFolderButton(id: Int, x: Int, y: Int, width: Int, height: Int, group: WaypointGroup) :
    WaypointGroupButton(id, x, y, width, height, group) {
    var deleteMode = false
    private val folder: WaypointGroup get() = group!!

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        toggleHovered = visible && mouseX > xPosition + 2 * width / 3 + 5 && mouseX < xPosition + width - 5 &&
            mouseY > yPosition + 3 && mouseY < yPosition + height - 3
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        LegacyGui.drawRect(
            g, xPosition, yPosition, xPosition + width, yPosition + height - if (deleteMode) 1 else 2,
            if (hovered) HOVER_BACKGROUND_COLOR else BACKGROUND_COLOR,
        )
        val font = LegacyGui.font
        var name = LegacyGui.trimStringToWidth(folder.name, 100)
        if (font.width(folder.name) >= 100) name += ".."
        var location = LegacyGui.trimStringToWidth(folder.location, 100)
        if (font.width(folder.location) >= 100) location += ".."
        val color = 14737632
        LegacyGui.drawCenteredString(g, name, xPosition + 56, yPosition + 12, color)
        drawVerticalLine(g, xPosition + width / 3)
        LegacyGui.drawCenteredString(g, location, xPosition + 170, yPosition + 12, color)
        drawVerticalLine(g, xPosition + 2 * width / 3)
        val count = if (folder.points.isEmpty()) "Empty" else "${folder.points.size} Waypoints"
        LegacyGui.drawCenteredString(g, count, xPosition + 283, yPosition + 12, color)
        if (!deleteMode) {
            val bar = if (folder.active) -16715776 else -1048576
            LegacyGui.drawRect(g, xPosition, yPosition + height - 2, xPosition + width, yPosition + height, bar)
        } else {
            val red = -65536
            LegacyGui.drawRect(g, xPosition, yPosition + height - 1, xPosition + width, yPosition + height, red)
            LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + 1, red)
            LegacyGui.drawRect(g, xPosition, yPosition, xPosition + 1, yPosition + height, red)
            LegacyGui.drawRect(g, xPosition + width - 1, yPosition, xPosition + width, yPosition + height, red)
        }
        RenderUtils.drawFilledCircle(g, xPosition + 3, yPosition + 3, 2, folder.color)
    }

    /** `Gui.drawVerticalLine(x, y + 4, y + 28)`. */
    private fun drawVerticalLine(g: GuiGraphicsExtractor, x: Int) {
        LegacyGui.drawRect(g, x, yPosition + 5, x + 1, yPosition + 28, -2039584)
    }

    /** A right click: turns the folder on or off, unless in delete mode. */
    fun onToggleClicked(mouseX: Int, mouseY: Int) {
        if (deleteMode || !mousePressed(mouseX, mouseY)) return
        folder.active = !folder.active
    }
}

/** The "+" row after the folders; it opens a new folder. Ported from OpenExtras config.gui.waypoints.AddFolderButton. */
class AddFolderButton(id: Int, x: Int, y: Int, width: Int, height: Int) : WaypointGroupButton(id, x, y, width, height, null) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, HOVER_BACKGROUND_COLOR)
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(xPosition + width / 2.0f, yPosition + height / 2.0f - 11.0f)
        pose.scale(3.0f, 3.0f)
        LegacyGui.drawCenteredString(g, "+", 0, 0, -2039584)
        pose.popMatrix()
    }
}

/**
 * The waypoint folders: one row per folder (click to edit, right click to turn on/off, hover the
 * count to list its waypoints), filter boxes for name (Ctrl+F) and location with a location
 * dropdown, and Add, Delete (toggles delete mode, where a click deletes) and Sharing (import and
 * export). Escape closes it, saves the folders and refreshes the shown waypoints.
 *
 * Quirk kept: Escape also reopens the parent screen a tick later, even when it only unfocuses a
 * filter box.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointFoldersScreen.
 */
class WaypointFoldersScreen(parentScreen: Screen?) :
    ListEditorScreen<Any>("Waypoints", parentScreen, "", "", ArrayList()) {
    private val groups = WaypointStore.WAYPOINT_GROUPS
    private lateinit var folderFilterField: OerTextField
    private lateinit var locationFilterField: OerTextField
    private var deleteMode = false

    override val minListTop = 35
    override val rowsBottomMargin = 58

    override fun layoutEditor() {
        buttonList.add(LegacyButton(-1, width / 2 - 145, height - 38, 90, 20, "Add"))
        buttonList.add(LegacyButton(-2, width / 2 - 50, height - 38, 90, 20, "Delete"))
        buttonList.add(LegacyButton(-3, width / 2 + 45, height - 38, 90, 20, "Sharing"))
        listPanel = SettingsListPanel(
            (LIST_WIDTH_FRACTION * width).toInt(), listTop, minOf((height * LIST_BOTTOM_FRACTION).toInt(), height - 45),
            (LIST_LEFT_FRACTION * width).toInt(), 15, groups.size * 3 + 4,
        )
        folderFilterField = OerTextField(-100, 0, 0, 100, 20, "Folder: ").apply {
            canLoseFocus = true
            setFocused(false)
            visible = true
        }
        locationFilterField = OerTextField(-101, width - 100, 0, 100, 20, "Location: ").apply {
            canLoseFocus = true
            setFocused(false)
            visible = true
        }
        buttonList.add(
            DropdownButton(-102, width - 138, -1, 35, 20, SkyblockIsland.LOCATION_NAMES)
                .withSelectListener { _, option ->
                    locationFilterField.setText(option)
                    applyFilter(folderFilterField.text.lowercase(), option.lowercase())
                }
                .withSide(DropdownSide.LEFT),
        )
        addCustomButtons()
    }

    override fun drawListButtons() = placeRows(45) { it is ListButton }

    override fun drawForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        folderFilterField.drawTextBox(g)
        locationFilterField.drawTextBox(g)
        for (button in buttonList) {
            if (button is WaypointFolderButton && button.toggleHovered) {
                LegacyGui.drawHoveringText(g, button.group!!.pointLines, mouseX, mouseY)
            }
        }
    }

    override fun addCustomButtons() = addGroupButtons(groups)

    private fun addGroupButtons(folders: Set<WaypointGroup>) {
        var n = 1
        for (folder in folders) {
            buttonList.add(WaypointFolderButton(100 + n, width / 2 - 170, 45 * n + 30, 340, 32, folder))
            n++
        }
        buttonList.add(AddFolderButton(-1, width / 2 - 170, 45 * n + 30, 340, 32))
    }

    override fun actionPerformed(button: LegacyButton) = onCustomButton(button)

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        super.keyTyped(typedChar, keyCode)
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            if (folderFilterField.focused) {
                folderFilterField.setFocused(false)
            } else if (locationFilterField.focused) {
                locationFilterField.setFocused(false)
            } else {
                displayGuiScreen(null)
                DataFileManager.save(WaypointStore)
                WaypointRenderer.refreshActiveWaypoints()
            }
        }
        if (!folderFilterField.focused && keyCode == LegacyInput.KEY_F && LegacyInput.isCtrlKeyDown() &&
            !LegacyInput.isShiftKeyDown() && !LegacyInput.isAltKeyDown()
        ) {
            folderFilterField.setFocused(true)
            return
        }
        if (!folderFilterField.textboxKeyTyped(typedChar, keyCode) &&
            !locationFilterField.textboxKeyTyped(typedChar, keyCode)
        ) {
            return
        }
        val folder = folderFilterField.text.lowercase()
        val location = locationFilterField.text.lowercase()
        if (folder.isEmpty() && location.isEmpty()) {
            buttonList.removeIf { it is WaypointGroupButton }
            addCustomButtons()
        } else {
            applyFilter(folder, location)
        }
    }

    private fun applyFilter(folder: String, location: String) {
        val shown = TreeSet<WaypointGroup>()
        for (group in groups) {
            if (folder.isNotEmpty() && !group.name.lowercase().contains(folder)) continue
            if (location.isEmpty() || group.location.lowercase().contains(location)) shown.add(group)
        }
        buttonList.removeIf { it is WaypointGroupButton }
        addGroupButtons(shown)
    }

    override fun onGuiClosed() {}

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        super.mouseClicked(mouseX, mouseY, mouseButton)
        if (mouseButton == 0) {
            focusOnClick(folderFilterField, mouseX, mouseY)
            focusOnClick(locationFilterField, mouseX, mouseY)
            return
        }
        if (mouseButton == 1) {
            for (button in buttonList) if (button is WaypointFolderButton) button.onToggleClicked(mouseX, mouseY)
        }
    }

    /** A click focuses an unfocused box it is in and unfocuses a focused one. */
    private fun focusOnClick(field: OerTextField, mouseX: Int, mouseY: Int) {
        field.setFocused(
            !field.focused && mouseX >= field.xPosition && mouseY >= field.yPosition &&
                mouseX < field.xPosition + field.width && mouseY < field.yPosition + field.height,
        )
    }

    override fun onCustomButton(button: LegacyButton) {
        when {
            button.id == -1 -> {
                if (deleteMode) return
                displayGuiScreen(WaypointEditScreen(this))
            }
            button is WaypointFolderButton -> {
                if (!button.group!!.remote) {
                    if (button.deleteMode) {
                        buttonList.remove(button)
                        groups.remove(button.group)
                        listPanel?.let {
                            it.size -= 2
                            it.scrollDistance -= 20.0f
                        }
                    } else {
                        displayGuiScreen(WaypointEditScreen(this, button.group))
                    }
                    return
                }
                ChatUtils.sendError("This is a remotely provided file. You may not edit it! §e§l(WIP)")
                ChatUtils.addMessage("§aRight click to enable/disable this folder.")
            }
            button.id == -2 -> {
                deleteMode = button.displayString == "Delete"
                button.displayString = if (deleteMode) "Deleting.." else "Delete"
                for (other in buttonList) if (other is WaypointFolderButton) other.deleteMode = deleteMode
            }
            button.id == -3 -> displayGuiScreen(WaypointSharingScreen(this))
        }
    }
}
