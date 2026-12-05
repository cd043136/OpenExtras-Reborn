package dev.cd.openextras_reborn.config.burrow

/**
 * Adds the start point and bounds. The bounds are fixed: x, y and z free, the curve length
 * (fourth parameter) between 0 and 5.
 *
 * Ported from OpenExtras config.burrow.BaseMultivariateOptimizer.
 */
abstract class BaseMultivariateOptimizer<PAIR> protected constructor() : BaseOptimizer<PAIR>() {
    private var start: DoubleArray? = null
    private var lowerBound: DoubleArray? = null
    private var upperBound: DoubleArray? = null

    override fun parseOptimizationData(vararg optimizationData: OptimizationData) {
        super.parseOptimizationData(*optimizationData)
        lowerBound = doubleArrayOf(-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, 0.0)
        upperBound = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, 5.0)
        for (data in optimizationData) {
            if (data is InitialGuess) start = data.getInitialGuess()
        }
        checkParameters()
    }

    fun getStartPoint(): DoubleArray? = start?.clone()

    fun getLowerBound(): DoubleArray? = lowerBound?.clone()

    fun getUpperBound(): DoubleArray? = upperBound?.clone()

    private fun checkParameters() {
        val start = start ?: return
        val length = start.size
        lowerBound?.let { lower ->
            if (lower.size != length) throw RuntimeException()
            for (i in 0 until length) {
                if (start[i] < lower[i]) throw RuntimeException()
            }
        }
        val upper = upperBound ?: return
        if (upper.size != length) throw RuntimeException()
        for (i in 0 until length) {
            if (start[i] > upper[i]) throw RuntimeException()
        }
    }
}
