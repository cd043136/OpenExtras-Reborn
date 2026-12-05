package dev.cd.openextras_reborn.config.gui

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.Mth
import java.awt.Color
import java.math.BigDecimal
import java.math.RoundingMode

/** Told about a [SliderButton]'s changes. Ported from OpenExtras config.gui.SliderListener. */
fun interface SliderListener {
    /** [position] is the slider's 0-1 position. */
    fun onValueChanged(position: Float)

    fun onValueSet(value: Int) {}
}

/**
 * A flat cyan slider whose fill gets stronger towards the right, with a grey knob.
 * Ported from OpenExtras config.gui.SliderButton.
 */
open class SliderButton(
    x: Double, y: Double, width: Int, height: Int, value: Float,
    var min: Float, var max: Float, private val step: Float, private val listener: SliderListener,
) : LegacyButton(0, x.toInt(), y.toInt(), "") {
    private var sliderPosition = value / (max - min)
    private var dragging = false
    private var prefix: String? = null

    init {
        this.width = width
        this.height = height
        displayString = roundTwoDecimals(toValue(sliderPosition)).toString()
    }

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        var alpha = (sliderPosition * 127.0f).toInt() + 35
        if (hovered) alpha += 35
        alpha = minOf(alpha, 255)
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, Color(8, 244, 252, alpha).rgb)
        mouseDragged(g, mouseX, mouseY)
        LegacyGui.drawCenteredString(g, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, textColor())
    }

    override fun getHoverState(mouseOver: Boolean): Int = 0

    override fun mouseDragged(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        if (dragging) {
            sliderPosition = Mth.clamp((mouseX - (xPosition + 4)).toFloat() / (width - 8), 0.0f, 1.0f)
            notifyListener()
        }
        val knobX = xPosition + (sliderPosition * (width - 8)).toInt()
        LegacyGui.drawRect(g, knobX + 1, yPosition, knobX + 7, yPosition + height, Color.GRAY.rgb)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        if (!super.mousePressed(mouseX, mouseY)) return false
        sliderPosition = Mth.clamp((mouseX - (xPosition + 4)).toFloat() / (width - 8), 0.0f, 1.0f)
        notifyListener()
        dragging = true
        return true
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int) {
        dragging = false
    }

    private fun roundTwoDecimals(value: Float): Float =
        BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP).toFloat()

    fun toValue(position: Float): Float = Utils.lerpAndSnap(position, min, max, step)

    val intValue: Int get() = roundTwoDecimals(toValue(sliderPosition)).toInt()

    fun notifyListener() {
        listener.onValueChanged(sliderPosition)
        listener.onValueSet(intValue)
        displayString = (prefix ?: "") + roundTwoDecimals(toValue(sliderPosition)).toInt()
    }

    fun withPrefix(prefix: String): SliderButton {
        this.prefix = prefix
        displayString = prefix + roundTwoDecimals(toValue(sliderPosition)).toInt()
        return this
    }
}
