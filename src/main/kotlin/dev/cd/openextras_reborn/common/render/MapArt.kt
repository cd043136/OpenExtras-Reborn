package dev.cd.openextras_reborn.common.render

/**
 * OpenExtras's `crystalmap.png` and `dwarvenmap.png`, the mining HUD maps. The areas are painted
 * here; their names ([CRYSTAL_LABELS], [DWARVEN_LABELS]) are drawn over them with the game font.
 */
object MapArt {
    /** A map label: [text] centred on (x, y) in texture pixels. */
    class Label(val text: String, val x: Int, val y: Int)

    const val CRYSTAL_SIZE = 512
    const val DWARVEN_WIDTH = 481
    const val DWARVEN_HEIGHT = 600

    val CRYSTAL_LABELS = listOf(
        Label("Jungle", 128, 128),
        Label("Mithril Deposits", 384, 128),
        Label("Goblin Holdout", 128, 384),
        Label("Precursor Remnants", 384, 384),
        Label("Crystal Nucleus", 256, 256),
    )

    /**
     * The Crystal Hollows' four quadrants (Jungle north-west, Mithril Deposits north-east, Goblin
     * Holdout south-west, Precursor Remnants south-east), split by pale lines, with the Crystal
     * Nucleus in the middle.
     */
    fun crystalMap(): Canvas {
        val size = CRYSTAL_SIZE.toDouble()
        val half = size / 2
        val canvas = Canvas(CRYSTAL_SIZE, CRYSTAL_SIZE)
        canvas.fill(Sdf.roundRect(0.0, 0.0, half, half, 0.0), Paint.solid(Argb.rgb(51, 194, 94)), feather = 0.0)
        canvas.fill(Sdf.roundRect(half, 0.0, size, half, 0.0), Paint.solid(Argb.rgb(14, 106, 140)), feather = 0.0)
        canvas.fill(Sdf.roundRect(0.0, half, half, size, 0.0), Paint.solid(Argb.rgb(174, 138, 56)), feather = 0.0)
        canvas.fill(Sdf.roundRect(half, half, size, size, 0.0), Paint.solid(Argb.rgb(149, 149, 149)), feather = 0.0)
        val divider = Paint.solid(Argb.rgb(214, 214, 240))
        canvas.fill(Sdf.roundRect(half - 3, 0.0, half + 3, size, 0.0), divider, feather = 0.0)
        canvas.fill(Sdf.roundRect(0.0, half - 3, size, half + 3, 0.0), divider, feather = 0.0)
        canvas.fill(Sdf.circle(half, half, 70.0), Paint.solid(Argb.rgb(214, 214, 240)))
        canvas.fill(Sdf.circle(half, half, 64.0), Paint.solid(Argb.rgb(169, 173, 216)))
        return canvas
    }

    /** Block (x, z) to Dwarven map pixels, as the Dwarven Map HUD places the player. */
    private fun dwarvenX(x: Double) = (x + 200.0) * 460.0 / 400.0
    private fun dwarvenY(z: Double) = (z + 134.0) * 480.0 / 334.0

    /** Dwarven Mines areas by their rough block bounds (x0, z0, x1, z1). */
    private val DWARVEN_AREAS = listOf(
        "Gates to the Mines" to doubleArrayOf(-20.0, -130.0, 20.0, -100.0),
        "The Forge" to doubleArrayOf(-30.0, -95.0, 30.0, -45.0),
        "Upper Mines" to doubleArrayOf(-170.0, -110.0, -80.0, -40.0),
        "Lava Springs" to doubleArrayOf(35.0, -60.0, 110.0, 0.0),
        "Rampart's Quarry" to doubleArrayOf(-140.0, -30.0, -60.0, 30.0),
        "Far Reserve" to doubleArrayOf(-200.0, 0.0, -145.0, 70.0),
        "Cliffside Veins" to doubleArrayOf(5.0, 5.0, 70.0, 60.0),
        "The Mist" to doubleArrayOf(-50.0, 20.0, 0.0, 95.0),
        "Royal Mines" to doubleArrayOf(110.0, -10.0, 200.0, 80.0),
        "Goblin Burrows" to doubleArrayOf(-180.0, 100.0, -90.0, 190.0),
        "Divan's Gateway" to doubleArrayOf(-40.0, 105.0, 40.0, 145.0),
        "Great Ice Wall" to doubleArrayOf(-60.0, 150.0, 60.0, 200.0),
        "Royal Palace" to doubleArrayOf(90.0, 120.0, 200.0, 200.0),
    )

    val DWARVEN_LABELS: List<Label> = DWARVEN_AREAS.map { (name, b) ->
        Label(name, ((dwarvenX(b[0]) + dwarvenX(b[2])) / 2).toInt(), ((dwarvenY(b[1]) + dwarvenY(b[3])) / 2).toInt())
    }

    /** The Dwarven Mines' areas as lavender shapes with black outlines, placed as the HUD's player marker is. */
    fun dwarvenMap(): Canvas {
        val canvas = Canvas(DWARVEN_WIDTH, DWARVEN_HEIGHT)
        val fill = Paint.solid(Argb.rgb(140, 136, 220))
        val outline = Paint.solid(Argb.rgb(0, 0, 0))
        for ((_, b) in DWARVEN_AREAS) {
            val shape = Sdf.roundRect(dwarvenX(b[0]), dwarvenY(b[1]), dwarvenX(b[2]), dwarvenY(b[3]), 10.0)
            canvas.fill(shape, fill)
            canvas.fill(shape.outline(3.0), outline)
        }
        return canvas
    }
}
