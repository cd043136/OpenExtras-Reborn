package dev.cd.openextras_reborn.common.data

/** A name with a value, sorted highest value first. Ported from OpenExtras common.data.NamedValue. */
class NamedValue(private val name: String, private val value: Double) : Comparable<NamedValue> {
    override fun compareTo(other: NamedValue): Int = ((other.value - value) * 1000.0).toInt()

    fun getName(): String = name
}
