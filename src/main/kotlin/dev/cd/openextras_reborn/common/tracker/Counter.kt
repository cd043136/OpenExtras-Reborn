package dev.cd.openextras_reborn.common.tracker

/** A mutable count. Ported from OpenExtras common.tracker.Counter. */
class Counter(var value: Int) {
    fun add(amount: Int) {
        value += amount
    }
}
