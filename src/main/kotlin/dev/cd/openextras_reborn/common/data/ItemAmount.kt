package dev.cd.openextras_reborn.common.data

import java.util.Objects

/** An item name with an amount; equal by name only. Ported from OpenExtras common.data.ItemAmount. */
class ItemAmount(@JvmField val name: String, @JvmField val amount: Int) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ItemAmount) return false
        return name == other.name
    }

    override fun hashCode(): Int = Objects.hash(name)
}
