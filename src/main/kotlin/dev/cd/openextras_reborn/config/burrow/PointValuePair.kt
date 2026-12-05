package dev.cd.openextras_reborn.config.burrow

import dev.cd.openextras_reborn.common.util.math.Pair

/**
 * A point and the objective's value there. OpenExtras also made it serialisable (through a
 * `PointValuePairData` stand-in); nothing serialised it, so that is left out.
 *
 * Ported from OpenExtras config.burrow.PointValuePair.
 */
class PointValuePair(point: DoubleArray?, value: Double, copyArray: Boolean = true) :
    Pair<DoubleArray?, Double>(if (copyArray) point?.clone() else point, value) {
    fun getPoint(): DoubleArray? = getKey()?.clone()

    fun getPointRef(): DoubleArray? = getKey()
}
