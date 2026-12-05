package dev.cd.openextras_reborn.config.burrow

import kotlin.math.pow

/**
 * How far a cubic Bézier curve from the origin misses the sampled particle points. The curve's
 * parameters are its end point (x, y, z) and its length along the samples (0-5); its first
 * control point comes from the start direction (normalised by fixed constants) and its second
 * sits 3 above the end.
 *
 * Ported from OpenExtras config.burrow.BezierFitObjective.
 */
class BezierFitObjective(direction: DoubleArray, samples: Array<DoubleArray>) : OptimizationData {
    private val function: MultivariateFunction

    init {
        val control = doubleArrayOf(
            (direction[0] - 3.1) / 1.77,
            (direction[1] + 20.35) / 10.39,
            (direction[2] - 9.24) / 2.129,
        )
        function = MultivariateFunction { point -> fitError(point, control, samples) }
    }

    fun getObjectiveFunction(): MultivariateFunction = function

    private companion object {
        fun cubicBezier(t: Double, p0: DoubleArray, p1: DoubleArray, p2: DoubleArray, p3: DoubleArray): DoubleArray {
            val result = DoubleArray(3)
            for (i in 0 until 3) {
                result[i] = (1.0 - t).pow(3.0) * p0[i] +
                    3.0 * (1.0 - t).pow(2.0) * t * p1[i] +
                    3.0 * (1.0 - t) * t.pow(2.0) * p2[i] +
                    t.pow(3.0) * p3[i]
            }
            return result
        }

        fun fitError(point: DoubleArray, control: DoubleArray, samples: Array<DoubleArray>): Double {
            var error = 0.0
            val origin = doubleArrayOf(0.0, 0.0, 0.0)
            val end = doubleArrayOf(point[0], point[1], point[2])
            val aboveEnd = doubleArrayOf(end[0], end[1] + 3.0, end[2])
            val length = point[3] / 5.0
            val step = length / samples.size
            for (i in samples.indices) {
                val onCurve = cubicBezier((i + 1) * step, origin, control, aboveEnd, end)
                var squared = 0.0
                for (j in onCurve.indices) {
                    val d = onCurve[j] - samples[i][j]
                    squared += d * d
                }
                error += squared
            }
            return error
        }
    }
}
