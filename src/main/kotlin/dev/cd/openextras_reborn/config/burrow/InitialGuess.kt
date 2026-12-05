package dev.cd.openextras_reborn.config.burrow

/** The optimiser's start point. Ported from OpenExtras config.burrow.InitialGuess. */
class InitialGuess(init: DoubleArray) : OptimizationData {
    private val init: DoubleArray = init.clone()

    fun getInitialGuess(): DoubleArray = init.clone()
}
