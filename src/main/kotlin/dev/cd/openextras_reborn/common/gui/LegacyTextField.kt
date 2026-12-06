package dev.cd.openextras_reborn.common.gui

import dev.cd.openextras_reborn.common.gui.LegacyGui.FONT_HEIGHT
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.util.Mth
import net.minecraft.util.StringUtil
import kotlin.math.abs

/**
 * 1.8.9's `GuiTextField`: editing keys, word jumps, selection, clipboard and its look. OpenExtras's
 * own fields subclass it and change the drawing.
 */
open class LegacyTextField(
    @JvmField val id: Int,
    @JvmField var xPosition: Int,
    @JvmField var yPosition: Int,
    @JvmField var width: Int,
    @JvmField var height: Int,
) {
    @JvmField var text: String = ""
    var maxStringLength = 32
        set(value) {
            field = value
            if (text.length > value) text = text.substring(0, value)
        }
    @JvmField var cursorCounter = 0
    @JvmField var enableBackgroundDrawing = true
    @JvmField var canLoseFocus = true
    /** 26.3 only sends typed characters while text input is on, so focus turns it on and off. */
    var focused = false
        @JvmName("setFocusedState")
        set(value) {
            if (field == value) return
            field = value
            Minecraft.getInstance().textInputManager().onTextInputFocusChange(this, value)
        }
    @JvmField var enabled = true
    @JvmField var lineScrollOffset = 0
    @JvmField var cursorPosition = 0
    @JvmField var selectionEnd = 0
    @JvmField var enabledColor = 14737632
    @JvmField var disabledColor = 7368816
    @JvmField var visible = true
    var validator: (String) -> Boolean = { true }
    var responder: ((Int, String) -> Unit)? = null

    fun updateCursorCounter() {
        cursorCounter++
    }

    fun setText(value: String) {
        if (!validator(value)) return
        text = if (value.length > maxStringLength) value.substring(0, maxStringLength) else value
        setCursorPositionEnd()
    }

    val selectedText: String
        get() = text.substring(minOf(cursorPosition, selectionEnd), maxOf(cursorPosition, selectionEnd))

    fun writeText(input: String) {
        var result = ""
        val filtered = StringUtil.filterText(input)
        val start = minOf(cursorPosition, selectionEnd)
        val end = maxOf(cursorPosition, selectionEnd)
        val room = maxStringLength - text.length - (start - end)
        if (text.isNotEmpty()) result += text.substring(0, start)
        val written: Int
        if (room < filtered.length) {
            result += filtered.substring(0, room)
            written = room
        } else {
            result += filtered
            written = filtered.length
        }
        if (text.isNotEmpty() && end < text.length) result += text.substring(end)
        if (!validator(result)) return
        text = result
        moveCursorBy(start - selectionEnd + written)
        responder?.invoke(id, text)
    }

    fun deleteWords(n: Int) {
        if (text.isEmpty()) return
        if (selectionEnd != cursorPosition) writeText("") else deleteFromCursor(getNthWordFromCursor(n) - cursorPosition)
    }

    fun deleteFromCursor(n: Int) {
        if (text.isEmpty()) return
        if (selectionEnd != cursorPosition) {
            writeText("")
            return
        }
        val backwards = n < 0
        val start = if (backwards) cursorPosition + n else cursorPosition
        val end = if (backwards) cursorPosition else cursorPosition + n
        var result = ""
        if (start >= 0) result = text.substring(0, start)
        if (end < text.length) result += text.substring(end)
        if (!validator(result)) return
        text = result
        if (backwards) moveCursorBy(n)
        responder?.invoke(id, text)
    }

    fun getNthWordFromCursor(n: Int): Int = getNthWordFromPos(n, cursorPosition)

    fun getNthWordFromPos(n: Int, pos: Int): Int = getNthWordFromPosWS(n, pos, true)

    fun getNthWordFromPosWS(n: Int, pos: Int, skipWhitespace: Boolean): Int {
        var i = pos
        val backwards = n < 0
        repeat(abs(n)) {
            if (!backwards) {
                val length = text.length
                i = text.indexOf(' ', i)
                if (i == -1) {
                    i = length
                } else {
                    while (skipWhitespace && i < length && text[i] == ' ') i++
                }
            } else {
                while (skipWhitespace && i > 0 && text[i - 1] == ' ') i--
                while (i > 0 && text[i - 1] != ' ') i--
            }
        }
        return i
    }

    fun moveCursorBy(n: Int) = setCursorPosition(selectionEnd + n)

    fun setCursorPosition(position: Int) {
        cursorPosition = Mth.clamp(position, 0, text.length)
        setSelectionPos(cursorPosition)
    }

    fun setCursorPositionZero() = setCursorPosition(0)

    fun setCursorPositionEnd() = setCursorPosition(text.length)

    open fun textboxKeyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (!focused) return false
        when {
            LegacyInput.isKeyComboCtrlA(keyCode) -> {
                setCursorPositionEnd()
                setSelectionPos(0)
                return true
            }
            LegacyInput.isKeyComboCtrlC(keyCode) -> {
                LegacyInput.clipboard = selectedText
                return true
            }
            LegacyInput.isKeyComboCtrlV(keyCode) -> {
                if (enabled) writeText(LegacyInput.clipboard)
                return true
            }
            LegacyInput.isKeyComboCtrlX(keyCode) -> {
                LegacyInput.clipboard = selectedText
                if (enabled) writeText("")
                return true
            }
        }
        val ctrl = LegacyInput.isCtrlKeyDown()
        val shift = LegacyInput.isShiftKeyDown()
        when (keyCode) {
            LegacyInput.KEY_BACK -> {
                if (enabled) if (ctrl) deleteWords(-1) else deleteFromCursor(-1)
                return true
            }
            LegacyInput.KEY_HOME -> {
                if (shift) setSelectionPos(0) else setCursorPositionZero()
                return true
            }
            LegacyInput.KEY_LEFT -> {
                when {
                    shift && ctrl -> setSelectionPos(getNthWordFromPos(-1, selectionEnd))
                    shift -> setSelectionPos(selectionEnd - 1)
                    ctrl -> setCursorPosition(getNthWordFromCursor(-1))
                    else -> moveCursorBy(-1)
                }
                return true
            }
            LegacyInput.KEY_RIGHT -> {
                when {
                    shift && ctrl -> setSelectionPos(getNthWordFromPos(1, selectionEnd))
                    shift -> setSelectionPos(selectionEnd + 1)
                    ctrl -> setCursorPosition(getNthWordFromCursor(1))
                    else -> moveCursorBy(1)
                }
                return true
            }
            LegacyInput.KEY_END -> {
                if (shift) setSelectionPos(text.length) else setCursorPositionEnd()
                return true
            }
            LegacyInput.KEY_DELETE -> {
                if (enabled) if (ctrl) deleteWords(1) else deleteFromCursor(1)
                return true
            }
        }
        if (typedChar != 0.toChar() && StringUtil.isAllowedChatCharacter(typedChar.code)) {
            if (enabled) writeText(typedChar.toString())
            return true
        }
        return false
    }

    /** [mouseX]/[mouseY] in the field's own coordinates. */
    open fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val inside = mouseX >= xPosition && mouseX < xPosition + width && mouseY >= yPosition && mouseY < yPosition + height
        if (canLoseFocus) setFocused(inside)
        if (focused && inside && mouseButton == 0) {
            var x = mouseX - xPosition
            if (enableBackgroundDrawing) x -= 4
            val visibleText = LegacyGui.trimStringToWidth(text.substring(lineScrollOffset), getWidth())
            setCursorPosition(LegacyGui.trimStringToWidth(visibleText, x).length + lineScrollOffset)
        }
    }

    open fun drawTextBox(g: GuiGraphicsExtractor) {
        if (!visible) return
        if (enableBackgroundDrawing) {
            LegacyGui.drawRect(g, xPosition - 1, yPosition - 1, xPosition + width + 1, yPosition + height + 1, -6250336)
            LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, -16777216)
        }
        val color = if (enabled) enabledColor else disabledColor
        val cursor = cursorPosition - lineScrollOffset
        var selection = selectionEnd - lineScrollOffset
        val visibleText = LegacyGui.trimStringToWidth(text.substring(lineScrollOffset), getWidth())
        val cursorInView = cursor >= 0 && cursor <= visibleText.length
        val blink = focused && cursorCounter / 6 % 2 == 0 && cursorInView
        val x = if (enableBackgroundDrawing) xPosition + 4 else xPosition
        val y = if (enableBackgroundDrawing) yPosition + (height - 8) / 2 else yPosition
        var end = x
        if (selection > visibleText.length) selection = visibleText.length
        if (visibleText.isNotEmpty()) {
            val before = if (cursorInView) visibleText.substring(0, cursor) else visibleText
            end = LegacyGui.drawString(g, before, x, y, color)
        }
        val insideText = cursorPosition < text.length || text.length >= maxStringLength
        var cursorX = end
        if (!cursorInView) {
            cursorX = if (cursor > 0) x + width else x
        } else if (insideText) {
            cursorX = end - 1
            end--
        }
        if (visibleText.isNotEmpty() && cursorInView && cursor < visibleText.length) {
            LegacyGui.drawString(g, visibleText.substring(cursor), end, y, color)
        }
        if (blink) {
            if (insideText) {
                LegacyGui.drawRect(g, cursorX, y - 1, cursorX + 1, y + 1 + FONT_HEIGHT, -3092272)
            } else {
                LegacyGui.drawString(g, "_", cursorX, y, color)
            }
        }
        if (selection != cursor) {
            val selectionX = x + LegacyGui.font.width(visibleText.substring(0, selection))
            drawSelectionBox(g, cursorX, y - 1, selectionX - 1, y + 1 + FONT_HEIGHT)
        }
    }

    /**
     * The text part of OpenExtras's flat fields ([shown] may carry a prefix; [scroll] is the
     * offset they drew from). The part before the cursor is drawn only when the field has text,
     * in [firstColor]; with no text, [emptyPrompt] shows when the cursor blinks off.
     */
    protected fun drawFlatText(
        g: GuiGraphicsExtractor, shown: String, scroll: Int, color: Int, firstColor: Int, emptyPrompt: String,
    ) {
        val empty = text.isEmpty()
        val cursor = cursorPosition - scroll
        var selection = selectionEnd - scroll
        val visibleText = LegacyGui.trimStringToWidth(shown.substring(scroll), getWidth())
        val cursorInView = cursor >= 0 && cursor <= visibleText.length
        val blink = focused && cursorCounter / 6 % 2 == 0 && cursorInView
        val x = if (enableBackgroundDrawing) xPosition + 4 else xPosition
        val y = if (enableBackgroundDrawing) yPosition + (height - 12) / 2 else yPosition
        var end = x
        if (selection > visibleText.length) selection = visibleText.length
        if (visibleText.isNotEmpty() && !empty) {
            val before = if (cursorInView) visibleText.substring(0, cursor) else visibleText
            end = LegacyGui.drawString(g, before, x, y, firstColor)
        }
        val insideText = cursorPosition < shown.length || shown.length >= maxStringLength
        var cursorX = end
        if (!cursorInView) {
            cursorX = if (cursor > 0) x + width else x
        } else if (insideText) {
            cursorX = end - 1
            end--
        }
        if (visibleText.isNotEmpty() && cursorInView && cursor < visibleText.length) {
            LegacyGui.drawString(g, visibleText.substring(cursor), end, y, color)
        }
        if (blink) {
            if (insideText) {
                LegacyGui.drawRect(g, cursorX, y - 1, cursorX + 1, y + 1 + FONT_HEIGHT, -3092272)
            } else {
                LegacyGui.drawString(g, "_", cursorX, y, color)
            }
        } else if (empty) {
            LegacyGui.drawString(g, emptyPrompt, cursorX, y, color)
        }
        if (selection != cursor) {
            val selectionX = x + LegacyGui.font.width(visibleText.substring(0, selection))
            drawSelectionBox(g, cursorX, y - 1, selectionX - 1, y + 1 + FONT_HEIGHT)
        }
    }

    /** 1.8.9's inverted blue selection (`drawCursorVertical`). */
    protected fun drawSelectionBox(g: GuiGraphicsExtractor, x0: Int, y0: Int, x1: Int, y1: Int) {
        var left = minOf(x0, x1)
        var right = maxOf(x0, x1)
        val top = minOf(y0, y1)
        val bottom = maxOf(y0, y1)
        if (left > xPosition + width) left = xPosition + width
        if (right > xPosition + width) right = xPosition + width
        g.fill(RenderPipelines.GUI_INVERT, left, top, right, bottom, -1)
        g.fill(RenderPipelines.GUI_TEXT_HIGHLIGHT, left, top, right, bottom, -16776961)
    }

    open fun setFocused(value: Boolean) {
        if (value && !focused) cursorCounter = 0
        focused = value
    }

    fun getWidth(): Int = if (enableBackgroundDrawing) width - 8 else width

    fun setSelectionPos(position: Int) {
        val length = text.length
        val pos = position.coerceIn(0, length)
        selectionEnd = pos
        if (lineScrollOffset > length) lineScrollOffset = length
        val w = getWidth()
        val visible = LegacyGui.trimStringToWidth(text.substring(lineScrollOffset), w)
        val visibleEnd = visible.length + lineScrollOffset
        if (pos == lineScrollOffset) {
            lineScrollOffset -= LegacyGui.trimStringToWidth(text, w, true).length
        }
        if (pos > visibleEnd) {
            lineScrollOffset += pos - visibleEnd
        } else if (pos <= lineScrollOffset) {
            lineScrollOffset -= lineScrollOffset - pos
        }
        lineScrollOffset = Mth.clamp(lineScrollOffset, 0, length)
    }
}
