package dev.cd.openextras_reborn.common.util

import kotlin.math.max
import kotlin.math.min

/**
 * Jaro-Winkler similarity between two strings (1.0 = equal), used to match names loosely.
 *
 * Ported from OpenExtras common.util.JaroWinklerSimilarity.
 */
object JaroWinklerSimilarity {
    private const val DEFAULT_THRESHOLD = 0.7
    private const val JW_COEFFICIENT = 0.1

    @JvmStatic
    fun getThreshold(): Double = DEFAULT_THRESHOLD

    @JvmStatic
    fun similarity(first: String, second: String): Double {
        if (first == second) return 1.0
        val m = matches(first, second)
        val matches = m[0].toFloat()
        if (matches == 0f) return 0.0
        val jaro = ((matches / first.length + matches / second.length + (matches - m[1]) / matches) / 3f).toDouble()
        return if (jaro > getThreshold()) jaro + min(JW_COEFFICIENT, 1.0 / m[3]) * m[2] * (1.0 - jaro) else jaro
    }

    @JvmStatic
    fun distance(first: String, second: String): Double = 1.0 - similarity(first, second)

    /** [matches, transpositions / 2, common prefix length, longer length]. */
    private fun matches(first: String, second: String): IntArray {
        val longer: String
        val shorter: String
        if (first.length > second.length) {
            longer = first
            shorter = second
        } else {
            longer = second
            shorter = first
        }
        val range = max(longer.length / 2 - 1, 0)
        val matchIndexes = IntArray(shorter.length) { -1 }
        val matchFlags = BooleanArray(longer.length)
        var matches = 0
        for (i in shorter.indices) {
            val c = shorter[i]
            for (j in max(i - range, 0) until min(i + range + 1, longer.length)) {
                if (!matchFlags[j] && c == longer[j]) {
                    matchIndexes[i] = j
                    matchFlags[j] = true
                    matches++
                    break
                }
            }
        }
        val ms1 = CharArray(matches)
        val ms2 = CharArray(matches)
        var si = 0
        for (i in shorter.indices) {
            if (matchIndexes[i] != -1) ms1[si++] = shorter[i]
        }
        si = 0
        for (i in longer.indices) {
            if (matchFlags[i]) ms2[si++] = longer[i]
        }
        var transpositions = 0
        for (i in ms1.indices) {
            if (ms1[i] != ms2[i]) transpositions++
        }
        var prefix = 0
        for (i in shorter.indices) {
            if (first[i] == second[i]) prefix++ else break
        }
        return intArrayOf(matches, transpositions / 2, prefix, longer.length)
    }
}
