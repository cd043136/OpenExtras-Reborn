package dev.cd.openextras_reborn.common.render

import dev.cd.openextras_reborn.common.render.Argb.rgb
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Paints the settings-menu theme textures (themes 0-3) and the colour wheel that OpenExtras ships
 * as PNGs under `themes/`. They are drawn here instead, at the same sizes, so OpenExtras's
 * blit and UV code ports unchanged. Themes 0-2 follow the originals' shapes and colours; theme 3's
 * space art is an approximation.
 */
object ThemeArt {
    /** The texture names one theme has, as in OpenExtras's `themes/<n>/<name>.png`. */
    val NAMES = listOf("editbutton", "toggledoff", "toggledon", "slider", "filledstar", "unfilledstar")
    const val THEME_COUNT = 4

    fun paint(theme: Int, name: String): Canvas {
        val canvas = Canvas(256, 256)
        when (theme) {
            0 -> theme0(canvas, name)
            1 -> theme1(canvas, name)
            2 -> theme2(canvas, name)
            3 -> theme3(canvas, name)
            else -> throw IllegalArgumentException("unknown theme $theme")
        }
        return canvas
    }

    /**
     * 240×240 hue/saturation wheel: hue follows the angle (red straight down, then clockwise
     * through blue and green... as in OpenExtras's `chromawheel.png`), saturation grows with the
     * distance from the centre, value is always full.
     */
    fun chromaWheel(): Canvas {
        val canvas = Canvas(240, 240)
        val c = 120.0
        val radius = 119.0
        canvas.fill(Sdf.circle(c, c, radius), Paint { x, y ->
            val hue = (Paint.angleDegrees(c, c, x, y) - 90 + 360) % 360
            val saturation = (hypot(x - c, y - c) / 118.5).coerceAtMost(1.0)
            hsv(hue, saturation, 1.0)
        })
        return canvas
    }

    // Theme 0: flat blue

    private fun theme0(c: Canvas, name: String) {
        when (name) {
            "editbutton" -> c.fill(
                Sdf.roundRect(0.0, 0.0, 256.0, 144.0, 24.0),
                Paint.vertical(
                    0.0, 144.0,
                    0.0 to rgb(76, 172, 255), 0.375 to rgb(182, 219, 255), 1.0 to rgb(78, 149, 252),
                    smooth = true,
                ),
            )
            "toggledoff" -> toggle(c, rgb(208, 29, 29), knobX = 77.5, knobR = 66.5, height = 145.0)
            "toggledon" -> toggle(c, rgb(29, 177, 50), knobX = 178.5, knobR = 66.5, height = 145.0)
            "slider" -> c.fill(
                Sdf.roundRect(0.0, 0.0, 200.0, 20.0, 2.0),
                Paint.vertical(
                    0.0, 20.0,
                    0.0 to rgb(0, 192, 250), 0.4 to rgb(0, 192, 250), 1.0 to rgb(1, 94, 234),
                    smooth = true,
                ),
            )
            "filledstar" -> c.fill(
                Sdf.star(0.0, 0.0, 64.0, 64.0, 0.41),
                Paint.vertical(
                    0.0, 25.0,
                    0.0 to rgb(248, 60, 0), 0.2 to rgb(249, 138, 19), 0.4 to rgb(249, 161, 24),
                    0.6 to rgb(250, 181, 29), 0.8 to rgb(250, 197, 32), 1.0 to rgb(250, 204, 34),
                ),
            )
            "unfilledstar" -> c.fill(Sdf.star(0.0, 0.0, 64.0, 64.0, 0.41), Paint.solid(WHITE))
            else -> unknown(name)
        }
    }

    // Theme 1: outlined white pill with a soft shadow, ✕/✓ knobs

    private val theme1Ring = Sdf.pill(18.5, 17.5, 237.5, 125.5).outline(9.0)
    private val theme1RingPaint = Paint.vertical(13.0, 130.0, 0.0 to rgb(253, 253, 253), 1.0 to rgb(150, 177, 177))

