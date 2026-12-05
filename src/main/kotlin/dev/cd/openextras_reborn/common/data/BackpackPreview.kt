package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.LegacyItems
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.world.item.ItemStack
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.regex.Pattern

/**
 * Backpack contents for the hover preview: from the storage cache (also behind Storage menu
 * shortcuts) when storage previews are on, otherwise from the backpack's own item data.
 *
 * Ported from OpenExtras common.data.BackpackPreview.
 */
object BackpackPreview {
    private val BACKPACK_ID_PATTERN: Pattern = Pattern.compile("([A-Z]+)_BACKPACK")

    var previewFrozen = false

    fun isBackpack(stack: ItemStack?): Boolean {
        if (stack == null) return false
        if (Utils.getSkyblockId(stack).contains("BACKPACK")) return true
        val lore = Utils.getLore(stack)
        return lore.isNotEmpty() && lore[0].contains("Backpack")
    }

    fun isStorageShortcut(stack: ItemStack?): Boolean = stack != null && Utils.getSkyblockId(stack) == "STORAGE_SHORTCUT"

    /** The slots (null: empty), or null if [stack] isn't a backpack with known contents. */
    fun getContents(stack: ItemStack?): Array<ItemStack?>? {
        if (stack == null) return null
        val skyblockId = Utils.getSkyblockId(stack)
        if (skyblockId.isEmpty()) return null
        if (OerConfig.showStoragePreviews) {
            backpackContents[Utils.getItemUuid(stack)]?.let { return it }
            if (isStorageShortcut(stack)) {
                val extra = Utils.getExtraAttributes(stack)
                if (extra != null && extra.contains("shortcut_slot")) {
                    val slotId = backpackSlotIds[(extra.getIntOr("shortcut_slot", 0) + 1).toString()]
                    slotId?.let { backpackContents[it] }?.let { return it }
                }
            }
        }
        val tag = Utils.getExtraAttributes(stack) ?: CompoundTag()
        val matcher = BACKPACK_ID_PATTERN.matcher(skyblockId)
        if (!matcher.matches()) return null
        val data = tag.keySet()
            .firstOrNull { it.endsWith("backpack_data") || it == "new_year_cake_bag_data" }
            ?.let { tag.getByteArray(it).orElse(null) }
        // Jumbo backpacks start at 0 slots and take the stored item count.
        var size = when (matcher.group(1)) {
            "SMALL" -> 9
            "MEDIUM" -> 18
            "LARGE" -> 27
            "GREATER" -> 36
            else -> 0
        }
        var stacks = arrayOfNulls<ItemStack>(size)
        if (data != null) {
            val items = try {
                NbtIo.readCompressed(ByteArrayInputStream(data), NbtAccounter.unlimitedHeap()).getListOrEmpty("i")
            } catch (_: IOException) {
                return null
            }
            if (items.size > size) {
                size = items.size
                stacks = arrayOfNulls(size)
            }
            for (i in 0 until size) {
                val item = items.getCompoundOrEmpty(i)
                // 1.8.9 sent Enchanted Potatoes as the potato crop block (142), which has no item.
                if (item.getShortOr("id", 0).toInt() == 142 &&
                    item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes").getStringOr("id", "") == "ENCHANTED_POTATO"
                ) {
                    item.putShort("id", 392)
                }
                stacks[i] = LegacyItems.fromLegacyTag(item).takeUnless { it.isEmpty }
            }
        }
        return stacks
    }

    /** Copies the storage cache into the settings (backpackCache, backpackSlots) and saves them. */
    fun reloadBackpackSlots() {
        OerConfig.backpackCache.clear()
        for ((id, contents) in backpackContents) {
            OerConfig.backpackCache.add(KeyValueEntry(id, encodeItems(contents)))
        }
        OerConfig.backpackSlots.clear()
        backpackSlotIds.forEach { (slot, id) -> OerConfig.backpackSlots.add(KeyValueEntry(slot, id)) }
        saveConfig()
    }

    // TODO(port-link): CachedData.backpackContents / backpackSlotIds (service).
    private val backpackContents: MutableMap<String, Array<ItemStack?>> = HashMap()
    private val backpackSlotIds: MutableMap<String, String> = HashMap()

    // TODO(port-link): HypixelApi.encodeItems (service).
    @Suppress("UNUSED_PARAMETER")
    private fun encodeItems(contents: Array<ItemStack?>): String = ""

    // TODO(port-link): the mod object's configManager.save() (Phase 2).
    private fun saveConfig() {}
}
