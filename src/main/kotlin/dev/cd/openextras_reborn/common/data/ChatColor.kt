package dev.cd.openextras_reborn.common.data

/**
 * The chat colours with the RGBA values OpenExtras draws them with.
 *
 * As in OpenExtras the fields are named red, blue, green in constructor order; the second value is
 * really the green channel and the third the blue one, and `ColorUtils.fromChatColor` packs them
 * in that order, so the colours come out right.
 *
 * Ported from OpenExtras common.data.ChatColor.
 */
enum class ChatColor(
    @JvmField val formattingName: String,
    @JvmField val formattingCode: Char,
    @JvmField val red: Int,
    @JvmField val blue: Int,
    @JvmField val green: Int,
    @JvmField val alpha: Int,
) {
    BLACK("BLACK", '0', 0, 0, 0, 170),
    DARK_BLUE("DARK_BLUE", '1', 0, 0, 170, 150),
    DARK_GREEN("DARK_GREEN", '2', 0, 170, 10, 150),
    DARK_AQUA("DARK_AQUA", '3', 0, 170, 170, 150),
    DARK_RED("DARK_RED", '4', 170, 0, 0, 150),
    DARK_PURPLE("DARK_PURPLE", '5', 170, 0, 170, 150),
    GOLD("GOLD", '6', 255, 170, 0, 150),
    GRAY("GRAY", '7', 170, 170, 170, 130),
    DARK_GRAY("DARK_GRAY", '8', 85, 85, 85, 170),
    BLUE("BLUE", '9', 85, 85, 255, 150),
    GREEN("GREEN", 'a', 85, 255, 85, 110),
    AQUA("AQUA", 'b', 85, 255, 255, 110),
    RED("RED", 'c', 244, 85, 85, 120),
    LIGHT_PURPLE("LIGHT_PURPLE", 'd', 255, 85, 255, 120),
    YELLOW("YELLOW", 'e', 255, 255, 85, 135),
    WHITE("WHITE", 'f', 255, 255, 255, 90),
    NONE("NONE", '\u0000', 0, 0, 0, 0),
    ;

    companion object {
        @JvmStatic
        fun fromCode(code: Char): ChatColor = entries.firstOrNull { it.formattingCode == code } ?: NONE
    }
}
