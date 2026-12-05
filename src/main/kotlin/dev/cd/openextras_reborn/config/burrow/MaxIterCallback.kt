package dev.cd.openextras_reborn.config.burrow

import org.apache.commons.math3.util.Incrementor

/** Too many iterations. Ported from OpenExtras config.burrow.MaxIterCallback. */
internal class MaxIterCallback : Incrementor.MaxCountExceededCallback {
    override fun trigger(maxCount: Int) {
        throw RuntimeException()
    }
}
