package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.SliderButton
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents
import java.awt.Color

/**
 * Picks a colour setting from the colour wheel, a hex box and an alpha slider; reopens the
 * settings screen when closed. Subclasses keep the colour elsewhere ([getColor]/[setColor]).
 *
 * Ported from OpenExtras config.gui.settings.ColorPickerScreen.
 */
open class ColorPickerScreen(private val entry: SettingEntry?) : LegacyScreen() {
    private val wheel = GeneratedTextures.chromaWheelPixels()
    private var color = 0
    private var alpha = 0
    private var wheelX = 0
    private var wheelY = 0
    protected lateinit var hexField: SettingsSearchField
    protected lateinit var alphaSlider: SliderButton

    open fun getColor(): Int = try {
        entry!!.field.getInt(null)
    } catch (_: Exception) {
        Color.YELLOW.rgb
    }

    open fun setColor(value: Int) {
        runCatching { entry!!.field.setInt(null, value) }
    }

    override fun initGui() {
        hexField = SettingsSearchField(1, width / 2 - 50, (0.875 * height).toInt())
        hexField.maxStringLength = 7
        hexField.setFocused(true)
        color = getColor()
        alpha = ColorUtils.getAlpha(color)
        alphaSlider = SliderButton((width / 2 - 40).toDouble(), ((0.875 * height).toInt() - 20).toDouble(), 80, 15, alpha.toFloat(), 0.0f, 255.0f, 1.0f) { position ->
            alpha = (position * 255.0f).toInt()
            color = ColorUtils.withAlpha(color, alpha)
            setColor(color)
            updateHexField(color)
        }.withPrefix("Alpha: ")
        buttonList.add(alphaSlider)
        updateHexField(color)
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 128).rgb, Color(0, 0, 0, 192).rgb)
        val w = wheel.width
        val h = wheel.height
        wheelX = width / 2 - w / 2
        wheelY = (height / 2.0 - h / 2.0).toInt()
        LegacyGui.drawModalRectWithCustomSizedTexture(g, GeneratedTextures.chromaWheel(), wheelX, wheelY, 0f, 0f, w, h, w, h)
        hexField.placeholderColor = getColor()
        hexField.drawTextBox(g)
        if (LegacyInput.isMouseButtonDown(0)) pickAt(mouseX - wheelX, mouseY - wheelY)
        super.drawScreen(g, mouseX, mouseY, partialTicks)
    }

    private fun pickAt(x: Int, y: Int): Boolean {
        if (x <= 0 || x >= wheel.width || y <= 0 || y >= wheel.height) return false
        color = ColorUtils.withAlpha(wheel.get(x, y), alpha)
        setColor(color)
        updateHexField(color)
        return true
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (pickAt(mouseX - wheelX, mouseY - wheelY)) {
            mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.25f))
        }
        hexField.mouseClicked(mouseX, mouseY, mouseButton)
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    private fun updateHexField(value: Int) {
        hexField.setText(String.format("#%02x%02x%02x", ColorUtils.getRed(value), ColorUtils.getGreen(value), ColorUtils.getBlue(value)))
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        super.keyTyped(typedChar, keyCode)
        if (!hexField.focused) return
        hexField.textboxKeyTyped(typedChar, keyCode)
        var text = hexField.text
        if (text.startsWith("#")) text = text.substring(1)
        if (text.length != 6) return
        try {
            val parsed = ColorUtils.withAlpha(text.toInt(16), alpha)
            setColor(parsed)
            color = parsed
        } catch (_: NumberFormatException) {
        }
    }

    override fun updateScreen() {
        hexField.updateCursorCounter()
    }

    override fun onGuiClosed() {
        ConfigManager.save()
        DelayedTask({ mc.gui.setScreen(OerConfig.settingsScreen) }, 1)
    }
}
