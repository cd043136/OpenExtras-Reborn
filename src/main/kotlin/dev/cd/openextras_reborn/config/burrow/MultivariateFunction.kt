package dev.cd.openextras_reborn.config.burrow

/** Ported from OpenExtras config.burrow.MultivariateFunction. */
fun interface MultivariateFunction {
    fun value(point: DoubleArray): Double
}
