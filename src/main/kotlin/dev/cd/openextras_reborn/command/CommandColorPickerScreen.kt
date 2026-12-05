package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.config.gui.settings.ColorPickerScreen
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import java.awt.Color

/**
 * A colour picker for a colour that is not a setting: it starts yellow, keeps the colour itself,
 * adds a "Chroma" box below and runs the close callback when closed.
 *
 * Ported from OpenExtras command.CommandColorPickerScreen.
 */
open class CommandColorPickerScreen : ColorPickerScreen(null) {
    private var pickedColor = Color.YELLOW.rgb
    var closeCallback: (() -> Unit)? = null
    protected lateinit var chromaButton: OerButton

    override fun initGui() {
        super.initGui()
        chromaButton = OerButton(1000, (width - 16 - LegacyGui.font.width("Chroma")) / 2, (0.875 * height + 20.0).toInt(), "Chroma", false)
        buttonList.add(chromaButton)
    }

    override fun getColor(): Int = pickedColor

    override fun setColor(value: Int) {
        pickedColor = value
    }

    override fun onGuiClosed() {
        closeCallback?.invoke()
    }

    /** The box under the picker: "Chroma" here, "See-Through" for waypoints. */
    open val seeThroughButton: OerButton get() = chromaButton
}
