package dev.cd.openextras_reborn.common.util

/**
 * Sorts `"<index>:<text>"` strings by their leading index (a selection sort, as in OpenExtras).
 *
 * Ported from OpenExtras common.util.IndexedStringSorter.
 */
class IndexedStringSorter {
    /** Integer indices; a malformed entry throws. */
    fun sortByLeadingIndex(texts: ArrayList<String>): Array<String> {
        val result = texts.toTypedArray()
        for (i in 0 until result.size - 1) {
            var min = i
            for (j in i + 1 until result.size) {
                if (leadingInt(result[j]) < leadingInt(result[min])) min = j
            }
            swap(result, min, i)
        }
        return result
    }

    /**
     * Decimal indices. An entry whose index doesn't parse is renamed to index 0 and moved to the
     * front of what is left; a missing ':' throws, as in OpenExtras.
     */
    fun sortByLeadingIndexSafe(texts: ArrayList<String>): Array<String> {
        val result = texts.toTypedArray()
        try {
            for (i in 0 until result.size - 1) {
                var min = i
                for (j in i + 1 until result.size) {
                    try {
                        if (leadingDouble(result[j]) - leadingDouble(result[min]) < 0.0) min = j
                    } catch (_: NumberFormatException) {
                        min = j
                        result[j] = SEPARATOR + result[j].substring(result[j].indexOf(":") + 1)
                    }
                }
                swap(result, min, i)
            }
        } catch (_: NullPointerException) {
        }
        return result
    }

    private fun leadingInt(text: String): Int = text.substring(0, text.indexOf(":")).toInt()

    private fun leadingDouble(text: String): Double = text.substring(0, text.indexOf(":")).toDouble()

    private fun swap(array: Array<String>, a: Int, b: Int) {
        val tmp = array[a]
        array[a] = array[b]
        array[b] = tmp
    }

    private companion object {
        const val SEPARATOR = "0:"
    }
}
