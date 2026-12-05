package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.screens.menus.OerTextField
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * Edits one string of [values] (or adds one when [text] is null) with Done and Cancel. Done
 * changes the list only if the text changed and is not in it yet. The cursor never blinks
 * (OpenExtras never ticked the field).
 *
 * Ported from OpenExtras config.gui.settings.TextEntryScreen.
 */
open class TextEntryScreen(
    private val parentScreen: Screen?,
    private val values: MutableList<String>,
    private val label: String,
    text: String?,
) : LegacyScreen() {
    private val isNew = text == null
    private val initialText = text ?: ""
    private val index = values.indexOf(text).let { if (it != -1) it else values.size - 1 }
    private lateinit var textField: OerTextField

    override fun initGui() {
        buttonList.add(LegacyButton(200, width / 2 + 5, height / 6 + 168, 150, 20, "Done"))
        buttonList.add(LegacyButton(100, width / 2 + -155, height / 6 + 168, 150, 20, "Cancel"))
        textField = OerTextField(1, width / 2 - 100, height / 6 + 40, 200, 20)
        textField.maxStringLength = 256
        textField.setText(initialText)
        buttonList.forEach { if (it.id == 200 && textField.text == "") it.enabled = false }
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        super.drawScreen(g, mouseX, mouseY, partialTicks)
        LegacyGui.drawString(g, label, width / 2 - 100, height / 6 + 20, Color.white.rgb)
        textField.drawTextBox(g)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            if (textField.focused) {
                textField.setFocused(false)
            } else {
                displayGuiScreen(parentScreen)
            }
            return
        }
        if (textField.focused) textField.textboxKeyTyped(typedChar, keyCode)
        buttonList.forEach { if (it.id == 200) it.enabled = textField.text != "" }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        val field = textField
        field.setFocused(
            !field.focused && mouseX >= field.xPosition && mouseY >= field.yPosition &&
                mouseX < field.xPosition + field.width && mouseY < field.yPosition + field.height,
        )
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun actionPerformed(button: LegacyButton) {
        when (button.id) {
            200 -> {
                val text = textField.text
                if (text != initialText && !values.contains(text)) {
                    if (isNew) {
                        values.add(text)
                    } else {
                        values.removeAt(index)
                        values.add(index, text)
                    }
                }
                displayGuiScreen(parentScreen)
            }
            100 -> displayGuiScreen(parentScreen)
        }
    }
}
