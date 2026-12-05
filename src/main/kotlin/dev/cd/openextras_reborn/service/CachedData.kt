package dev.cd.openextras_reborn.service

import dev.cd.openextras_reborn.common.data.BestiaryMob
import dev.cd.openextras_reborn.common.data.BestiaryProgress
import dev.cd.openextras_reborn.common.data.BestiaryUtils
import dev.cd.openextras_reborn.common.data.FarmingToolCounter
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.waypoint.CrystalNucleusWaypoint
import dev.cd.openextras_reborn.common.util.LegacyItems
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.ResolvableProfile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64

/**
 * What the mod keeps between features at runtime: counts from the profile, the storage cache
 * (backpacks and ender chest pages), custom skulls, the quiver. [loadAll] fills it from the
 * settings once they are read.
 *
 * Ported from OpenExtras service.CachedData.
 */
object CachedData {
    var oresMined = 0
    var seaCreaturesKilled = 0
    var streamHideTag = ""
    var streamHideEnabled = false
    var customArmorColors: MutableList<KeyValueEntry> = ArrayList()
    var farmingCounter: FarmingToolCounter? = null

    /** Ender chest pages by number (from 1); the slots are null where empty. */
    val enderChestPages: MutableMap<Int, Array<ItemStack?>> = HashMap()

    /** Backpack contents by the backpack's item UUID. */
    val backpackContents: MutableMap<String, Array<ItemStack?>> = HashMap()
    val storageKeys: MutableList<String> = ArrayList()

    /** The backpack item UUID in each Storage slot ("1" to "18"). */
    val backpackSlotIds: MutableMap<String, String> = HashMap()

    var customSkullsByUuid: Map<String, ResolvableProfile> = HashMap()
    var customSkullsByTexture: Map<String, ResolvableProfile> = HashMap()
    var customSkullsByName: Map<String, ResolvableProfile> = HashMap()

    /** Arrows in the quiver by item id. */
    var quiverArrows: MutableMap<String, Int> = HashMap()

    // TODO(port-link): the cosmetics fields (options, selections, their JSON) come with the cosmetics port.

    fun loadAll() {
        loadCustomSkulls()
        loadStorageCache()
        loadMiningWaypointPresets()
        loadBestiaryTracking()
        OerConfig.autoDungeonSplitFloor = OerConfig.editCustomSplitFloor
    }

    fun loadCustomSkulls() {
        customSkullsByUuid = skullsOf(OerConfig.customUuidSkull)
        customSkullsByTexture = skullsOf(OerConfig.customGenericSkull)
        customSkullsByName = skullsOf(OerConfig.customPetSkull)
    }

    private fun skullsOf(entries: List<KeyValueEntry>): Map<String, ResolvableProfile> =
        entries.associate { it.key to Utils.createSkullOwnerTag(it.value ?: "") }

    private fun loadStorageCache() {
        backpackContents.clear()
        storageKeys.clear()
        for (entry in OerConfig.backpackCache) {
            backpackContents[entry.key] = decodeItemList(entry.value ?: "").toTypedArray()
            storageKeys.add(entry.key)
        }
        if (!OerConfig.cacheBackpackData) OerConfig.backpackCache.clear()
        backpackSlotIds.clear()
        for (entry in OerConfig.backpackSlots) {
            backpackSlotIds[entry.key] = entry.value ?: continue
        }
    }

    private fun loadMiningWaypointPresets() {
        if (OerConfig.hollowWaypoints.isEmpty()) {
            CrystalNucleusWaypoint.entries.forEach { OerConfig.hollowWaypoints.add(KeyValueEntry(it)) }
        }
        // TODO(port-link): WaypointFeatures.crystalHollowWaypoints and MiningFeatures.crystalsFound
        //  (features): clear the waypoints and add one per hollowWaypoints entry; an entry whose key
        //  names Jungle Temple, Mines of Divan, Lost Precursor City, Khazad-dûm, Fairy Grotto or
        //  Goblin Queen's Den marks that crystal (0-5) found; then keep only the custom, enabled
        //  waypoints.
    }

    private fun loadBestiaryTracking() {
        BestiaryUtils.PROGRESS_BY_MOB.clear()
        for (family in OerConfig.bestiaryFamilies) {
            val mob = BestiaryMob.fromApiId(family) ?: continue
            BestiaryUtils.PROGRESS_BY_MOB[mob.apiId] = BestiaryProgress(0, 0, 0, mob)
        }
    }

    /**
     * The items as Base64 gzipped NBT for the storage cache. As in OpenExtras, items without any
     * data of their own are written as empty slots.
     */
    fun encodeItems(items: Array<ItemStack?>): String {
        val list = ListTag()
        for (stack in items) {
            list.add(if (stack == null || stack.componentsPatch.isEmpty) CompoundTag() else LegacyItems.toTag(stack))
        }
        val root = CompoundTag()
        root.put("i", list)
        root.putInt("DataVersion", LegacyItems.currentDataVersion)
        return encodeNbt(root)
    }

    /** Items written by [encodeItems], or in 1.8.9's format (no data version); null where empty. */
    fun decodeItemList(text: String): List<ItemStack?> {
        val root = decodeNbt(text)
        val list = root.get("i") as? ListTag ?: return emptyList()
        val version = root.getIntOr("DataVersion", LegacyItems.LEGACY_DATA_VERSION)
        return List(list.size) { LegacyItems.fromTag(list.getCompoundOrEmpty(it), version).takeUnless { stack -> stack.isEmpty } }
    }

    /** Base64 gzipped NBT, as the Hypixel API sends item data; an empty tag if it can't be read. */
    fun decodeNbt(text: String): CompoundTag = try {
        NbtIo.readCompressed(ByteArrayInputStream(Base64.getMimeDecoder().decode(text)), NbtAccounter.unlimitedHeap())
    } catch (_: IOException) {
        CompoundTag()
    } catch (_: IllegalArgumentException) {
        CompoundTag()
    }

    private fun encodeNbt(tag: CompoundTag): String = try {
        val out = ByteArrayOutputStream()
        NbtIo.writeCompressed(tag, out)
        Base64.getEncoder().encodeToString(out.toByteArray())
    } catch (_: IOException) {
        ""
    }
}
