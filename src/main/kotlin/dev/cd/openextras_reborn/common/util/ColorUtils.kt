package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.common.data.ChatColor
import java.awt.Color

/**
 * Packing and unpacking of ARGB colour ints.
 *
 * Ported from OpenExtras common.util.ColorUtils.
 */
object ColorUtils {
    /**
     * The colour [setGlColor] last set, as ARGB. 1.8.9 tinted everything drawn next with the GL
     * colour; 26.3 has no global colour, so [RenderUtils] reads this instead.
     */
    @JvmStatic
    var glColor: Int = -1
        private set

    @JvmStatic
    fun setGlColor(red: Int, green: Int, blue: Int, alpha: Int) {
        glColor = argbToInt(alpha and 0xFF, red and 0xFF, green and 0xFF, blue and 0xFF)
    }

    @JvmStatic
    fun setGlColor(color: Int) {
        setGlColor(getRed(color), getGreen(color), getBlue(color), getAlpha(color))
    }

    /** Back to white, as `GlStateManager.color(1, 1, 1, 1)`. */
    @JvmStatic
    fun resetGlColor() {
        glColor = -1
    }

    /** As in OpenExtras the middle two parameters are named blue, green but pack as green, blue. */
    @JvmStatic
    fun rgbaToInt(red: Int, blue: Int, green: Int, alpha: Int): Int = argbToInt(alpha, red, blue, green)

    @JvmStatic
    fun argbToInt(a: Int, r: Int, g: Int, b: Int): Int {
        var value = (a shl 8) + r
        value = (value shl 8) + g
        return (value shl 8) + b
    }

    @JvmStatic
    fun toColor(color: Int): Color = Color(getRed(color), getGreen(color), getBlue(color))

    @JvmStatic
    fun withAlpha(color: Int, alpha: Int): Int = Color(getRed(color), getGreen(color), getBlue(color), alpha).rgb

    @JvmStatic
    fun getRed(color: Int): Int = color shr 16 and 0xFF

    @JvmStatic
    fun getGreen(color: Int): Int = color shr 8 and 0xFF

    @JvmStatic
    fun getBlue(color: Int): Int = color and 0xFF

    @JvmStatic
    fun getAlpha(color: Int): Int = color shr 24 and 0xFF

    @JvmStatic
    fun fromChatColor(color: ChatColor): Int = rgbaToInt(color.red, color.blue, color.green, color.alpha)
}
