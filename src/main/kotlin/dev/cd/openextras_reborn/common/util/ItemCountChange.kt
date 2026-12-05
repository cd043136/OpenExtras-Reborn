package dev.cd.openextras_reborn.common.util

/** A change in how many of one item the player holds. Ported from OpenExtras common.util.ItemCountChange. */
class ItemCountChange(val itemName: String, amount: Int) {
    var amount: Int = amount
        private set

    var timestamp: Long = System.currentTimeMillis()

    fun addAmount(amount: Int) {
        this.amount += amount
    }
}
