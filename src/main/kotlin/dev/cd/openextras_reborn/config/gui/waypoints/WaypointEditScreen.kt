package dev.cd.openextras_reborn.config.gui.waypoints

import dev.cd.openextras_reborn.command.CommandColorPickerScreen
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.tracker.WaypointStore
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.gui.TextInputScreen
import dev.cd.openextras_reborn.config.gui.settings.DropdownButton
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import dev.cd.openextras_reborn.screens.menus.OerTextField
import dev.cd.openextras_reborn.skyblock.misc.waypoints.Waypoint
import dev.cd.openextras_reborn.skyblock.misc.waypoints.WaypointGroup
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * Creates or edits a waypoint folder: name, location (typed or picked from the island dropdown),
 * Edit (its waypoints), Hover (lists them), Color (colour and see-through). Done or Escape saves
 * it if no other folder has the same name and location and the location is a known island (an
 * unknown one is accepted when clicked again within 10 seconds).
 *
 * Quirk kept: a folder changed here gets a draft copy of this screen to come back to, made when
 * Edit or Color is clicked, so a colour picked while the name or location differs from the
 * saved folder is lost.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointEditScreen.
 */
class WaypointEditScreen private constructor(
    parentScreen: Screen?,
    private val group: WaypointGroup,
    private var isNew: Boolean,
    private val draftGroup: WaypointGroup?,
    private var points: MutableList<Waypoint>,
) : TextInputScreen(parentScreen, "Folder Name", "Location Name") {
    private var color = group.color
    private var seeThrough = group.seeThrough
    private var lastIslandWarningTime = -1L

    init {
        validator = ::saveIfValid
    }

    /** A new folder. */
    constructor(parentScreen: Screen?) :
        this(parentScreen, WaypointGroup("Filler Name", "Private Island", ArrayList(), true), true, null, ArrayList())

    /** An existing folder. */
    constructor(parentScreen: Screen?, group: WaypointGroup) :
        this(parentScreen, group, false, null, ArrayList(group.points))

    /** A copy of [screen] showing [draftGroup]'s name and location. */
    private constructor(screen: WaypointEditScreen, draftGroup: WaypointGroup) :
        this(screen.parentScreen, screen.group, screen.isNew, draftGroup, screen.points) {
        color = screen.color
        seeThrough = screen.seeThrough
    }

    private fun checkIslandName(text: String): Boolean {
        if (SkyblockIsland.fromName(text) != null) return true
        val closest = SkyblockIsland.fromNameFuzzy(text)
        if (closest != null) {
            ChatUtils.sendError("Unfortunately no such island exists! Did you mean " + closest.locationName + "?")
        } else {
            ChatUtils.sendError("Unfortunately no such island exists!")
        }
        ChatUtils.sendInfo("If you are sure this is the island name, please click again.")
        return false
    }

    /** The folder as the boxes describe it. */
    private fun edited(points: MutableList<Waypoint>) =
        WaypointGroup(key.text, value.text, points, group.active).withColor(group.color).withSeeThrough(group.seeThrough)

    /** Saves the folder unless another has its name and location or the island is unknown. */
    private fun saveIfValid(): Boolean {
        val candidate = edited(ArrayList())
        if ((candidate != group || isNew) && WaypointStore.WAYPOINT_GROUPS.contains(candidate)) {
            ChatUtils.sendError("A folder with this name and location already exists! Please change the name.")
            doneButton.enabled = false
            return false
        }
        val now = System.currentTimeMillis()
        if (now - lastIslandWarningTime >= 10000L && !checkIslandName(value.text)) {
            lastIslandWarningTime = now
            return false
        }
        group.name = key.text
        group.location = value.text
        group.points.clear()
        group.points.addAll(points)
        group.withColor(color).withSeeThrough(seeThrough)
        if (isNew) WaypointStore.WAYPOINT_GROUPS.add(group)
        DataFileManager.save(WaypointStore)
        return true
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE && !key.focused && !value.focused) {
            if (validator?.invoke() == false) return
            displayGuiScreen(parentScreen)
            return
        }
        super.keyTyped(typedChar, keyCode)
    }

    override fun initGui() {
        super.initGui()
        valueField = OerTextField(2, width / 2 - 100, height / 6 + 70, 160, 20)
        val shown = draftGroup ?: group
        key.setText(shown.name)
        value.setText(shown.location)
        buttonList.add(LegacyButton(0, width / 2 - 30, height / 6 + 120, 60, 20, "Edit"))
        buttonList.add(HoverPointsButton(1, width / 2 - 100, height / 6 + 120, 60, 20, "Hover"))
        buttonList.add(
            DropdownButton(-1, width / 2 + 65, height / 6 + 69, 35, 20, SkyblockIsland.LOCATION_NAMES)
                .withSelectListener { _, option ->
                    value.setText(option)
                    doneButton.enabled = true
                },
        )
        buttonList.add(ColorPreviewButton(-2, width / 2 + 40, height / 6 + 120, 60, 20, "Color"))
        doneButton.enabled = true
    }

    /** This screen if the folder is saved and unchanged, otherwise a draft copy showing the boxes. */
    private fun returnScreen(): WaypointEditScreen {
        val candidate = edited(points)
        return if (candidate == group && !isNew) this else WaypointEditScreen(this, candidate)
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button.id == 0) {
            displayGuiScreen(
                WaypointPointsEditorScreen(
                    group.name + " Waypoints", returnScreen(), "Location Name (or leave empty)", "Position (x,y,z)", points,
                ),
            )
            return
        }
        if (button.id == -2) {
            val picker = WaypointColorScreen(group)
            picker.setColor(group.color)
            val next = returnScreen()
            picker.closeCallback = {
                color = picker.getColor()
                displayGuiScreen(next)
                seeThrough = picker.seeThroughButton.toggled
            }
            DelayedTask({ displayGuiScreen(picker) }, 1)
        }
        super.actionPerformed(button)
    }

    override fun drawForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        super.drawForeground(g, mouseX, mouseY, partialTicks)
        LegacyGui.drawString(g, "Waypoints (" + points.size + "):", width / 2 - 100, height / 6 + 100, Color.white.rgb)
    }

    /** A disabled button that lists the folder's waypoints while hovered. Ported from OpenExtras HoverPointsButton. */
    private inner class HoverPointsButton(id: Int, x: Int, y: Int, width: Int, height: Int, text: String) :
        LegacyButton(id, x, y, width, height, text) {
        init {
            enabled = false
        }

        override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
            super.drawButton(g, mouseX, mouseY)
            if (isMouseOver()) LegacyGui.drawHoveringText(g, WaypointGroup.toPointLines(points), mouseX, mouseY)
        }
    }

    /** A button whose text is in the folder's chosen colour. Ported from OpenExtras ColorPreviewButton. */
    private inner class ColorPreviewButton(id: Int, x: Int, y: Int, width: Int, height: Int, text: String) :
        LegacyButton(id, x, y, width, height, text) {
        init {
            packedFGColour = color
        }

        override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
            packedFGColour = color
            super.drawButton(g, mouseX, mouseY)
        }
    }
}

/**
 * The folder colour picker: no Chroma box but a "See-Through" one, alpha between 40 and 252.
 * Escape unfocuses the hex box, or else hands the colour back.
 *
 * Ported from OpenExtras config.gui.waypoints.WaypointColorScreen.
 */
private class WaypointColorScreen(private val group: WaypointGroup) : CommandColorPickerScreen() {
    private lateinit var seeThroughBox: OerButton

    override val seeThroughButton: OerButton get() = seeThroughBox

    override fun initGui() {
        super.initGui()
        buttonList.remove(chromaButton)
        seeThroughBox = OerButton(1000, (width - 16 - LegacyGui.font.width("See-Through")) / 2, (0.875 * height + 20.0).toInt(), "See-Through", false)
        buttonList.add(seeThroughBox)
        seeThroughBox.toggled = group.seeThrough
        alphaSlider.max = 252.0f
        alphaSlider.min = 40.0f
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode != LegacyInput.KEY_ESCAPE) {
            super.keyTyped(typedChar, keyCode)
            return
        }
        if (hexField.focused) {
            hexField.setFocused(false)
        } else {
            closeCallback?.invoke()
        }
    }

    override fun onGuiClosed() {}
}
