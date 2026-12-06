package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * The scrolling area behind the settings list: background, scrollbar, drag and wheel scrolling.
 * The settings (or a list editor's rows) are drawn by the screen from [scrollDistance].
 *
 * Works in GUI-scale-2 coordinates. Ported from OpenExtras
 * config.gui.settings.SettingsListPanel (a copy of Forge's `GuiScrollingList`) and its copy for the
 * cosmetics screen, config.gui.cosmetics.CosmeticListPanel.
 */
class SettingsListPanel(
    private val listWidth: Int,
    private val top: Int,
    private val bottom: Int,
    private val left: Int,
    private val slotHeight: Int,
    /** Rows of [slotHeight] the content is high. */
    var size: Int,
    val category: SettingsCategory? = null,
    /** When the screen this panel is on was opened (for the fade-in). */
    private val openTime: () -> Long = { OerConfig.settingsScreen.openTime },
    /** Whether a slider on that screen is being dragged (the list doesn't scroll meanwhile). */
    private val sliderDragging: () -> Boolean = { OerConfig.settingsScreen.sliderDragging },
) {
    /** The settings list of [category]. */
    constructor(listWidth: Int, top: Int, bottom: Int, left: Int, slotHeight: Int, category: SettingsCategory) :
        this(listWidth, top, bottom, left, slotHeight, rowsOf(category), category)

    var scrollDistance = 0f
    private var initialMouseClickY = -2.0f
    private var scrollFactor = 0f
    private val right = listWidth + left
    private var pendingWheel = 0

    private val contentHeight: Int get() = size * slotHeight

    /** A wheel turn, kept until the next frame (1.8.9 read the wheel while drawing the list). */
    fun mouseWheel(dWheel: Int) {
        pendingWheel += dWheel
    }

    private fun applyScrollLimits() {
        var max = contentHeight - (bottom - top - 4)
        if (max < 0) max /= 2
        if (scrollDistance < 0.0f) scrollDistance = 0.0f
        if (scrollDistance > max) scrollDistance = max.toFloat()
    }

    fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val hovering = mouseX >= left && mouseX <= left + listWidth && mouseY >= top && mouseY <= bottom
        val scrollBarRight = left + listWidth
        val scrollBarLeft = scrollBarRight - 6
        val viewHeight = bottom - top
        val border = 4

        if (LegacyInput.isMouseButtonDown(0)) {
            if (!sliderDragging()) {
                if (initialMouseClickY == -1.0f) {
                    if (hovering) {
                        if (mouseX in scrollBarLeft..scrollBarRight) {
                            scrollFactor = -1.0f
                            val scrollHeight = (contentHeight - viewHeight - border).coerceAtLeast(1)
                            var barHeight = viewHeight * viewHeight / contentHeight
                            if (barHeight < 32) barHeight = 32
                            if (barHeight > viewHeight - border * 2) barHeight = viewHeight - border * 2
                            scrollFactor /= (viewHeight - barHeight).toFloat() / scrollHeight
                        } else {
                            scrollFactor = 1.0f
                        }
                        initialMouseClickY = mouseY.toFloat()
                    } else {
                        initialMouseClickY = -2.0f
                    }
                } else if (initialMouseClickY >= 0.0f) {
                    scrollDistance -= (mouseY - initialMouseClickY) * scrollFactor
                    initialMouseClickY = mouseY.toFloat()
                }
            }
            pendingWheel = 0
        } else {
            if (hovering && pendingWheel != 0) {
                val scroll = if (pendingWheel > 0) -3 else 3
                scrollDistance += (scroll * slotHeight / 2).toFloat()
            }
            pendingWheel = 0
            initialMouseClickY = -1.0f
        }
        applyScrollLimits()

        // 1.8.9 scissored to the panel in framebuffer pixels (panel coordinates times 2)
        g.enableScissor(left, top, left + listWidth, bottom)
        if (LegacyGui.mc.level != null) {
            if (RenderUtils.animateNextGuiOpen) {
                val elapsed = System.currentTimeMillis() - openTime()
                var fade = 0.5f
                if (elapsed <= 800) {
                    fade = (elapsed - 400L).toFloat() / 800
                } else {
                    RenderUtils.animateNextGuiOpen = false
                }
                val alpha = (255.0f * fade).toInt()
                LegacyGui.drawGradientRect(g, left, top, right, bottom, Color(16, 16, 16, 33 + alpha).rgb, Color(16, 16, 16, 65 + alpha).rgb)
            } else {
                LegacyGui.drawGradientRect(g, left, top, right, bottom, -1609560048, -1072689136)
            }
        } else {
            LegacyGui.drawModalRectWithCustomSizedTexture(
                g, Screen.MENU_BACKGROUND, left, top, left.toFloat(), (top + scrollDistance.toInt()).toFloat(),
                right - left, bottom - top, 32, 32, Color(32, 32, 32, 127).rgb,
            )
        }

        val extra = contentHeight - viewHeight - border
        if (extra > 0) {
            var barHeight = viewHeight * viewHeight / contentHeight
            if (barHeight < 32) barHeight = 32
            if (barHeight > viewHeight - border * 2) barHeight = viewHeight - border * 2
            var barTop = scrollDistance.toInt() * (viewHeight - barHeight) / extra + top
            if (barTop < top) barTop = top
            g.fill(scrollBarLeft, top, scrollBarRight, bottom, Color(0, 0, 0, 255).rgb)
            g.fill(scrollBarLeft, barTop, scrollBarRight, barTop + barHeight, Color(128, 128, 128, 255).rgb)
            g.fill(scrollBarLeft, barTop, scrollBarRight - 1, barTop + barHeight - 1, Color(192, 192, 192, 255).rgb)
        }
        g.disableScissor()
    }

    private companion object {
        /** An estimate from the number of headings, settings and description lines. */
        fun rowsOf(category: SettingsCategory): Int {
            var rows = 0.0
            for (subcategory in category.subcategories) {
                rows += 2.15
                for (entry in subcategory.entries) {
                    rows += 3.24
                    if (entry.description.contains("\n")) rows += entry.description.split("\n").size * 0.63
                }
            }
            return rows.toInt() + 5
        }
    }
}
