package dev.cd.openextras_reborn.config.burrow

/** Adds the objective function (from a [BezierFitObjective]). Ported from OpenExtras config.burrow.MultivariateOptimizer. */
abstract class MultivariateOptimizer protected constructor() : BaseMultivariateOptimizer<PointValuePair>() {
    private var function: MultivariateFunction? = null

    fun optimizeWith(vararg optimizationData: OptimizationData): PointValuePair = super.optimize(*optimizationData)

    override fun parseOptimizationData(vararg optimizationData: OptimizationData) {
        super.parseOptimizationData(*optimizationData)
        for (data in optimizationData) {
            if (data is BezierFitObjective) function = data.getObjectiveFunction()
        }
    }

    fun computeObjectiveValue(point: DoubleArray): Double {
        incrementEvaluationCount()
        return function!!.value(point)
    }
}
