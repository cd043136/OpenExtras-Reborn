package dev.cd.openextras_reborn.common.render

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A signed distance function in pixel units: negative inside the shape, positive outside. */
fun interface Sdf {
    fun distance(x: Double, y: Double): Double

    infix fun union(other: Sdf) = Sdf { x, y -> min(distance(x, y), other.distance(x, y)) }
    infix fun intersect(other: Sdf) = Sdf { x, y -> max(distance(x, y), other.distance(x, y)) }
    infix fun minus(other: Sdf) = Sdf { x, y -> max(distance(x, y), -other.distance(x, y)) }

    /** Grows the shape by [r] pixels, rounding its corners. */
    fun inflate(r: Double) = Sdf { x, y -> distance(x, y) - r }

    /** The band of width [thickness] centred on the shape's edge. */
    fun outline(thickness: Double) = Sdf { x, y -> abs(distance(x, y)) - thickness / 2 }

    fun translate(dx: Double, dy: Double) = Sdf { x, y -> distance(x - dx, y - dy) }

    companion object {
        /** Axis-aligned rectangle from (x0, y0) to (x1, y1) with corner radius [r]. */
        fun roundRect(x0: Double, y0: Double, x1: Double, y1: Double, r: Double): Sdf {
            val cx = (x0 + x1) / 2
            val cy = (y0 + y1) / 2
            val hx = (x1 - x0) / 2 - r
            val hy = (y1 - y0) / 2 - r
            return Sdf { x, y ->
                val qx = abs(x - cx) - hx
                val qy = abs(y - cy) - hy
                hypot(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - r
            }
        }

        /** A pill: a rectangle whose short sides are half circles. */
        fun pill(x0: Double, y0: Double, x1: Double, y1: Double) =
            roundRect(x0, y0, x1, y1, min(x1 - x0, y1 - y0) / 2)

        fun circle(cx: Double, cy: Double, r: Double) = Sdf { x, y -> hypot(x - cx, y - cy) - r }

        fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double): Sdf {
            // Approximation good enough for anti-aliasing: scale to a unit circle, then back.
            val k = min(rx, ry)
            return Sdf { x, y -> (hypot((x - cx) / rx, (y - cy) / ry) - 1) * k }
        }

        /** A line from (ax, ay) to (bx, by) with round caps, [width] pixels thick. */
        fun segment(ax: Double, ay: Double, bx: Double, by: Double, width: Double) = Sdf { x, y ->
            val px = x - ax
            val py = y - ay
            val dx = bx - ax
            val dy = by - ay
            val h = ((px * dx + py * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            hypot(px - dx * h, py - dy * h) - width / 2
        }

        /** A closed polygon through [points] (x0, y0, x1, y1, ...). */
        fun polygon(vararg points: Double): Sdf {
            val n = points.size / 2
            return Sdf { x, y ->
                var d = Double.MAX_VALUE
                var s = 1.0
                var j = n - 1
                for (i in 0 until n) {
                    val vix = points[2 * i]
                    val viy = points[2 * i + 1]
                    val vjx = points[2 * j]
                    val vjy = points[2 * j + 1]
                    val ex = vjx - vix
                    val ey = vjy - viy
                    val wx = x - vix
                    val wy = y - viy
                    val h = ((wx * ex + wy * ey) / (ex * ex + ey * ey)).coerceIn(0.0, 1.0)
                    val bx = wx - ex * h
                    val by = wy - ey * h
                    d = min(d, bx * bx + by * by)
                    val c1 = y >= viy
                    val c2 = y < vjy
                    val c3 = ex * wy > ey * wx
                    if ((c1 && c2 && c3) || (!c1 && !c2 && !c3)) s = -s
                    j = i
                }
                s * sqrt(d)
            }
        }

        /**
         * A five-pointed star pointing up, stretched to fill the box (x0, y0)-(x1, y1).
         * [innerRatio] is the inner radius as a fraction of the outer one (0.382 is a regular
         * pentagram).
         */
        fun star(x0: Double, y0: Double, x1: Double, y1: Double, innerRatio: Double): Sdf {
            val pts = starPoints(innerRatio)
            val minX = pts.filterIndexed { i, _ -> i % 2 == 0 }.min()
            val maxX = pts.filterIndexed { i, _ -> i % 2 == 0 }.max()
            val minY = pts.filterIndexed { i, _ -> i % 2 == 1 }.min()
            val maxY = pts.filterIndexed { i, _ -> i % 2 == 1 }.max()
            val out = DoubleArray(pts.size) { i ->
                if (i % 2 == 0) x0 + (pts[i] - minX) / (maxX - minX) * (x1 - x0)
                else y0 + (pts[i] - minY) / (maxY - minY) * (y1 - y0)
            }
            return polygon(*out)
        }

        /** Unit star vertices (outer radius 1, first point straight up), screen y pointing down. */
        private fun starPoints(innerRatio: Double): DoubleArray {
            val out = DoubleArray(20)
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 1.0 else innerRatio
                val a = -PI / 2 + i * PI / 5
                out[2 * i] = cos(a) * r
                out[2 * i + 1] = sin(a) * r
            }
            return out
        }
    }
}

/** Colour as a function of position. */
fun interface Paint {
    fun color(x: Double, y: Double): Int

    companion object {
        fun solid(argb: Int) = Paint { _, _ -> argb }

        /**
         * A gradient along the line from (x0, y0) to (x1, y1). [stops] are (position 0..1, colour)
         * pairs in order; [smooth] eases between stops instead of interpolating linearly.
         */
        fun linear(
            x0: Double, y0: Double, x1: Double, y1: Double,
            vararg stops: Pair<Double, Int>,
            smooth: Boolean = false,
        ): Paint {
            val dx = x1 - x0
            val dy = y1 - y0
            val len2 = dx * dx + dy * dy
            return Paint { x, y -> sample(((x - x0) * dx + (y - y0) * dy) / len2, stops, smooth) }
        }

        fun vertical(y0: Double, y1: Double, vararg stops: Pair<Double, Int>, smooth: Boolean = false) =
            linear(0.0, y0, 0.0, y1, *stops, smooth = smooth)

        fun horizontal(x0: Double, x1: Double, vararg stops: Pair<Double, Int>, smooth: Boolean = false) =
            linear(x0, 0.0, x1, 0.0, *stops, smooth = smooth)

        /** A gradient from the centre (cx, cy) out to radius [r]. */
        fun radial(cx: Double, cy: Double, r: Double, vararg stops: Pair<Double, Int>, smooth: Boolean = false) =
            Paint { x, y -> sample(hypot(x - cx, y - cy) / r, stops, smooth) }

        /** Angle around (cx, cy) in degrees, 0 pointing right, growing clockwise on screen. */
        fun angleDegrees(cx: Double, cy: Double, x: Double, y: Double): Double {
            val a = Math.toDegrees(atan2(y - cy, x - cx))
            return if (a < 0) a + 360 else a
        }

        private fun sample(t: Double, stops: Array<out Pair<Double, Int>>, smooth: Boolean): Int {
            if (t <= stops.first().first) return stops.first().second
            if (t >= stops.last().first) return stops.last().second
            for (i in 1 until stops.size) {
                val (p1, c1) = stops[i]
                if (t <= p1) {
                    val (p0, c0) = stops[i - 1]
                    var k = (t - p0) / (p1 - p0)
                    if (smooth) k = k * k * (3 - 2 * k)
                    return Argb.lerp(c0, c1, k)
                }
            }
            return stops.last().second
        }
    }
}
