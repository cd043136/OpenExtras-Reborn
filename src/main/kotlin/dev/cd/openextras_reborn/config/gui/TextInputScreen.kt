package dev.cd.openextras_reborn.config.gui

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.screens.menus.OerTextField
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * Two labelled text boxes (key and value) with Done and Cancel. Done is enabled only while both
 * boxes have text; it runs the save callback, then goes back unless the validator says no. Tab
 * moves from the key box to the value box, Left Shift+Tab back. Escape unfocuses the boxes, or
 * goes back when neither is focused.
 *
 * Quirks kept: clicking a focused box unfocuses it; the cursor never blinks (nothing ticks the
 * boxes).
 *
 * Ported from OpenExtras config.gui.TextInputScreen.
 */
abstract class TextInputScreen(
    protected val parentScreen: Screen?,
    private val keyLabel: String,
    private val valueLabel: String,
) : OerScreen() {
    protected var saveCallback: (() -> Unit)? = null
    protected var validator: (() -> Boolean)? = null
    protected lateinit var doneButton: LegacyButton
    protected lateinit var cancelButton: LegacyButton
    protected var keyField: OerTextField? = null
    protected var valueField: OerTextField? = null

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {}

    override fun initGui() {
        super.initGui()
        doneButton = LegacyButton(200, width / 2 + 5, height / 6 + 168, 150, 20, "Done")
        buttonList.add(doneButton)
        cancelButton = LegacyButton(100, width / 2 + -155, height / 6 + 168, 150, 20, "Cancel")
        buttonList.add(cancelButton)
        val keyText = keyField?.text
        keyField = OerTextField(1, width / 2 - 100, height / 6 + 20, 200, 20).also { if (keyText != null) it.setText(keyText) }
        val valueText = valueField?.text
        valueField = OerTextField(2, width / 2 - 100, height / 6 + 70, 200, 20).also { if (valueText != null) it.setText(valueText) }
        if (key.text == "" || value.text == "") doneButton.enabled = false
    }

    protected val key: OerTextField get() = keyField!!
    protected val value: OerTextField get() = valueField!!

    override fun drawForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawString(g, keyLabel, width / 2 - 100, height / 6, Color.white.rgb)
        LegacyGui.drawString(g, valueLabel, width / 2 - 100, height / 6 + 50, Color.white.rgb)
        key.drawTextBox(g)
        value.drawTextBox(g)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            if (key.focused || value.focused) {
                key.setFocused(false)
                value.setFocused(false)
            } else {
                displayGuiScreen(parentScreen)
            }
            return
        }
        if (keyCode == LegacyInput.KEY_TAB) {
            if (key.focused) {
                key.setFocused(false)
                value.setFocused(true)
            } else if (LegacyInput.isKeyDown(LegacyInput.KEY_LSHIFT) && value.focused) {
                value.setFocused(false)
                key.setFocused(true)
            }
        }
        if (key.focused) {
            key.textboxKeyTyped(typedChar, keyCode)
        } else if (value.focused) {
            value.textboxKeyTyped(typedChar, keyCode)
        }
        doneButton.enabled = key.text != "" && value.text != ""
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        for (field in listOf(key, value)) {
            field.setFocused(
                !field.focused && mouseX >= field.xPosition && mouseY >= field.yPosition &&
                    mouseX < field.xPosition + field.width && mouseY < field.yPosition + field.height,
            )
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button === doneButton) {
            saveCallback?.invoke()
            if (validator?.invoke() == false) return
            displayGuiScreen(parentScreen)
        } else if (button.id == 100) {
            displayGuiScreen(parentScreen)
        }
    }

    fun withSaveCallback(callback: () -> Unit): TextInputScreen {
        saveCallback = callback
        return this
    }

    fun withValidator(validator: () -> Boolean): TextInputScreen {
        this.validator = validator
        return this
    }
}
