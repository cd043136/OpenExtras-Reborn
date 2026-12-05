package dev.cd.openextras_reborn.common.util

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.Rarity

/**
 * One entry of Hypixel's item list. Creating it files it under [ITEMS_BY_ID] (and the skull and
 * museum tables).
 *
 * Ported from OpenExtras common.util.SkyblockItem.
 */
class SkyblockItem(json: JsonObject) {
    @JvmField var material: String = ""
    @JvmField var name: String = ""
    @JvmField var skin: String = ""
    @JvmField var rarity: Rarity? = Rarity.COMMON
    @JvmField val skyblockId: String = json.get("id").asString
    @JvmField var npcSellPrice: Double = 0.0
    private val skullItem: Boolean
    @JvmField var crimsonEssence: Int = 0

    init {
        if (json.has("material")) material = json.get("material").asString
        skullItem = material == "SKULL_ITEM"
        if (skullItem) {
            SKULL_ITEMS_BY_ID[skyblockId] = this
            if (json.has("skin")) skin = json.get("skin").asString
        }
        if (json.has("tier")) rarity = Rarity.fromName(json.get("tier").asString)
        if (json.has("name")) name = json.get("name").asString
        if (json.has("npc_sell_price")) npcSellPrice = json.get("npc_sell_price").asDouble
        if (json.has("museum") && json.get("museum").asBoolean) MUSEUM_SPECIAL_IDS.add(skyblockId)
        if (json.has("salvages")) {
            for (salvage in json.get("salvages").asJsonArray) {
                val entry = salvage.asJsonObject
                if (entry.has("essence_type") && entry.get("essence_type").asString == "CRIMSON") {
                    crimsonEssence = entry.get("amount").asInt
                }
            }
        }
        ITEMS_BY_ID[skyblockId] = this
    }

    override fun toString(): String =
        "SkyblockItem{material='$material', name='$name', rarity=$rarity, SKYBLOCK_ID='$skyblockId', " +
            "sellPrice=$npcSellPrice, skullItem=$skullItem, crimsonEssence=$crimsonEssence}"

    companion object {
        @JvmField val ITEMS_BY_ID: MutableMap<String, SkyblockItem> = HashMap()
        @JvmField val SKULL_ITEMS_BY_ID: MutableMap<String, SkyblockItem> = HashMap()
        @JvmField val MUSEUM_SPECIAL_IDS: MutableSet<String> = HashSet()
        @JvmField val MUSEUM_DONATABLE_IDS: MutableSet<String> = HashSet()
        @JvmField var lastFetchTime: Long = -1L
    }
}
