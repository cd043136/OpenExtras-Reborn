package dev.cd.openextras_reborn.common.render

import kotlin.math.max
import kotlin.math.min

/**
 * A plain ARGB pixel buffer that OpenExtras Reborn paints its textures into before they are
 * uploaded (see [GeneratedTextures]). It has no Minecraft dependencies, so the painters can also
 * run outside the game.
 *
 * Shapes are given as signed distance functions in pixel units (negative inside); pixel (x, y) is
 * sampled at its centre (x + 0.5, y + 0.5).
 */
class Canvas(val width: Int, val height: Int) {
    /** Straight (non-premultiplied) ARGB, row by row. */
    val pixels = IntArray(width * height)

    fun get(x: Int, y: Int): Int = pixels[y * width + x]

    fun set(x: Int, y: Int, argb: Int) {
        pixels[y * width + x] = argb
    }

    /**
     * Paints [paint] where [shape] is inside, anti-aliased over [feather] pixels, composited over
     * what is already there. [opacity] scales the result.
     */
    fun fill(shape: Sdf, paint: Paint, feather: Double = 1.0, opacity: Double = 1.0) {
        forEachCovered(shape, feather) { x, y, coverage ->
            val px = x + 0.5
            val py = y + 0.5
            blend(x, y, paint.color(px, py), coverage * opacity)
        }
    }

    /** Like [fill], but replaces the pixels under [shape] instead of compositing over them. */
    fun replace(shape: Sdf, paint: Paint, feather: Double = 1.0) {
        forEachCovered(shape, feather) { x, y, coverage ->
            val src = paint.color(x + 0.5, y + 0.5)
            set(x, y, Argb.lerp(get(x, y), src, coverage))
        }
    }

    /** A blurred copy of [shape] in [color], moved by ([dx], [dy]): a soft drop shadow. */
    fun shadow(shape: Sdf, color: Int, dx: Double, dy: Double, blur: Double) {
        fill(Sdf { x, y -> shape.distance(x - dx, y - dy) }, Paint.solid(color), feather = blur)
    }

    /** Composites [argb] over pixel (x, y) with extra [coverage] (0..1). */
    fun blend(x: Int, y: Int, argb: Int, coverage: Double = 1.0) {
        if (x !in 0 until width || y !in 0 until height) return
        val srcA = Argb.alpha(argb) / 255.0 * coverage.coerceIn(0.0, 1.0)
        if (srcA <= 0.0) return
        val dst = get(x, y)
        val dstA = Argb.alpha(dst) / 255.0
        val outA = srcA + dstA * (1 - srcA)
        fun channel(s: Int, d: Int) = ((s * srcA + d * dstA * (1 - srcA)) / outA)
        set(
            x, y,
            Argb.of(
                outA * 255,
                channel(Argb.red(argb), Argb.red(dst)),
                channel(Argb.green(argb), Argb.green(dst)),
                channel(Argb.blue(argb), Argb.blue(dst)),
            ),
        )
    }

    private inline fun forEachCovered(shape: Sdf, feather: Double, action: (Int, Int, Double) -> Unit) {
        val half = max(feather, 1e-6) / 2
        for (y in 0 until height) {
            for (x in 0 until width) {
                val d = shape.distance(x + 0.5, y + 0.5)
                if (d >= half) continue
                val coverage = if (d <= -half) 1.0 else smoothstep(half, -half, d)
                action(x, y, coverage)
            }
        }
    }

    companion object {
        fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
            return t * t * (3 - 2 * t)
        }
    }
}

/** Helpers for straight ARGB ints. */
object Argb {
    fun alpha(c: Int) = c ushr 24 and 0xFF
    fun red(c: Int) = c shr 16 and 0xFF
    fun green(c: Int) = c shr 8 and 0xFF
    fun blue(c: Int) = c and 0xFF

    private fun clamp(v: Double) = min(255, max(0, Math.round(v).toInt()))

    fun of(a: Double, r: Double, g: Double, b: Double): Int =
        (clamp(a) shl 24) or (clamp(r) shl 16) or (clamp(g) shl 8) or clamp(b)

    fun rgb(r: Int, g: Int, b: Int, a: Int = 255): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

    fun withAlpha(c: Int, a: Int): Int = (c and 0xFFFFFF) or (a shl 24)

    fun lerp(from: Int, to: Int, t: Double): Int {
        val k = t.coerceIn(0.0, 1.0)
        fun ch(shift: Int) = (from shr shift and 0xFF) * (1 - k) + (to shr shift and 0xFF) * k
        return of(ch(24), ch(16), ch(8), ch(0))
    }
}
