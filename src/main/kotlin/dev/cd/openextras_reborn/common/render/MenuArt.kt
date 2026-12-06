package dev.cd.openextras_reborn.common.render

/** OpenExtras's `arrow.png`, the pets menu's page arrows. */
object MenuArt {
    private const val WIDTH = 435
    private const val HEIGHT = 800

    /** Two red chevrons pointing right, the outer one the full height, with a dark outline. */
    fun arrow(): Canvas {
        val canvas = Canvas(WIDTH, HEIGHT)
        val outer = chevron(30.0, 30.0, 400.0, 400.0, 770.0, 56.0)
        val inner = chevron(30.0, 175.0, 245.0, 400.0, 625.0, 50.0)
        val shape = outer union inner
        val red = Paint.vertical(0.0, HEIGHT.toDouble(), 0.0 to Argb.rgb(240, 4, 4), 1.0 to Argb.rgb(176, 0, 0))
        canvas.fill(shape.inflate(5.0), Paint.solid(Argb.rgb(12, 12, 12)), feather = 2.0)
        canvas.fill(shape, red, feather = 2.0)
        return canvas
    }

    /** A ">" from (x, top) to the tip (tipX, 400) and back to (x, bottom), [width] thick. */
    private fun chevron(x: Double, top: Double, tipX: Double, tipY: Double, bottom: Double, width: Double): Sdf =
        Sdf.segment(x, top, tipX, tipY, width) union Sdf.segment(tipX, tipY, x, bottom, width)
}
