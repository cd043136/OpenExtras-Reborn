package dev.cd.openextras_reborn.common.util

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.network.chat.contents.PlainTextContents
import java.util.Optional

/**
 * Converts between 26.3's styled [Component] trees and the `§`-coded strings that OpenExtras's
 * 1.8.9 code works with, so its regexes and string checks can be kept as they are.
 *
 * - [formattedText] is 1.8.9's `IChatComponent.getFormattedText()`: for chat messages, titles and
 *   anything else OpenExtras read through that call.
 * - [unformattedText] is 1.8.9's `getUnformattedText()`.
 * - [legacyText] rebuilds the plain `§` string a component stands for, without the `§r` that
 *   `getFormattedText()` puts after every part. Use it where 1.8.9 handed OpenExtras raw strings:
 *   item names and lore, sidebar and tab-list lines, entity names.
 * - [fromLegacy] goes the other way, for the mod's own messages.
 *
 * Server text can also carry `§` codes inside its literal strings; both directions keep those
 * as they are, as 1.8.9 did.
 */
object TextCompat {
    const val SECTION = '§'
    private const val RESET = "§r"

    /** The 16 colour codes with their RGB values, in code order (`0`-`9`, `a`-`f`). */
    private val legacyColors: List<Pair<ChatFormatting, Int>> = ChatFormatting.entries
        .mapNotNull { format -> TextColor.fromLegacyFormat(format)?.let { format to it.value } }

    private val colorByValue: Map<Int, ChatFormatting> = legacyColors.associate { (format, rgb) -> rgb to format }

    /**
     * 1.8.9 `IChatComponent.getFormattedText()`: every part of the tree, depth first, as its
     * inherited formatting codes, then its text, then `§r`.
     */
    @JvmStatic
    fun formattedText(component: Component?): String {
        component ?: return ""
        val sb = StringBuilder()
        appendFormatted(component, Style.EMPTY, sb)
        return sb.toString()
    }

    private fun appendFormatted(component: Component, parent: Style, sb: StringBuilder) {
        val style = component.style.applyTo(parent)
        val contents = component.contents
        if (contents is PlainTextContents) {
            sb.append(formattingCode(style)).append(contents.text()).append(RESET)
        } else {
            // Translations and other contents: 1.8.9 listed their resolved parts in place of the
            // component itself.
            contents.visit(FormattedText.StyledContentConsumer<Unit> { partStyle, text ->
                sb.append(formattingCode(partStyle)).append(text).append(RESET)
                Optional.empty()
            }, style)
        }
        for (sibling in component.siblings) {
            appendFormatted(sibling, style, sb)
        }
    }

    /** 1.8.9 `IChatComponent.getUnformattedText()`: the text without styles (embedded `§` stays). */
    @JvmStatic
    fun unformattedText(component: Component?): String = component?.string ?: ""

    /**
     * The `§` string that renders like [component], emitting codes only where the formatting
     * changes (a colour code, `§r` when formatting has to be switched off, then format codes).
     */
    @JvmStatic
    fun legacyText(component: Component?): String {
        component ?: return ""
        val sb = StringBuilder()
        var current = LegacyState.NONE
        var dirty = false
        component.visit(FormattedText.StyledContentConsumer<Unit> { style, text ->
            if (text.isEmpty()) return@StyledContentConsumer Optional.empty()
            val target = LegacyState.of(style)
            if (dirty || target != current) {
                when {
                    target.color != null && (dirty || target.color != current.color || !target.hasAllFlagsOf(current)) ->
                        sb.append(SECTION).append(target.color.char).append(target.flagCodes())
                    target.color == null && (dirty || current.color != null || !target.hasAllFlagsOf(current)) ->
                        sb.append(RESET).append(target.flagCodes())
                    else -> sb.append(target.flagCodes(except = current))
                }
            }
            sb.append(text)
            current = target
            // Codes inside the text change the formatting in ways we don't track.
            dirty = text.indexOf(SECTION) >= 0
            Optional.empty()
        }, Style.EMPTY)
        return sb.toString()
    }

