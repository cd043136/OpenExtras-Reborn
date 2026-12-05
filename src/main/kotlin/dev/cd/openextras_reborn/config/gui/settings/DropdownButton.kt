package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import net.minecraft.client.gui.GuiGraphicsExtractor

/** Which side of a [DropdownButton] its options open on. Ported from OpenExtras config.gui.settings.DropdownSide. */
enum class DropdownSide { LEFT, RIGHT }

/**
 * A small "?" button that opens a list of options beside it (and reads "X" while open). While
 * open, any click over an option picks it, whether or not it also closes the list.
 *
 * Ported from OpenExtras config.gui.settings.DropdownButton.
 */
class DropdownButton(id: Int, x: Int, y: Int, width: Int, height: Int, private val options: List<String>) :
    LegacyButton(id, x, y, width, height, "?") {
    private var side = DropdownSide.RIGHT
    private var open = false
    private val optionsWidth = options.maxOfOrNull { LegacyGui.font.width(it) } ?: 0
    private var selectListener: ((index: Int, option: String) -> Unit)? = null

    fun withSide(side: DropdownSide): DropdownButton {
        this.side = side
        return this
    }

    fun withSelectListener(listener: (index: Int, option: String) -> Unit): DropdownButton {
        selectListener = listener
        return this
    }

    private val listHeight: Float get() = 10f * options.size + 6
    private val listTop: Float get() = maxOf(5.0f, yPosition + height / 2.0f - listHeight / 2.0f)
    private val listLeft: Int get() = if (side == DropdownSide.RIGHT) xPosition + width + 3 else xPosition - 8 - optionsWidth
    private val listRight: Int get() = if (side == DropdownSide.RIGHT) xPosition + width + optionsWidth + 8 else xPosition - 3

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val pressed = super.mousePressed(mouseX, mouseY)
        if (pressed) open = !open
        displayString = if (open) "X" else "?"
        if (open) {
            var picked = -1
            for (i in options.indices) if (isOverOption(mouseX, mouseY, i)) picked = i
            if (picked != -1) selectListener?.invoke(picked, options[picked])
        }
        return pressed
    }

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.drawButton(g, mouseX, mouseY)
        if (!open) return
        val top = listTop
        LegacyGui.drawRect(g, listLeft, top.toInt(), listRight, (top + listHeight).toInt(), 1621336995)
        val textX = if (side == DropdownSide.RIGHT) xPosition + width + 6 else xPosition - optionsWidth - 6
        for (i in options.indices) {
            val color = if (isOverOption(mouseX, mouseY, i)) 589028 else 3800072
            LegacyGui.drawString(g, options[i], textX.toFloat(), top + 4.0f + 10 * i, color)
        }
    }

    private fun isOverOption(mouseX: Int, mouseY: Int, index: Int): Boolean {
        if (mouseX <= listLeft || mouseX >= listRight) return false
        val top = listTop
        return mouseY > top + 3.0f + 10 * index && mouseY < top + 12.0f + 10 * index
    }
}
