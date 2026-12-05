package dev.cd.openextras_reborn.common.util

import net.minecraft.core.HolderLookup
import net.minecraft.data.registries.VanillaRegistries
import com.mojang.serialization.Dynamic
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemLore
import org.slf4j.LoggerFactory

/**
 * Turns 1.8.9 item NBT (as the Hypixel API and SkyBlock's item data still send it) into 26.3
 * items, through vanilla's data fixers from their first schema. Names and lore stay legacy `§`
 * text in 1.8.9 data and become styled components here; the SkyBlock data (`ExtraAttributes`)
 * becomes the item's custom data, as on the live server.
 *
 * Items the mod saves itself (the storage cache) are written in this version's format with its
 * data version, and read back through the same fixers.
 *
 * TODO(port): not checked in game yet (skulls, potions, leather colours).
 */
object LegacyItems {
    const val LEGACY_DATA_VERSION = 99

    private val logger = LoggerFactory.getLogger("OpenExtras Reborn")

    val currentDataVersion: Int
        get() = SharedConstants.getCurrentVersion().dataVersion().version()

    /** The item, or an empty stack if it can't be read or no world is loaded. */
    fun fromLegacyTag(tag: CompoundTag): ItemStack {
        val stack = parse(tag, LEGACY_DATA_VERSION)
        if (stack.isEmpty) return stack
        stack.get(DataComponents.CUSTOM_NAME)?.let { stack.set(DataComponents.CUSTOM_NAME, TextCompat.fromLegacy(it.string)) }
        stack.get(DataComponents.LORE)?.let { lore ->
            stack.set(DataComponents.LORE, ItemLore(lore.lines().map { TextCompat.fromLegacy(it.string) }))
        }
        stack.get(DataComponents.CUSTOM_DATA)?.let { data ->
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data.copyTag().getCompoundOrEmpty("ExtraAttributes")))
        }
        return stack
    }

    /** An item saved by [toTag] under [dataVersion] (1.8.9 data if it is [LEGACY_DATA_VERSION]). */
    fun fromTag(tag: CompoundTag, dataVersion: Int): ItemStack =
        if (dataVersion == LEGACY_DATA_VERSION) fromLegacyTag(tag) else parse(tag, dataVersion)

    /**
     * The server's registries, or vanilla's own before joining one (the storage cache is read at
     * start, as in OpenExtras).
     */
    private val registries: HolderLookup.Provider
        get() = Minecraft.getInstance().connection?.registryAccess() ?: vanillaRegistries

    private val vanillaRegistries: HolderLookup.Provider by lazy { VanillaRegistries.createWorldLookup() }

    /** The item in this version's format. */
    fun toTag(stack: ItemStack): CompoundTag {
        if (stack.isEmpty) return CompoundTag()
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
            .resultOrPartial { logger.warn("Could not save an item: {}", it) }
            .orElse(null) as? CompoundTag ?: CompoundTag()
    }

    private fun parse(tag: CompoundTag, dataVersion: Int): ItemStack {
        if (tag.isEmpty) return ItemStack.EMPTY
        val fixed = DataFixers.getDataFixer().update(
            References.ITEM_STACK,
            Dynamic(registries.createSerializationContext(NbtOps.INSTANCE), tag),
            dataVersion,
            currentDataVersion,
        )
        return ItemStack.OPTIONAL_CODEC.parse(fixed)
            .resultOrPartial { logger.warn("Could not read an item: {}", it) }
            .orElse(ItemStack.EMPTY)
    }
}