    private fun theme1(c: Canvas, name: String) {
        when (name) {
            "editbutton" -> theme1Pill(c)
            "toggledoff" -> {
                theme1Pill(c)
                val knob = Sdf.circle(72.0, 72.0, 40.0)
                c.shadow(knob, SHADOW, 0.0, 4.0, 8.0)
                c.fill(knob, Paint.vertical(32.0, 112.0, 0.0 to rgb(252, 110, 115), 1.0 to rgb(206, 86, 88)))
                val cross = Sdf.segment(56.0, 56.0, 88.0, 88.0, 6.0) union Sdf.segment(88.0, 56.0, 56.0, 88.0, 6.0)
                c.replace(cross, Paint.solid(MARK))
            }
            "toggledon" -> {
                theme1Pill(c)
                val knob = Sdf.circle(184.0, 72.0, 40.0)
                c.shadow(knob, SHADOW, 0.0, 4.0, 8.0)
                c.fill(knob, Paint.vertical(32.0, 112.0, 0.0 to rgb(108, 236, 152), 1.0 to rgb(84, 206, 128)))
                val check = Sdf.segment(165.0, 73.0, 178.0, 86.0, 7.0) union Sdf.segment(178.0, 86.0, 203.0, 60.0, 7.0)
                c.replace(check, Paint.solid(MARK))
            }
            "slider" -> outlinedSlider(c)
            "filledstar" -> theme1Star(
                c,
                Paint.vertical(3.0, 63.0, 0.0 to rgb(250, 251, 251), 1.0 to rgb(200, 208, 27)),
            )
            "unfilledstar" -> theme1Star(
                c,
                Paint.vertical(3.0, 63.0, 0.0 to rgb(251, 251, 251), 1.0 to rgb(141, 171, 171)),
            )
            else -> unknown(name)
        }
    }

    private fun theme1Pill(c: Canvas) {
        c.shadow(theme1Ring, Argb.withAlpha(0, 150), 0.0, 4.0, 10.0)
        c.fill(theme1Ring, theme1RingPaint)
    }

    private fun theme1Star(c: Canvas, paint: Paint) {
        val star = Sdf.star(3.0, 3.0, 68.0, 63.0, 0.417)
        c.shadow(star, Argb.withAlpha(0, 170), 1.0, 6.0, 9.0)
        c.fill(star, paint)
    }

    /** The thin outlined bar shared by themes 1 and 2. */
    private fun outlinedSlider(c: Canvas) {
        val ring = Sdf.roundRect(1.0, 1.0, 199.0, 19.0, 9.0).outline(2.0)
        c.shadow(ring, Argb.withAlpha(0, 110), 0.0, 2.0, 3.0)
        c.fill(ring, Paint.vertical(0.0, 20.0, 0.0 to WHITE, 1.0 to rgb(150, 178, 178)))
    }

    // Theme 2: flat purple and grey

    private val PURPLE = rgb(186, 95, 222)
    private val GREY = rgb(80, 80, 80)

    private fun theme2(c: Canvas, name: String) {
        when (name) {
            "editbutton" -> c.fill(Sdf.roundRect(0.0, 0.0, 256.0, 145.0, 19.0), Paint.solid(PURPLE))
            "toggledoff" -> toggle(c, GREY, knobX = 72.0, knobR = 65.0, height = 144.0)
            "toggledon" -> toggle(c, PURPLE, knobX = 184.0, knobR = 65.0, height = 145.0)
            "slider" -> outlinedSlider(c)
            "filledstar" -> c.fill(Sdf.star(0.0, 0.0, 64.0, 64.0, 0.45), Paint.solid(PURPLE))
            "unfilledstar" -> c.fill(Sdf.star(0.0, 2.0, 64.0, 64.0, 0.45), Paint.solid(GREY))
            else -> unknown(name)
        }
    }

