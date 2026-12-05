package dev.cd.openextras_reborn.config.burrow

import org.apache.commons.math3.util.Incrementor

/** Too many objective evaluations. Ported from OpenExtras config.burrow.MaxEvalCallback. */
internal class MaxEvalCallback : Incrementor.MaxCountExceededCallback {
    override fun trigger(maxCount: Int) {
        throw RuntimeException()
    }
}
