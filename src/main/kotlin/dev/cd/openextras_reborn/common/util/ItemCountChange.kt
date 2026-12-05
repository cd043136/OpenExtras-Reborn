package dev.cd.openextras_reborn.common.util

/** A change in how many of one item the player holds. Ported from OpenExtras common.util.ItemCountChange. */
class ItemCountChange(private val itemName: String, private var amount: Int) {
    @JvmField
    var timestamp: Long = System.currentTimeMillis()

    fun addAmount(amount: Int) {
        this.amount += amount
    }

    fun getItemName(): String = itemName

    fun getAmount(): Int = amount
}