    /** 1.8.9 `EnumChatFormatting.getTextWithoutFormattingCodes`. */
    @JvmStatic
    fun stripFormatting(text: String?): String = ChatFormatting.stripFormatting(text) ?: ""

    /**
     * The formatting codes for [style] in 1.8.9's order: colour, then bold, italic, underline,
     * obfuscated, strikethrough. Colours that aren't one of the 16 legacy colours use the nearest.
     */
    @JvmStatic
    fun formattingCode(style: Style): String {
        val sb = StringBuilder()
        style.color?.let { sb.append(SECTION).append(nearestLegacy(it.value).char) }
        if (style.isBold) sb.append("§l")
        if (style.isItalic) sb.append("§o")
        if (style.isUnderlined) sb.append("§n")
        if (style.isObfuscated) sb.append("§k")
        if (style.isStrikethrough) sb.append("§m")
        return sb.toString()
    }

    /**
     * Parses a `§` string into a component the way 1.8.9's font renderer read it: a colour code
     * sets the colour and clears bold/italic/etc., `§r` clears everything, format codes add to the
     * current style, and an unknown code is skipped.
     */
    @JvmStatic
    fun fromLegacy(text: String): MutableComponent {
        val root = Component.empty()
        var style = Style.EMPTY
        val part = StringBuilder()
        fun flush() {
            if (part.isNotEmpty()) {
                root.append(Component.literal(part.toString()).setStyle(style))
                part.setLength(0)
            }
        }
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == SECTION && i + 1 < text.length) {
                val format = ChatFormatting.getByCode(text[i + 1])
                if (format != null) {
                    flush()
                    style = when {
                        format == ChatFormatting.RESET -> Style.EMPTY
                        TextColor.fromLegacyFormat(format) != null -> Style.EMPTY.withColor(format)
                        else -> style.applyFormat(format)
                    }
                }
                i += 2
                continue
            }
            part.append(ch)
            i++
        }
        flush()
        return root
    }

    private val ChatFormatting.char: Char get() = toString()[1]

    private fun nearestLegacy(rgb: Int): ChatFormatting {
        colorByValue[rgb]?.let { return it }
        fun dist(a: Int, b: Int): Int {
            val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
            val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
            val db = (a and 0xFF) - (b and 0xFF)
            return dr * dr + dg * dg + db * db
        }
        return legacyColors.minBy { dist(it.second, rgb) }.first
    }

    /** The formatting a run of legacy text is in: a colour (or none) and the format flags. */
    private data class LegacyState(
        val color: ChatFormatting?,
        val bold: Boolean,
        val italic: Boolean,
        val underlined: Boolean,
        val obfuscated: Boolean,
        val strikethrough: Boolean,
    ) {
        fun hasAllFlagsOf(other: LegacyState) =
            (bold || !other.bold) && (italic || !other.italic) && (underlined || !other.underlined) &&
                (obfuscated || !other.obfuscated) && (strikethrough || !other.strikethrough)

        fun flagCodes(except: LegacyState? = null): String = buildString {
            if (bold && except?.bold != true) append("§l")
            if (italic && except?.italic != true) append("§o")
            if (underlined && except?.underlined != true) append("§n")
            if (obfuscated && except?.obfuscated != true) append("§k")
            if (strikethrough && except?.strikethrough != true) append("§m")
        }

        companion object {
            val NONE = LegacyState(null, false, false, false, false, false)

            fun of(style: Style) = LegacyState(
                style.color?.let { nearestLegacy(it.value) },
                style.isBold, style.isItalic, style.isUnderlined, style.isObfuscated, style.isStrikethrough,
            )
        }
    }
}

/** Shorthand for [TextCompat.formattedText]. */
val Component?.formattedText: String get() = TextCompat.formattedText(this)

/** Shorthand for [TextCompat.unformattedText]. */
val Component?.unformattedText: String get() = TextCompat.unformattedText(this)

/** Shorthand for [TextCompat.legacyText]. */
val Component?.legacyText: String get() = TextCompat.legacyText(this)
