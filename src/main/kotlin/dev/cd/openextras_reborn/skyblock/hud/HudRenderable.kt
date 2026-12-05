package dev.cd.openextras_reborn.skyblock.hud

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.minecraft.world.item.ItemStack
import java.awt.Color
import java.text.NumberFormat
import java.util.Locale
import java.util.regex.Pattern

/**
 * Drawing for HUD elements: text in the element's style and alignment, label/value rows (one per
 * 10 pixels, [currentRow] counting), items, and the number and time formats the HUDs share.
 * Draws through [HudManager.graphics], valid while HudManager renders.
 *
 * Ported from OpenExtras skyblock.hud.HudRenderable.
 */
abstract class HudRenderable {
    /** One of [TextStyle]. */
    var textStyle = TextStyle.DEFAULT

    /** One of [TextAlignment]. */
    var alignment = TextAlignment.LEFT
    /** Left edge as a fraction of the screen width. */
    var xRatio = 0f
        protected set

    /** Top edge as a fraction of the screen height. */
    var yRatio = 0f
        protected set
    var scale = 1f
    protected var measuredHeight = 0
    protected var measuredWidth = 0
    protected var currentRow = 0

    abstract fun getHeight(): Int

    abstract fun getWidth(): Int

    abstract fun isEnabled(): Boolean

    abstract fun render()

    abstract fun renderPreview()

    open fun isMovable() = true

    open fun shouldRenderHere() =
        isVisibleOnIsland(LocationTracker.currentIsland) && isVisibleInZone(LocationTracker.subLocation)

    open fun isVisibleOnIsland(island: SkyblockIsland) = true

    open fun isVisibleInZone(zone: String) = true

    /** [text] lined up in the element's width by its alignment. */
    fun drawString(text: String, x: Int, y: Int, color: Int) {
        when (alignment) {
            TextAlignment.LEFT -> drawStyledString(text, x, y, color)
            TextAlignment.RIGHT -> drawStyledString(text, x + getWidth() - textWidth(text), y, color)
            TextAlignment.CENTERED -> drawStyledString(text, x + getWidth() / 2 - textWidth(text) / 2, y, color)
        }
    }

    /** Default: shadow. Shadowed: a black outline of the uncoloured text. Chroma ignores [color]. */
    fun drawStyledString(text: String, x: Int, y: Int, color: Int) {
        when (textStyle) {
            TextStyle.SHADOWED -> {
                val plain = Utils.stripColorCodes(text)
                drawText(plain, x - 1, y, 0, false)
                drawText(plain, x + 1, y, 0, false)
                drawText(plain, x, y + 1, 0, false)
                drawText(plain, x, y - 1, 0, false)
                drawText(text, x, y, color, false)
            }
            TextStyle.NO_SHADOW -> drawText(text, x, y, color, false)
            TextStyle.CHROMA -> drawChromaString(text, x, y)
            else -> drawText(text, x, y, color, true)
        }
    }

    /** Lines 10 pixels apart, aligned as a block (by the widest line). */
    fun drawAlignedLines(x: Int, y: Int, color: Int, vararg texts: String) {
        val widest = texts.maxOfOrNull(::textWidth) ?: 0
        texts.forEachIndexed { i, text ->
            val lineX = when (alignment) {
                TextAlignment.RIGHT -> x + widest - textWidth(text)
                TextAlignment.CENTERED -> x + widest / 2 - textWidth(text) / 2
                else -> x
            }
            drawStyledString(text, lineX, y + i * 10, color)
        }
    }

    /** Each [TextLine], split at "\n", one row per part, aligned as a block. */
    fun drawTextLines(x: Int, y: Int, lines: List<TextLine>) {
        val widest = lines.flatMap { splitLines(it.text) }.maxOfOrNull(::textWidth) ?: 0
        var row = 0
        for (line in lines) {
            for (part in splitLines(line.text)) {
                val lineX = when (alignment) {
                    TextAlignment.RIGHT -> x + widest - textWidth(part)
                    TextAlignment.CENTERED -> x + widest / 2 - textWidth(part) / 2
                    else -> x
                }
                drawStyledString(part, lineX, y + row * 10, line.color)
                row++
            }
        }
    }

