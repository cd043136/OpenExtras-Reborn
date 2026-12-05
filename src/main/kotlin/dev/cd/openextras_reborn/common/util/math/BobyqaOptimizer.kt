package dev.cd.openextras_reborn.common.util.math

import dev.cd.openextras_reborn.config.burrow.MultivariateOptimizer
import dev.cd.openextras_reborn.config.burrow.PointValuePair
import org.apache.commons.math3.optim.InitialGuess
import org.apache.commons.math3.optim.MaxEval
import org.apache.commons.math3.optim.SimpleBounds
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType
import org.apache.commons.math3.optim.nonlinear.scalar.ObjectiveFunction
import org.apache.commons.math3.optim.nonlinear.scalar.noderiv.BOBYQAOptimizer

/**
 * Powell's BOBYQA (bound-constrained optimisation by quadratic approximation), minimising.
 *
 * OpenExtras carried its own copy of Apache Commons Math 3.6.1's `BOBYQAOptimizer` (with its
 * `PathIsExploredException`), fitted to OpenExtras's optimiser classes. This runs Apache's own
 * class from the same library version instead; the objective still goes through
 * [computeObjectiveValue], so the evaluation limit of [MultivariateOptimizer] applies.
 *
 * Apache Commons Math is licensed under the Apache License, Version 2.0.
 *
 * Ported from OpenExtras common.util.math.BobyqaOptimizer and PathIsExploredException.
 */
class BobyqaOptimizer(
    private val numberOfInterpolationPoints: Int,
    private val initialTrustRegionRadius: Double = DEFAULT_INITIAL_RADIUS,
    private val stoppingTrustRegionRadius: Double = DEFAULT_STOPPING_RADIUS,
) : MultivariateOptimizer() {
    override fun doOptimize(): PointValuePair {
        val lower = getLowerBound()
        val upper = getUpperBound()
        val start = getStartPoint()
        val optimizer = BOBYQAOptimizer(numberOfInterpolationPoints, initialTrustRegionRadius, stoppingTrustRegionRadius)
        val result = optimizer.optimize(
            // OpenExtras's own counter (in computeObjectiveValue) stops the run first.
            MaxEval(Int.MAX_VALUE),
            ObjectiveFunction { point -> computeObjectiveValue(point) },
            GoalType.MINIMIZE,
            InitialGuess(start),
            SimpleBounds(lower, upper),
        )
        return PointValuePair(result.pointRef, result.value)
    }

    companion object {
        const val MINIMUM_PROBLEM_DIMENSION = 2
        const val DEFAULT_INITIAL_RADIUS = 10.0
        const val DEFAULT_STOPPING_RADIUS = 1.0E-8
    }
}
