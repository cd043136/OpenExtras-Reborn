package dev.cd.openextras_reborn.config.burrow

import org.apache.commons.math3.optim.InitialGuess
import org.apache.commons.math3.optim.MaxEval
import org.apache.commons.math3.optim.SimpleBounds
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType
import org.apache.commons.math3.optim.nonlinear.scalar.ObjectiveFunction
import org.apache.commons.math3.optim.nonlinear.scalar.noderiv.BOBYQAOptimizer
import kotlin.math.pow

/**
 * Fits a cubic Bézier curve from the origin to sampled particle points with Powell's BOBYQA
 * (Apache Commons Math 3.6.1, licensed under the Apache License, Version 2.0).
 *
 * The fitted parameters are the curve's end point (x, y, z) and its length along the samples
 * (0-5). Its first control point comes from the start direction, normalised by fixed constants;
 * its second sits 3 above the end. At most 100000 evaluations; past that, or with a start
 * outside the bounds, the fit throws.
 */
internal object BezierCurveFit {
    private const val INTERPOLATION_POINTS = 10
    private const val INITIAL_RADIUS = 10.0
    private const val STOPPING_RADIUS = 1.0E-8
    private const val MAX_EVALUATIONS = 100000

    private val LOWER = doubleArrayOf(-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, 0.0)
    private val UPPER = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, 5.0)

    /** The best (x, y, z, length) for [samples], starting from [start]. */
    fun fit(direction: DoubleArray, samples: Array<DoubleArray>, start: DoubleArray): DoubleArray {
        val control = doubleArrayOf(
            (direction[0] - 3.1) / 1.77,
            (direction[1] + 20.35) / 10.39,
            (direction[2] - 9.24) / 2.129,
        )
        return BOBYQAOptimizer(INTERPOLATION_POINTS, INITIAL_RADIUS, STOPPING_RADIUS).optimize(
            MaxEval(MAX_EVALUATIONS),
            ObjectiveFunction { point -> fitError(point, control, samples) },
            GoalType.MINIMIZE,
            InitialGuess(start),
            SimpleBounds(LOWER, UPPER),
        ).point
    }

    private fun cubicBezier(t: Double, p0: DoubleArray, p1: DoubleArray, p2: DoubleArray, p3: DoubleArray): DoubleArray =
        DoubleArray(3) { i ->
            (1.0 - t).pow(3.0) * p0[i] +
                3.0 * (1.0 - t).pow(2.0) * t * p1[i] +
                3.0 * (1.0 - t) * t.pow(2.0) * p2[i] +
                t.pow(3.0) * p3[i]
        }

    private fun fitError(point: DoubleArray, control: DoubleArray, samples: Array<DoubleArray>): Double {
        val origin = doubleArrayOf(0.0, 0.0, 0.0)
        val end = doubleArrayOf(point[0], point[1], point[2])
        val aboveEnd = doubleArrayOf(end[0], end[1] + 3.0, end[2])
        val step = point[3] / 5.0 / samples.size
        var error = 0.0
        for (i in samples.indices) {
            val onCurve = cubicBezier((i + 1) * step, origin, control, aboveEnd, end)
            for (j in onCurve.indices) {
                val d = onCurve[j] - samples[i][j]
                error += d * d
            }
        }
        return error
    }
}
