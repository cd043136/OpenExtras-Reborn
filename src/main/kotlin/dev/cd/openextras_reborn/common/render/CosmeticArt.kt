package dev.cd.openextras_reborn.common.render

/** OpenExtras's `technopig.png` (approximated): a 64×32 pig model texture holding a crown and wings. */
object CosmeticArt {
    /**
     * The crown band's boxes (texture offsets (24,0), (24,4), (44,4), (40,0); 3 high, 1 deep)
     * in gold with a darker rim and a row of gems, and the two wing planes (offsets (0,8) and
     * (0,20), 22×12 on each side) in white feathers shading to grey at the tips.
     */
    fun technoPig(): Canvas {
        val canvas = Canvas(64, 32)
        val gold = Argb.rgb(245, 197, 66)
        val darkGold = Argb.rgb(190, 140, 30)
        val gems = intArrayOf(Argb.rgb(200, 30, 40), Argb.rgb(40, 90, 210), Argb.rgb(40, 170, 70))
        // Each crown box's UV footprint: (2·depth + 2·width) × (depth + height).
        for ((u, v, width) in listOf(Triple(24, 0, 7), Triple(24, 4, 9), Triple(44, 4, 7), Triple(40, 0, 9))) {
            val w = 2 + 2 * width
            for (x in u until u + w) {
                for (y in v until v + 4) {
                    val row = y - v
                    val color = when {
                        row == 0 || row == 3 -> darkGold
                        row == 2 && (x - u) % 4 == 2 -> gems[(x - u) / 4 % gems.size]
                        else -> gold
                    }
                    canvas.set(x, y, color)
                }
            }
        }
        for (v in intArrayOf(8, 20)) {
            for (x in 0 until 44) {
                for (y in v until v + 12) {
                    // Distance from the wing's root (the inner edge of each 22-wide face).
                    val along = if (x < 22) x else 43 - x
                    val t = along / 21.0
                    val feather = if ((y - v + along / 3) % 4 == 0) 0.85 else 1.0
                    val shade = (255 * (1.0 - 0.35 * t) * feather).toInt().coerceIn(0, 255)
                    canvas.set(x, y, Argb.rgb(shade, shade, (shade + 8).coerceAtMost(255)))
                }
            }
        }
        return canvas
    }
}
