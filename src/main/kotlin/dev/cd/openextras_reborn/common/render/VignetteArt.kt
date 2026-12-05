package dev.cd.openextras_reborn.common.render

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * OpenExtras's `vignette/rarity0-5.png` and `vignette/bookmark0-2.png`: 16×16 alpha masks drawn
 * behind items (rarity backgrounds) and in their corner (museum bookmarks). OpenExtras drew them
 * with the GL "blend" texture mode, so only their alpha mattered and the colour came from the GL
 * colour; here they are white, to be tinted when drawn.
 */
object VignetteArt {
    private const val SIZE = 16
    private const val RARITY_ALPHA = 135
    private const val BOOKMARK_ALPHA = 199

    /** Rarity background [type] 0-5 (the `rarityType` setting). */
    fun rarity(type: Int): Canvas = mask { x, y ->
        val ring = min(min(x, y), min(SIZE - 1 - x, SIZE - 1 - y)) // 0 = outermost pixel ring
        when (type) {
            // Soft-edged square: two fading rings round a full square.
            0 -> when (ring) {
                0 -> 76
                1 -> 101
                else -> RARITY_ALPHA
            }
            // Disc filling the square.
            1 -> (RARITY_ALPHA * coverage(x, y) { u, v -> hypot(u - 8.0, v - 8.0) <= 8.0 }).toInt()
            // The square minus that disc: the four corners.
            2 -> (RARITY_ALPHA * (1 - coverage(x, y) { u, v -> hypot(u - 8.0, v - 8.0) <= 8.0 })).toInt()
            // Frame fading inwards, clear middle.
            3 -> when (ring) {
                0 -> RARITY_ALPHA
                1 -> 78
                2 -> 31
                else -> 0
            }
            // Two-pixel frame round a half-strength square.
            4 -> if (ring < 2) RARITY_ALPHA else 68
            // Full square.
            else -> RARITY_ALPHA
        }
    }

    /** Museum bookmark [type] 0-2 (the `bookmarkType` setting). */
    fun bookmark(type: Int): Canvas = mask { x, y ->
        val cover = when (type) {
            // Corner triangle in the top right.
            0 -> coverage(x, y) { u, v -> u - v >= 8.0 }
            // Diagonal ribbon across the top-right corner.
            1 -> coverage(x, y) { u, v -> u - v in 8.0..12.0 }
            // Small dot near the top-right corner.
            else -> coverage(x, y) { u, v -> hypot(u - 13.5, v - 2.5) <= 1.5 }
        }
        (BOOKMARK_ALPHA * cover).toInt()
    }

    private fun mask(alphaAt: (Int, Int) -> Int): Canvas {
        val canvas = Canvas(SIZE, SIZE)
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val a = max(0, min(255, alphaAt(x, y)))
                canvas.set(x, y, (a shl 24) or 0xFFFFFF)
            }
        }
        return canvas
    }

    /** The share of pixel (x, y) inside [inside], from an 8×8 grid of samples. */
    private inline fun coverage(x: Int, y: Int, inside: (Double, Double) -> Boolean): Double {
        var hits = 0
        for (sy in 0 until 8) {
            for (sx in 0 until 8) {
                if (inside(x + (sx + 0.5) / 8, y + (sy + 0.5) / 8)) hits++
            }
        }
        return hits / 64.0
    }
}
