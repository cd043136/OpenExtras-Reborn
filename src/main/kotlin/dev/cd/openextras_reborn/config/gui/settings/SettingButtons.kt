package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyGui.FONT_HEIGHT
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import java.awt.Color

/**
 * The settings screen's theme textures. They follow the Edit Menu Theme only when its slider is
 * dragged (as in OpenExtras, where they were static fields set once and on that slider).
 */
object SettingsTheme {
    private var loaded = false
    lateinit var toggledOff: Identifier
    lateinit var toggledOn: Identifier
    lateinit var edit: Identifier
    lateinit var slider: Identifier
    lateinit var filledStar: Identifier
    lateinit var unfilledStar: Identifier

    fun ensureLoaded() {
        if (!loaded) reload()
    }

    fun reload() {
        val theme = OerConfig.editMenuTheme
        toggledOff = GeneratedTextures.theme(theme, "toggledoff")
        toggledOn = GeneratedTextures.theme(theme, "toggledon")
        edit = GeneratedTextures.theme(theme, "editbutton")
        slider = GeneratedTextures.theme(theme, "slider")
        filledStar = GeneratedTextures.theme(theme, "filledstar")
        unfilledStar = GeneratedTextures.theme(theme, "unfilledstar")
        loaded = true
    }

    /** 1.8.9's `GlStateManager.color(1, 1, 1, 0.9F)` tint. */
    const val TINT_90 = 0xE6FFFFFF.toInt()
}

/** The settings screen drew its widgets at GUI scale 2 and scaled the mouse to match. */
private fun virtual(mouse: Int): Int = (mouse / SettingsScreen.scale).toInt()

/**
 * The tab and bottom-row buttons. [scale] is the transform of the screen they are on (the settings
 * and cosmetics screens each keep their own). Ported from OpenExtras
 * config.gui.settings.SettingsFlatButton (and its copy, config.gui.cosmetics.FlatButton).
 */
class SettingsFlatButton(
    id: Int, x: Int, y: Int, width: Int, height: Int, text: String,
    private val scale: () -> Float = { SettingsScreen.scale },
) : LegacyButton(id, x, y, width, height, text) {

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        val mx = (mouseX / scale()).toInt()
        val my = (mouseY / scale()).toInt()
        hovered = mx >= xPosition && my >= yPosition && mx < xPosition + width && my < yPosition + height
        if (hovered && enabled) {
            LegacyGui.drawGradientRect(g, xPosition, yPosition, xPosition + width, yPosition + height, HOVER_GRADIENT_TOP, HOVER_GRADIENT_BOTTOM)
        } else {
            LegacyGui.drawGradientRect(g, xPosition, yPosition, xPosition + width, yPosition + height, GRADIENT_TOP, GRADIENT_BOTTOM)
        }
        val color = when {
            packedFGColour != 0 -> packedFGColour
            !enabled -> Color(144, 173, 156).rgb
            hovered -> 16777120
            else -> Color(212, 255, 230).rgb
        }
        LegacyGui.drawCenteredString(g, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, color)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean =
        super.mousePressed((mouseX / scale()).toInt(), (mouseY / scale()).toInt())

    private companion object {
        val GRADIENT_TOP = Color(89, 125, 143, 205).rgb
        val GRADIENT_BOTTOM = Color(89, 125, 143, 95).rgb
        val HOVER_GRADIENT_TOP = Color(89, 125, 143, 255).rgb
        val HOVER_GRADIENT_BOTTOM = Color(89, 125, 143, 145).rgb
    }
}

/**
 * The switch, edit button or colour wheel next to a setting. It keeps its own position and size
 * fields, as in OpenExtras. Ported from OpenExtras config.gui.settings.SettingToggleButton.
 */
class SettingToggleButton(id: Int, @JvmField var x: Int, @JvmField var y: Int, buttonWidth: Int, buttonHeight: Int, private val entry: SettingEntry) :
    LegacyButton(id, x, y, buttonWidth, buttonHeight, "") {
    @JvmField var buttonWidth = buttonWidth
    @JvmField var buttonHeight = buttonHeight
    @JvmField var active = true
    @JvmField var shown = true
    @JvmField var textColor = 0

    init {
        if (entry.type == OptionType.COLOR) {
            this.buttonWidth = 48
            this.buttonHeight = 48
        }
    }

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!shown) return
        SettingsTheme.ensureLoaded()
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        hovered = mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
        val pose = g.pose()
        when (entry.type) {
            OptionType.SWITCH -> {
                val texture = if (entry.switchValue) SettingsTheme.toggledOn else SettingsTheme.toggledOff
                pose.pushMatrix()
                pose.translate(x.toFloat(), y.toFloat())
                pose.scale(0.25f, 0.25f)
                // 1.8.9 clamped the hover colour (171, 171, 171) to white at full alpha
                val tint = if (hovered) -1 else SettingsTheme.TINT_90
                if (hovered) {
                    pose.translate(-14.0f, -7.0f)
                    pose.scale(1.1f, 1.1f)
                }
                LegacyGui.drawTexturedModalRect(g, texture, 0, 0, 0, 0, 256, 145, tint)
                pose.popMatrix()
            }
            OptionType.BUTTON -> {
                pose.pushMatrix()
                pose.translate(x.toFloat(), (y - FONT_HEIGHT / 3.0).toFloat())
                pose.scale(0.25f, 0.25f)
                if (hovered) {
                    pose.translate(-16.0f, -9.0f)
                    pose.scale(1.12f, 1.12f)
                }
                LegacyGui.drawTexturedModalRect(g, SettingsTheme.edit, 0, 0, 0, 0, 256, 144, SettingsTheme.TINT_90)
                pose.popMatrix()
                val color = when {
                    textColor != 0 -> textColor
                    !active -> 10526880
                    hovered -> 16777120
                    else -> 14737632
                }
                LegacyGui.drawCenteredString(
                    g, entry.option.buttonText, x + buttonWidth / 2,
                    (y - FONT_HEIGHT / 3.0 + (buttonHeight - 10) / 2).toInt(), color,
                )
            }
            OptionType.COLOR -> {
                pose.pushMatrix()
                pose.translate(x.toFloat(), (y - FONT_HEIGHT).toFloat())
                pose.scale(0.125f, 0.125f)
                pose.translate(128.0f, 72.0f)
                if (hovered) {
                    pose.translate(-18.0f, -9.0f)
                    pose.scale(1.12f, 1.12f)
                }
                LegacyGui.drawTexturedModalRect(g, GeneratedTextures.chromaWheel(), 0, 0, 0, 0, 256, 256, SettingsTheme.TINT_90)
                pose.popMatrix()
            }
            OptionType.SLIDER -> {}
        }
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        return active && shown && mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
    }
}