    fun drawTextBlock(x: Int, y: Int, block: TextBlock) = drawTextLines(x, y, block.lines)

    fun applyTransform() {
        HudManager.graphics.pose()
            .translate((xRatio * HudManager.screenWidth).toInt().toFloat(), (yRatio * HudManager.screenHeight).toInt().toFloat())
            .scale(scale, scale)
    }

    fun undoTransform() {
        HudManager.graphics.pose()
            .scale(1f / scale, 1f / scale)
            .translate(-(xRatio * HudManager.screenWidth).toInt().toFloat(), -(yRatio * HudManager.screenHeight).toInt().toFloat())
    }

    /**
     * Label on the left and value on the right of the element (left aligned), "label  value"
     * centred, or both pushed right with room for at least ",000" (right aligned).
     */
    fun drawRow(color: Int, label: String, value: String) {
        val y = currentRow * 10
        when (alignment) {
            TextAlignment.LEFT -> {
                drawStyledString(label, 0, y, color)
                drawStyledString(value, maxOf(textWidth(label) + 2, getWidth() - textWidth(value)), y, color)
            }
            TextAlignment.CENTERED -> {
                val row = "$label  $value"
                drawStyledString(row, getWidth() / 2 - textWidth(row) / 2, y, color)
            }
            else -> {
                val valueWidth = textWidth(value)
                drawStyledString(label, getWidth() - (maxOf(textWidth(",000"), valueWidth) + textWidth("$label  ")), y, color)
                drawStyledString(value, getWidth() - valueWidth, y, color)
            }
        }
        currentRow++
    }

    fun drawTwoColorRow(labelColor: Int, valueColor: Int, label: String, value: Int) =
        drawTwoColorRow(labelColor, valueColor, label, NUMBER_FORMAT.format(value.toLong()))

    fun drawTwoColorRow(labelColor: Int, valueColor: Int, label: String, value: String) {
        val y = currentRow * 10
        when (alignment) {
            TextAlignment.LEFT -> {
                drawStyledString(label, 0, y, labelColor)
                drawStyledString(value, getWidth() - textWidth(value), y, valueColor)
            }
            TextAlignment.CENTERED -> {
                val left = getWidth() / 2 - textWidth("$label  $value") / 2
                drawStyledString(label, left, y, labelColor)
                drawStyledString("  $value", left + textWidth(label), y, valueColor)
            }
            else -> {
                val valueWidth = textWidth(value)
                drawStyledString(label, getWidth() - (maxOf(textWidth(",000"), valueWidth) + textWidth("$label  ")), y, labelColor)
                drawStyledString(value, getWidth() - valueWidth, y, valueColor)
            }
        }
        currentRow++
    }

    fun drawRows(color: Int, vararg labels: String) {
        for (label in labels) drawRow(color, label, "")
    }

    fun drawCountRow(color: Int, label: String, count: Int) = drawRow(color, label, NUMBER_FORMAT.format(count.toLong()))

    fun drawStatLines(lines: Array<StatLine>, counts: IntArray) {
        for (line in lines) drawCountRow(line.color, line.label, counts[line.index])
    }

    fun drawStatLines(lines: Array<StatLine>, values: Array<String>) {
        for (line in lines) drawRow(line.color, line.label, values[line.index])
    }

    /** The item (with its glint) at the element's origin. */
    fun renderItemStack(stack: ItemStack) {
        HudManager.graphics.item(stack, 0, 0)
    }

