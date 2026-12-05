package dev.cd.openextras_reborn.common.util.math

/** Two values. Ported from OpenExtras common.util.math.Pair. */
open class Pair<K, V>(private val key: K, private val value: V) {
    constructor(pair: Pair<out K, out V>) : this(pair.getKey(), pair.getValue())

    fun getKey(): K = key

    fun getValue(): V = value

    fun getFirst(): K = key

    fun getSecond(): V = value

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Pair<*, *>) return false
        return key == other.key && value == other.value
    }

    override fun hashCode(): Int {
        val k = key?.hashCode() ?: 0
        val v = value?.hashCode() ?: 0
        return (37 * k + v) xor (v ushr 16)
    }

    override fun toString(): String = "[" + getKey() + ", " + getValue() + "]"

    companion object {
        @JvmStatic
        fun <K, V> create(key: K, value: V): Pair<K, V> = Pair(key, value)
    }
}
