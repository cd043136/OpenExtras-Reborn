package dev.cd.openextras_reborn.common.util

import com.google.common.collect.ArrayListMultimap
import com.google.common.collect.Multimap
import net.minecraft.world.item.ItemStack

/**
 * Compares the player's inventory between updates and collects how many of each item (by display
 * name) came in or went out. The last hotbar slot (the SkyBlock menu) is ignored.
 *
 * Ported from OpenExtras common.util.InventoryChangeTracker.
 */
object InventoryChangeTracker {
    private const val HOTBAR_SIZE = 8

    private var previousInventory: List<ItemStack?>? = null

    var changes: Multimap<String, ItemCountChange> = ArrayListMultimap.create()
        private set

    /** Empty stacks become null, as in 1.8.9. */
    private fun copyInventory(stacks: List<ItemStack>): List<ItemStack?> =
        stacks.map { if (it.isEmpty) null else it.copy() }

    fun clearChanges() {
        changes = ArrayListMultimap.create()
    }

    /** [stacks] is the main inventory (hotbar first), as 1.8.9's `mainInventory`. */
    fun updateInventory(stacks: List<ItemStack>) {
        val current = copyInventory(stacks)
        val previous = previousInventory
        if (previous != null) {
            val before = HashMap<String, Int>()
            val after = HashMap<String, Int>()
            for (i in current.indices) {
                if (i == HOTBAR_SIZE) continue
                previous.getOrNull(i)?.let { before.merge(displayName(it), it.count, Int::plus) }
                current[i]?.let { after.merge(displayName(it), it.count, Int::plus) }
            }
            val newChanges = ArrayList<ItemCountChange>()
            val names = HashSet(before.keys)
            names.addAll(after.keys)
            for (name in names) {
                val diff = after.getOrDefault(name, 0) - before.getOrDefault(name, 0)
                if (diff != 0) newChanges.add(ItemCountChange(name, diff))
            }
            for (change in newChanges) {
                val existing = changes.get(change.itemName)
                if (existing.isEmpty()) {
                    changes.put(change.itemName, change)
                    continue
                }
                // Fold into every earlier change of the same sign.
                var merged = false
                for (old in existing) {
                    if ((change.amount < 0 && old.amount < 0) || (change.amount > 0 && old.amount > 0)) {
                        old.addAmount(change.amount)
                        merged = true
                    }
                }
                if (!merged) changes.put(change.itemName, change)
            }
        }
        previousInventory = current
    }

    fun resetPreviousInventory() {
        previousInventory = null
    }

    /** 1.8.9 `ItemStack.getDisplayName`: the name with its `§` codes. */
    private fun displayName(stack: ItemStack): String = stack.hoverName.legacyText
}
