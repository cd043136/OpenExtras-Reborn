package dev.cd.openextras_reborn.common.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents

/**
 * 1.8.9's `GuiButton`: the vanilla button look (26.3's button sprites), its text colours and its
 * hit test. OpenExtras's own buttons subclass it and draw themselves.
 */
open class LegacyButton(
    @JvmField var id: Int,
    @JvmField var xPosition: Int,
    @JvmField var yPosition: Int,
    @JvmField var width: Int,
    @JvmField var height: Int,
    @JvmField var displayString: String,
) {
    constructor(id: Int, x: Int, y: Int, text: String) : this(id, x, y, 200, 20, text)

    @JvmField var enabled = true
    @JvmField var visible = true
    @JvmField var hovered = false
    @JvmField var packedFGColour = 0

    /** 0 disabled, 1 normal, 2 hovered. */
    protected open fun getHoverState(mouseOver: Boolean): Int = when {
        !enabled -> 0
        mouseOver -> 2
        else -> 1
    }

    open fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        val sprite = when (getHoverState(hovered)) {
            0 -> SPRITE_DISABLED
            2 -> SPRITE_HIGHLIGHTED
            else -> SPRITE
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, xPosition, yPosition, width, height)
        mouseDragged(g, mouseX, mouseY)
        LegacyGui.drawCenteredString(g, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, textColor())
    }

    /** The label colour 1.8.9's buttons used. */
    protected fun textColor(): Int = when {
        packedFGColour != 0 -> packedFGColour
        !enabled -> 10526880
        hovered -> 16777120
        else -> 14737632
    }

    /** Called while drawing, as 1.8.9 did (sliders follow the mouse here). */
    protected open fun mouseDragged(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {}

    open fun mouseReleased(mouseX: Int, mouseY: Int) {}

    open fun mousePressed(mouseX: Int, mouseY: Int): Boolean =
        enabled && visible && mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height

    fun isMouseOver(): Boolean = hovered

    open fun playPressSound() {
        LegacyGui.mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
    }

    companion object {
        private val SPRITE = Identifier.withDefaultNamespace("widget/button")
        private val SPRITE_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled")
        private val SPRITE_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted")
    }
}
