package dev.cd.openextras_reborn.screens.guieditor

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * A HUD element in the editor: its preview at its place and size, under a light box (cyan while
 * hovered). Ported from OpenExtras screens.guieditor.HudElementButton.
 */
class HudElementButton(val element: HudElement) : LegacyButton(
    element.id + 100,
    (element.xRatio * LegacyGui.mc.window.guiScaledWidth).toInt(),
    (element.yRatio * LegacyGui.mc.window.guiScaledHeight).toInt(),
    element.scaledWidth,
    element.scaledHeight,
    element.name,
) {
    val label: String = element.name

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(xPosition.toFloat(), yPosition.toFloat())
        val color = if (hovered) Color(10, 250, 250, 100).rgb else Color(255, 255, 255, 40).rgb
        pose.scale(element.scale, element.scale)
        HudManager.drawTo(g) { element.renderPreview() }
        pose.scale(1.0f / element.scale, 1.0f / element.scale)
        LegacyGui.drawRect(g, 0, 0, width, height, color)
        pose.popMatrix()
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean = enabled && visible && hovered
}

/**
 * The HUD editor: every enabled element as a box to drag. Click one to select it, then scroll or
 * press +/- to resize it; Ctrl+click opens its text style and alignment; Shift shows names.
 * Escape saves and returns to the settings screen.
 *
 * Ported from OpenExtras screens.guieditor.GuiEditorScreen.
 */
class GuiEditorScreen : LegacyScreen() {
    private var dragOffsetX = 0
    private var dragOffsetY = 0
    private var draggedButton: LegacyButton? = null
    private var selected: LegacyButton? = null
    private var elements: Set<HudElement> = HudManager.elements

    override fun initGui() {
        elements = HudManager.elements
        for (element in HudManager.elements) if (element.isEnabled()) buttonList.add(HudElementButton(element))
        for (button in buttonList) {
            if (button.displayString.contains("-")) {
                button.packedFGColour = 0xFF5555
            } else if (button.displayString.contains("+")) {
                button.packedFGColour = 0x55FF55
            }
        }
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val scale = 2.0f / LegacyGui.scaleFactor
        val pose = g.pose()
        if (!OerConfig.guiDisplay) {
            pose.pushMatrix()
            pose.translate(width / 2.0f, height / 2.0f)
            pose.scale(scale * 4.0f, scale * 4.0f)
            LegacyGui.drawCenteredString(g, "§aGui Display §csetting disabled!", 0, 0, 3468261)
            pose.popMatrix()
            return
        }
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 48).rgb, Color(0, 0, 0, 96).rgb)
        super.drawScreen(g, mouseX, mouseY, partialTicks)
        if (LegacyInput.isShiftKeyDown()) {
            for (button in buttonList) {
                if (button.isMouseOver() && button is HudElementButton) {
                    LegacyGui.drawHoveringText(g, listOf(button.label), mouseX, mouseY)
                }
            }
        }
        pose.pushMatrix()
        pose.translate(width / 2.0f, height / 2.0f)
        pose.scale(scale, scale)
        val top = (50.0f / scale).toInt()
        LegacyGui.drawCenteredString(g, "GUI Scale: Click an Element And Use mouse scroll", 0, top, 3468261)
        LegacyGui.drawCenteredString(g, "Or, use + or -", 0, top + 15, 3468261)
        LegacyGui.drawCenteredString(g, "Control click an element to show extra options.", 0, top + 30, 3468261)
        LegacyGui.drawCenteredString(g, "Hold Shift to view element name.", 0, top + 45, 3468261)
        LegacyGui.drawCenteredString(g, "To Save and Exit, press ESC", 0, top + 60, 3468261)
        pose.popMatrix()
    }

    /** OpenExtras read the wheel while drawing, only while the left button was up. */
    override fun mouseWheel(mouseX: Int, mouseY: Int, dWheel: Int) {
        if (LegacyInput.isMouseButtonDown(0)) return
        draggedButton = null
        val button = selected ?: return
        val element = elements.firstOrNull { button.id == it.id + 100 } ?: return
        if (dWheel > 0) element.increaseScaleBy(0.05) else element.decreaseScaleBy(0.05)
        button.width = element.scaledWidth
        button.height = element.scaledHeight
    }

    override fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {
        if (LegacyInput.isCtrlKeyDown()) return
        val button = draggedButton as? HudElementButton ?: return
        button.xPosition = mouseX - dragOffsetX
        button.yPosition = mouseY - dragOffsetY
        if (button.xPosition < 0) {
            button.xPosition = 0
        } else if (button.xPosition + button.width > width) {
            button.xPosition = width - button.width
        }
        if (button.yPosition < 0) {
            button.yPosition = 0
        } else if (button.yPosition + button.height > height) {
            button.yPosition = height - button.height
        }
        val window = LegacyGui.mc.window
        for (element in elements) {
            if (button.id != element.id + 100) continue
            element.moveTo(button.xPosition.toFloat() / window.guiScaledWidth, button.yPosition.toFloat() / window.guiScaledHeight)
        }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val button = buttonList.firstOrNull {
            mouseX >= it.xPosition && mouseX <= it.xPosition + it.width && mouseY >= it.yPosition && mouseY <= it.yPosition + it.height
        } ?: return
        draggedButton = button
        selected = button
        if (LegacyInput.isCtrlKeyDown()) {
            val element = elements.firstOrNull { button.id == it.id + 100 && it.isMovable() } ?: return
            DelayedTask({ displayGuiScreen(GuiElementOptionsScreen(element, this)) }, 1)
            return
        }
        if (button.xPosition < 0 || button.xPosition > width || button.yPosition < 0 || button.yPosition > height) return
        dragOffsetX = mouseX - button.xPosition
        dragOffsetY = mouseY - button.yPosition
    }

    override fun isPauseScreen(): Boolean = false

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        super.mouseReleased(mouseX, mouseY, state)
        draggedButton = null
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            ConfigManager.save()
            DelayedTask({ displayGuiScreen(OerConfig.settingsScreen) }, 1)
        }
        val button = selected ?: return
        val grow = keyCode == KEY_ADD || keyCode == KEY_EQUALS
        if (!grow && keyCode != KEY_SUBTRACT && keyCode != KEY_MINUS) return
        val element = elements.firstOrNull { button.id == it.id + 100 } ?: return
        if (grow) element.increaseScale() else element.decreaseScale()
        button.width = element.scaledWidth
        button.height = element.scaledHeight
    }

    private companion object {
        const val KEY_MINUS = 12
        const val KEY_EQUALS = 13
        const val KEY_SUBTRACT = 74
        const val KEY_ADD = 78
    }
}
