package dev.cd.openextras_reborn.common.data

import java.util.Objects

/**
 * A profile weight broken down into "key: value" lines, ordered by total, heaviest first.
 *
 * Ported from OpenExtras common.data.WeightBreakdown.
 */
class WeightBreakdown : Comparable<WeightBreakdown> {
    private val entries: MutableMap<String, String> = HashMap()
    private var totalText = "0.000"
    private var total = 0.0
    private val id: Int = nextId++

    fun parseLine(text: String) {
        val entry = KeyValueEntry.parse(text) ?: return
        if (text.startsWith("Total")) {
            totalText = entry.value!!
            total = totalText.toDouble()
            return
        }
        entries[entry.key] = entry.value!!
    }

    override fun compareTo(other: WeightBreakdown): Int = (-(total - other.total)).toInt()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeightBreakdown) return false
        return other.total.compareTo(total) == 0 && id == other.id && entries == other.entries && totalText == other.totalText
    }

    override fun hashCode(): Int = Objects.hash(entries, totalText, total, id)

    fun getEntries(): MutableMap<String, String> = entries

    fun getTotalText(): String = totalText

    fun getTotal(): Double = total

    fun getId(): Int = id

    private companion object {
        var nextId = 0
    }
}
