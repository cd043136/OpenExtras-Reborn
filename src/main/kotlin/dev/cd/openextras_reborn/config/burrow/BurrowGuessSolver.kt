package dev.cd.openextras_reborn.config.burrow

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.skills.combat.DianaHelper
import net.minecraft.client.Minecraft
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Guesses where a particle trail (the Ancestral Spade's or the Egglocator's) ends by fitting a
 * Bézier curve to it on a background thread.
 *
 * The fit starts from [lookupStart], which OpenExtras got from a remote lookup it no longer makes,
 * so it is always null and every guess ends in "Guess too far! Try again.", as in OpenExtras.
 *
 * Ported from OpenExtras config.burrow.BurrowGuessSolver.
 */
object BurrowGuessSolver {
    // TODO(port): no source for the trail's start direction is left; the fit below never runs.
    private var lookupStart: DoubleArray? = null

    /** Where the trail started; guesses are relative to it. */
    @Volatile var offset: DoubleArray? = null

    /** The spade's guess, shown as a waypoint. */
    @Volatile var burrowGuess: DoubleArray? = null

    /** The Egglocator's guess. */
    @Volatile var otherGuess: DoubleArray? = null

    /** Warns about a steep look: over 10° with Faster Diana Waypoint, else over 5°. */
    fun requestDianaLookup() {
        val pitch = abs(Minecraft.getInstance().player?.xRot ?: return)
        if (pitch > if (OerConfig.fasterDianaWaypoint) 10f else 5f) {
            ChatUtils.sendError("This guess may be inaccurate! Try looking more horizontal.")
        }
        lookupStart = null
    }

    /** Warns about a look steeper than 20°. */
    fun requestEggLookup() {
        val pitch = abs(Minecraft.getInstance().player?.xRot ?: return)
        if (pitch > 20f) ChatUtils.sendError("This guess may be inaccurate! Try looking more horizontal.")
        lookupStart = null
    }

    /**
     * Fits [offsets] (trail points relative to [offset]) on a new thread, starting from ten times
     * the last point, kept within √500 of the start. The result goes to [burrowGuess] (then the
     * nearest warp is found) or, if not [isBurrow], to [otherGuess].
     */
    fun solveFromParticles(offsets: List<DoubleArray>, isBurrow: Boolean) {
        val samples = Array(offsets.size) { offsets[it].copyOf(3) }
        val last = samples[samples.size - 1]
        val start = doubleArrayOf(last[0] * 10.0, last[1] * 10.0, last[2] * 10.0)
        val lengthSq = start.sumOf { it * it }
        if (lengthSq > 500.0) {
            val shrink = sqrt(500.0 / lengthSq)
            for (i in 0..2) start[i] *= shrink
        }
        Thread {
            try {
                val guess = fitCurve(start, samples)
                val origin = offset!!
                for (i in 0..2) guess[i] += origin[i]
                if (isBurrow) {
                    burrowGuess = guess
                    DianaHelper.findNearestWarp()
                } else {
                    otherGuess = guess
                }
            } catch (_: Exception) {
                ChatUtils.sendError("Guess too far! Try again.")
            }
        }.start()
    }

    private fun fitCurve(start: DoubleArray, samples: Array<DoubleArray>): DoubleArray {
        val direction = lookupStart ?: throw IllegalStateException("No trail direction")
        val point = BezierCurveFit.fit(direction, samples, doubleArrayOf(start[0], start[1], start[2], 5.0))
        return doubleArrayOf(point[0], point[1], point[2])
    }
}
