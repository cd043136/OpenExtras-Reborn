package dev.cd.openextras_reborn.skyblock.hud

/**
 * The pieces HUD elements draw with: alignment and style choices, coloured text lines and
 * label/value rows.
 *
 * Ported from OpenExtras skyblock.hud.TextAlignment, TextStyle, TextLine, TextBlock and StatLine.
 */
object TextAlignment {
    const val LEFT = 0
    const val CENTERED = 1
    const val RIGHT = 2
    val NAMES = arrayOf("Left", "Centered", "Right")
}

object TextStyle {
    const val DEFAULT = 0
    const val SHADOWED = 1
    const val NO_SHADOW = 2
    const val CHROMA = 3
    val NAMES = arrayOf("Default", "Shadowed", "No Shadow", "Chroma")
}

/** A line whose text is read each frame; "\n" splits it over several rows. */
abstract class TextLine(val color: Int) {
    /** [hex] is an RGB colour such as "FFAA00". */
    constructor(hex: String) : this(hex.toInt(16))

    abstract val text: String
}

class TextBlock {
    var offset = 0
    val lines: MutableList<TextLine> = ArrayList()

    fun add(line: TextLine) = apply { lines.add(line) }
}

/** A row label, the index of its value in a counts array, and its colour. */
class StatLine(val label: String, val index: Int, hexColor: String) {
    val color: Int = hexColor.toInt(16)
}