    /** A filled pill with a white round knob, as themes 0 and 2 draw their switches. */
    private fun toggle(c: Canvas, color: Int, knobX: Double, knobR: Double, height: Double) {
        c.fill(Sdf.pill(0.0, 0.0, 256.0, height), Paint.solid(color))
        c.fill(Sdf.circle(knobX, height / 2, knobR), Paint.solid(WHITE))
    }

    // Theme 3: space (approximated)

    private fun theme3(c: Canvas, name: String) {
        when (name) {
            "editbutton" -> galaxy(c)
            "toggledoff" -> nightSwitch(c)
            "toggledon" -> daySwitch(c)
            "slider" -> c.fill(
                Sdf.roundRect(0.0, 0.0, 198.5, 20.5, 3.0),
                Paint.vertical(
                    0.0, 20.5,
                    0.0 to rgb(0, 75, 126), 0.5 to rgb(22, 146, 230), 1.0 to rgb(0, 75, 125),
                    smooth = true,
                ),
            )
            "filledstar" -> twoToneStar(c, rgb(253, 208, 11), rgb(237, 184, 0))
            "unfilledstar" -> twoToneStar(c, rgb(196, 196, 196), rgb(222, 222, 222))
            else -> unknown(name)
        }
    }

    /** A rounded star, its left half one shade and its right half another. */
    private fun twoToneStar(c: Canvas, left: Int, right: Int) {
        val star = Sdf.star(4.0, 4.0, 64.0, 62.0, 0.5).inflate(3.5)
        c.fill(star, Paint { x, _ -> if (x < 34.0) left else right })
    }

    /** The edit button: a dark spiral galaxy around a translucent blue core. */
    private fun galaxy(c: Canvas) {
        val cx = 127.0
        val cy = 72.0
        val rx = 95.0
        val ry = 56.0
        val dark = rgb(1, 4, 6)
        val teal = rgb(0, 140, 160)
        c.fill(Sdf.ellipse(cx, cy, rx, ry), Paint { x, y ->
            val rho = hypot((x - cx) / rx, (y - cy) / ry)
            val theta = atan2((y - cy) / ry, (x - cx) / rx)
            // Arms: bands that wind outwards as the angle turns.
            val band = sin(rho * 26 - theta * 2)
            val glow = ((band + 0.1) / 1.1).coerceIn(0.0, 1.0) * (1.35 - rho).coerceIn(0.0, 1.0)
            Argb.lerp(dark, teal, glow)
        })
        val core = Sdf.ellipse(cx, cy + 0.5, 40.0, 22.0)
        c.fill(core.outline(4.0), Paint.solid(rgb(5, 5, 14)))
        c.replace(core, Paint.radial(cx, cy, 40.0, 0.0 to rgb(39, 100, 141, 176), 1.0 to rgb(0, 119, 195, 176)))
    }

    private val switchBody = Sdf.pill(32.0, 23.0, 230.0, 110.0)

    /** Off switch: a moon on the left of a dark blue starfield. */
    private fun nightSwitch(c: Canvas) {
        c.fill(switchBody.inflate(3.0), Paint.solid(rgb(0, 0, 0)))
        c.fill(switchBody, Paint { x, y ->
            val edge = Paint.vertical(23.0, 110.0, 0.0 to rgb(12, 49, 77), 0.5 to rgb(0, 8, 27), 1.0 to rgb(4, 26, 48))
                .color(x, y)
            val leftGlow = (1 - hypot(x - 45, y - 64) / 70).coerceIn(0.0, 1.0)
            Argb.lerp(edge, rgb(40, 100, 130), leftGlow * 0.7)
        })
        starfield(c, seed = 3L, count = 45)
        val moon = Sdf.circle(80.0, 66.0, 31.0)
        c.fill(moon, Paint.radial(92.0, 56.0, 42.0, 0.0 to rgb(252, 232, 211), 0.6 to rgb(242, 222, 202), 1.0 to rgb(196, 180, 164)))
        val crater = rgb(222, 202, 182)
        for ((x, y, r) in listOf(Triple(70.0, 52.0, 6.0), Triple(90.0, 74.0, 4.5), Triple(66.0, 76.0, 3.5), Triple(94.0, 52.0, 3.0))) {
            c.fill(Sdf.circle(x, y, r) intersect moon, Paint.solid(crater))
        }
    }

