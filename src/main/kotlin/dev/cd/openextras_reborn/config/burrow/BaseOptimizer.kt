package dev.cd.openextras_reborn.config.burrow

import org.apache.commons.math3.util.Incrementor

/**
 * Counts evaluations and iterations around [doOptimize]; at most 100000 evaluations per run.
 *
 * Ported from OpenExtras config.burrow.BaseOptimizer (a cut-down Apache Commons Math optimiser base).
 */
@Suppress("DEPRECATION") // Incrementor, as OpenExtras used it
abstract class BaseOptimizer<PAIR> protected constructor(maxEvaluations: Int, maxIterations: Int) {
    protected val evaluations = Incrementor(maxEvaluations, MaxEvalCallback())
    protected val iterations = Incrementor(maxIterations, MaxIterCallback())

    protected constructor() : this(0, Int.MAX_VALUE)

    fun getMaxEvaluations(): Int = evaluations.maximalCount

    fun getEvaluations(): Int = evaluations.count

    fun getMaxIterations(): Int = iterations.maximalCount

    fun getIterations(): Int = iterations.count

    open fun optimize(vararg optimizationData: OptimizationData): PAIR {
        parseOptimizationData(*optimizationData)
        evaluations.resetCount()
        iterations.resetCount()
        return doOptimize()
    }

    fun optimizeAgain(): PAIR {
        evaluations.resetCount()
        iterations.resetCount()
        return doOptimize()
    }

    protected abstract fun doOptimize(): PAIR

    protected fun incrementEvaluationCount() {
        evaluations.incrementCount()
    }

    protected fun incrementIterationCount() {
        iterations.incrementCount()
    }

    protected open fun parseOptimizationData(vararg optimizationData: OptimizationData) {
        evaluations.maximalCount = 100000
    }
}