    companion object {
        val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

        private fun textWidth(text: String) = HudManager.font.width(text)

        /** Java's String.split: trailing empty parts dropped. */
        private fun javaSplit(text: String, separator: String): List<String> =
            Pattern.compile(Pattern.quote(separator)).split(text).toList()

        private fun splitLines(text: String) = javaSplit(text, "\n")

        /** 1.8.9's FontRenderer drew a colour without alpha bits fully opaque. */
        private fun drawText(text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
            val argb = if (color and 0xFC000000.toInt() == 0) color or 0xFF000000.toInt() else color
            HudManager.graphics.text(HudManager.font, text, x, y, argb, shadow)
        }

        /** [length] widths of "m". */
        fun charWidthsOf(length: Int) = HudManager.font.width("m") * length

        fun lineHeightsOf(lines: Int) = 10 * lines

        /** Each character in a hue running along x and cycling every 2 seconds, with shadow. */
        fun drawChromaString(text: String, x: Int, y: Int) {
            var charX = x
            for (c in Utils.stripFormatting(text)) {
                val time = System.currentTimeMillis() - charX * 10L
                val color = Color.HSBtoRGB((time % 2000L) / 2000.0f, 0.8f, 0.8f)
                drawText(c.toString(), charX, y, color, true)
                charX += HudManager.font.width(c.toString())
            }
        }

        /** Time since [millis], or "Never!" for a negative time. */
        fun formatTimeSince(millis: Long): String =
            if (millis < 0L) "Never!" else formatDurationSeconds((System.currentTimeMillis() - millis) / 1000L)

        /** "45s", "3m7s", "2h5m", "1d4h". */
        fun formatDurationSeconds(seconds: Long): String = when {
            seconds / 60L == 0L -> "${seconds}s"
            seconds / 3600L == 0L -> "${seconds / 60L}m${seconds % 60L}s"
            seconds / 86400L == 0L -> "${seconds / 3600L}h${seconds % 3600L / 60L}m"
            else -> "${seconds / 86400L}d${seconds % 86400L / 3600L}h"
        }

        /** As [formatDurationSeconds], except a day or more reads "Never!" when [millis] is -1. */
        fun formatDuration(millis: Long, seconds: Long): String = when {
            seconds / 60L == 0L -> "${seconds}s"
            seconds / 3600L == 0L -> "${seconds / 60L}m${seconds % 60L}s"
            seconds / 86400L == 0L -> "${seconds / 3600L}h${seconds % 3600L / 60L}m"
            millis != -1L -> "${seconds / 86400L}d${seconds % 86400L / 3600L}h"
            else -> "Never!"
        }

        /** Over 2 billion: "2.5B"; over 2 million: "3.1M" (rounded down); else grouped digits. */
        fun formatCompact(value: Long): String = when {
            value / 1000000000L > 1L -> "${(value / 100000000L).toInt() / 10.0}B"
            value / 1000000L > 1L -> "${(value / 100000L).toInt() / 10.0}M"
            else -> NUMBER_FORMAT.format(value)
        }

        /** Over a billion: "1.5B"; over a million: "3.1M" (rounded down); else grouped. */
        fun formatCompact(value: Double): String = when {
            value / 1.0E9 > 1.0 -> "${(value / 1.0E8).toInt() / 10.0}B"
            value / 1000000.0 > 1.0 -> "${(value / 100000.0).toInt() / 10.0}M"
            else -> NUMBER_FORMAT.format(value)
        }

        /**
         * Time left on a [cooldownSeconds] cooldown last used at [lastUse]: red over half left, gold
         * over a quarter, aqua over 1/24, then green; "§aReady!" when over, "§cUnknown" if never used.
         */
        fun formatCooldown(lastUse: Long, cooldownSeconds: Long): String {
            val cooldown = cooldownSeconds * 1000L
            if (lastUse == -1L) return "§cUnknown"
            if (System.currentTimeMillis() - lastUse > cooldown) return "§aReady!"
            val left = lastUse + cooldown - System.currentTimeMillis()
            val color = when {
                left > cooldown / 2L -> "§c"
                left > cooldown / 4L -> "§6"
                left > cooldown / 24L -> "§b"
                else -> "§a"
            }
            return color + formatDuration(left, left / 1000L)
        }

        /** "Label`index`RRGGBB"; anything else is a red "N/A" row. */
        fun parseStatLine(text: String): StatLine {
            val parts = javaSplit(text, "`")
            return if (parts.size != 3) StatLine("N/A", 0, "FF0000") else StatLine(parts[0], parts[1].toInt(), parts[2])
        }

        fun parseStatLines(text: String): Array<StatLine> = splitLines(text).map(::parseStatLine).toTypedArray()

        fun parseStatLineArray(vararg texts: String): Array<StatLine> = texts.map(::parseStatLine).toTypedArray()
    }
}