    /** On switch: a burning sun on the right of a red starry sky. */
    private fun daySwitch(c: Canvas) {
        c.fill(switchBody.inflate(3.0), Paint.solid(rgb(0, 0, 0)))
        c.fill(switchBody, Paint.horizontal(
            30.0, 231.0,
            0.0 to rgb(233, 70, 61), 0.2 to rgb(165, 46, 47), 0.5 to rgb(125, 31, 49), 1.0 to rgb(93, 17, 48),
            smooth = true,
        ))
        starfield(c, seed = 7L, count = 30)
        val sx = 182.0
        val sy = 66.0
        // Corona: spikes around the disc.
        val spikeRandom = Random(11L)
        val spikes = DoubleArray(96)
        for (i in 0 until 48) {
            val r = if (i % 2 == 0) 35.0 + spikeRandom.nextDouble() * 5 else 30.0
            val a = i * PI / 24
            spikes[2 * i] = sx + cos(a) * r
            spikes[2 * i + 1] = sy + sin(a) * r
        }
        c.fill(Sdf.polygon(*spikes) intersect switchBody, Paint.solid(rgb(243, 140, 38)))
        c.fill(Sdf.circle(sx, sy, 30.0), Paint { x, y ->
            // Mottled surface: soft brighter patches over an orange disc.
            val patches = sin((x - sx) * 0.31 + 1.3) * sin((y - sy) * 0.27 + 0.4) + 0.4 * sin((x + y) * 0.45)
            val base = Paint.radial(sx, sy, 30.0, 0.0 to rgb(244, 102, 17), 1.0 to rgb(243, 140, 38)).color(x, y)
            Argb.lerp(base, rgb(243, 191, 54), ((patches - 0.35) / 0.8).coerceIn(0.0, 1.0))
        })
    }

    private fun starfield(c: Canvas, seed: Long, count: Int) {
        val random = Random(seed)
        repeat(count) {
            val x = 38 + random.nextDouble() * 185
            val y = 26 + random.nextDouble() * 80
            val r = 0.4 + random.nextDouble() * random.nextDouble() * 1.4
            val alpha = 70 + random.nextInt(150)
            c.fill(Sdf.circle(x, y, r) intersect switchBody, Paint.solid(Argb.withAlpha(WHITE, alpha)))
        }
    }

    // Helpers

    private val WHITE = rgb(255, 255, 255)
    private val SHADOW = Argb.withAlpha(0, 140)
    private val MARK = Argb.withAlpha(0, 93)

    private fun unknown(name: String): Nothing = throw IllegalArgumentException("unknown theme texture $name")

    /** HSV to ARGB; hue in degrees, saturation and value 0..1. */
    fun hsv(hue: Double, saturation: Double, value: Double): Int {
        val h = (hue % 360 + 360) % 360 / 60
        val i = h.toInt()
        val f = h - i
        val p = value * (1 - saturation)
        val q = value * (1 - saturation * f)
        val t = value * (1 - saturation * (1 - f))
        val (r, g, b) = when (i) {
            0 -> Triple(value, t, p)
            1 -> Triple(q, value, p)
            2 -> Triple(p, value, t)
            3 -> Triple(p, q, value)
            4 -> Triple(t, p, value)
            else -> Triple(value, p, q)
        }
        return Argb.of(255.0, r * 255, g * 255, b * 255)
    }
}