/** A setting's value slider. Ported from OpenExtras config.gui.settings.SettingSliderButton. */
class SettingSliderButton(id: Int, x: Int, y: Int, width: Int, height: Int, private val entry: SettingEntry) :
    LegacyButton(id, x, y + 24, width, height, "") {
    private var sliderValue = entry.toSliderFraction(entry.intValue.toFloat())
    private var dragging = false
    private val suffix = " " + entry.option.suffix

    init {
        displayString = entry.fromSliderFraction(sliderValue).toInt().toString() + suffix
    }

    override fun getHoverState(mouseOver: Boolean): Int = 0

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        SettingsTheme.ensureLoaded()
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        hovered = mx >= xPosition && my >= yPosition && mx < xPosition + width && my < yPosition + height
        LegacyGui.drawTexturedModalRect(g, SettingsTheme.slider, xPosition, yPosition + 8, 0, 0, width / 2, height)
        LegacyGui.drawTexturedModalRect(g, SettingsTheme.slider, xPosition + width / 2, yPosition + 8, 200 - width / 2, 0, width / 2, height)
        mouseDragged(g, mx, my)
        val color = textColor()
        val names = entry.option.sliderNames
        val label = if (names.isNotEmpty()) names[entry.fromSliderFraction(sliderValue).toInt()] else displayString
        LegacyGui.drawCenteredString(g, label, xPosition + width / 2, yPosition + 8 + (height - 8) / 2, color)
    }

    override fun mouseDragged(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        if (dragging && LegacyInput.isMouseButtonDown(0)) {
            sliderValue = Mth.clamp((mouseX - (xPosition + 4)).toFloat() / (width - 8), 0.0f, 1.0f)
            val value = entry.fromSliderFraction(sliderValue)
            displayString = value.toInt().toString() + suffix
            sliderValue = entry.toSliderFraction(value)
            entry.saveIntValue()
            when (entry.name) {
                "Edit Menu Theme" -> SettingsTheme.reload()
                "Rarity Type" -> RenderUtils.reloadRarityTexture()
                "Bookmark Type" -> RenderUtils.reloadBookmarkTexture()
            }
        } else {
            OerConfig.settingsScreen.sliderDragging = false
            dragging = false
        }
        val knobX = xPosition + (sliderValue * (width - 8)).toInt()
        LegacyGui.drawRect(g, knobX + 1, yPosition + 8, knobX + 7, yPosition + 28, Color.GRAY.rgb)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        if (super.mousePressed(mx, my) && hovered) {
            sliderValue = Mth.clamp((mx - (xPosition + 4)).toFloat() / (width - 8), 0.0f, 1.0f)
            displayString = entry.fromSliderFraction(sliderValue).toInt().toString() + suffix
            dragging = true
            OerConfig.settingsScreen.sliderDragging = true
            return true
        }
        dragging = false
        return false
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int) {
        dragging = false
        OerConfig.settingsScreen.sliderDragging = false
    }
}

/** The favourite star in front of a setting. Ported from OpenExtras config.gui.settings.SettingFavoriteButton. */
class SettingFavoriteButton(id: Int, @JvmField var x: Int, @JvmField var y: Int, private val buttonWidth: Int, private val buttonHeight: Int, private val entry: SettingEntry) :
    LegacyButton(id, x, y, buttonWidth, buttonHeight, "") {
    @JvmField var active = true
    @JvmField var shown = true

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!shown) return
        SettingsTheme.ensureLoaded()
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        hovered = mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
        val texture = if (entry.favorite) SettingsTheme.filledStar else SettingsTheme.unfilledStar
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        if (hovered) {
            pose.translate((-buttonWidth / 8.0).toFloat(), (-buttonHeight / 8.0).toFloat())
            pose.scale(1.2f, 1.2f)
        }
        pose.scale(0.25f, 0.25f)
        LegacyGui.drawTexturedModalRect(g, texture, 0, 0, 0, 0, 64, 64, SettingsTheme.TINT_90)
        pose.popMatrix()
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        return active && shown && mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
    }
}
