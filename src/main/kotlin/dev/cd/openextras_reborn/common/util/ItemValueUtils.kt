package dev.cd.openextras_reborn.common.util

import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.Rarity
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.apache.commons.lang3.math.NumberUtils
import java.util.regex.Pattern

/**
 * Item rarity from the lore, and the price-list id and value of an item stack.
 *
 * Ported from OpenExtras common.util.ItemValueUtils.
 */
object ItemValueUtils {
    private val ENCHANTED_BOOK_PATTERN = Pattern.compile("§aEnchanted Book \\((?<ultimate>§d§l)?(?<book>.+) (?<tier>[IVXCM\\d]+)§a\\)")

    @JvmField
    val ESSENCE_PATTERN: Pattern = Pattern.compile("(?<type>\\w+) Essence x(?<count>\\d+)")
    private val RANGE_PATTERN = Pattern.compile("\\d+-\\d+")
    private val RARITY_LINE_PATTERN = Pattern.compile("(§[0-9a-f]§l§ka§r )?([§0-9a-fk-or]+)(SHINY )?(?<rarity>[A-Z\\s]+)")

    /** Rarity by item UUID; null values mean "looked, none found". */
    @JvmField
    var rarityCache: MutableMap<String, Rarity?> = HashMap()

    // TODO(port-link): TrophyFish.entries' apiName once common.tracker.TrophyFish is ported.
    private val TROPHY_FISH_API_NAMES = listOf(
        "blobfish", "gusher", "obfuscated_1", "flyfish", "lava_horse", "mana_ray", "vanille",
        "volcanic_stonefish", "golden_fish", "skeleton_fish", "steaming_hot_flounder", "sulphur_skitter",
        "obfuscated_2", "soul_fish", "moldfin", "slugfish", "obfuscated_3", "karate_fish",
    )

    // TODO(port-link): MiscFeatures.itemPrices once features.MiscFeatures is ported.
    private val itemPrices: Map<String, Double>?
        get() = null

    /** The rarity named in the item's lore (cached per item UUID), or null. */
    @JvmStatic
    fun getRarity(stack: ItemStack?): Rarity? {
        if (stack == null || stack.isEmpty) return null
        if (stack.get(DataComponents.LORE) == null) return null
        if (Utils.getExtraAttributes(stack) == null) return null
        val itemUuid = Utils.getItemUuid(stack)
        if (itemUuid.isNotEmpty() && rarityCache.containsKey(itemUuid)) return rarityCache[itemUuid]
        for (line in Utils.getLore(stack)) {
            val matcher = RARITY_LINE_PATTERN.matcher(line)
            if (!matcher.find()) continue
            val rarity = matcher.group("rarity")
            for (candidate in Rarity.entries) {
                if (rarity.startsWith(candidate.getDisplayName())) {
                    if (itemUuid.isNotEmpty()) rarityCache[itemUuid] = candidate
                    return candidate
                }
            }
        }
        if (itemUuid.isNotEmpty()) rarityCache[itemUuid] = null
        return null
    }

    /** The SkyBlock id for an item display name (enchanted books by their book name), or "". */
    @JvmStatic
    fun getItemIdFromName(text: String): String {
        if (text.contains("Essence")) return ""
        val matcher = ENCHANTED_BOOK_PATTERN.matcher(text)
        if (matcher.find()) {
            val book = matcher.group("book")
            var id = "ENCHANTMENT_"
            if (matcher.group("ultimate") != null) id += "ULTIMATE_"
            id += Utils.stripFormatting(book).replace(" ", "_").replace("-", "_").uppercase() + "_"
            val tier = matcher.group("tier")
            return if (!NumberUtils.isCreatable(tier)) id + Utils.romanToInt(tier) else id + tier
        }
        val name = Utils.stripFormatting(text)
        for (item in SkyblockItem.ITEMS_BY_ID.values) {
            if (item.name == name) return item.skyblockId
        }
        return ""
    }

    /** The stack's value; essence skulls ("Wither Essence x5") count as that much essence. */
    @JvmStatic
    fun getStackValueWithEssence(stack: ItemStack): Double {
        var priceId = getPriceId(stack)
        var essenceCount = 0
        if (priceId.isEmpty() && stack.`is`(Items.PLAYER_HEAD)) {
            // TODO(port): 1.8.9 compared with Items.skull, which covered every skull type.
            val matcher = ESSENCE_PATTERN.matcher(Utils.stripFormatting(stack.hoverName.legacyText))
            if (matcher.find()) {
                priceId = "ESSENCE_" + matcher.group("type").uppercase()
                essenceCount = matcher.group("count").toInt()
            }
        }
        val prices = itemPrices ?: return 0.0
        return if (essenceCount != 0) {
            prices.getOrDefault(priceId, 0.0) * essenceCount
        } else {
            prices.getOrDefault(priceId, 0.0) * stack.count
        }
    }

    @JvmStatic
    fun getStackValue(stack: ItemStack): Double {
        val priceId = getPriceId(stack)
        if (priceId.isEmpty()) return 0.0
        val prices = itemPrices ?: return 0.0
        return prices.getOrDefault(priceId, 0.0) * stack.count
    }

    /** The id the price list knows the stack by, or "" (trophy fish and unidentified items). */
    @JvmStatic
    fun getPriceId(stack: ItemStack?): String {
        if (stack == null || stack.isEmpty) return ""
        val extra = Utils.getExtraAttributes(stack)
        var text: String
        if (extra != null && extra.contains("id")) {
            text = extra.getStringOr("id", "")
        } else {
            if (!stack.`is`(Items.ENCHANTED_BOOK)) return ""
            val displayName = stack.hoverName.legacyText
            if (RANGE_PATTERN.matcher(displayName).find()) return ""
            var id = "ENCHANTMENT_"
            if (displayName.startsWith("§d§l")) id += "ULTIMATE_"
            val parts = Utils.stripFormatting(displayName).split(" ")
            val tier = parts[parts.size - 1]
            id += Utils.stripFormatting(displayName).replace(" ", "_").replace("-", "_").uppercase()
            if (!tier.matches(Regex("\\d+"))) {
                id = id.substring(0, id.length - tier.length) + Utils.romanToInt(tier)
            }
            text = id
        }
        val attributes = Utils.getExtraAttributes(stack)
        if (text.contains("ENCHANTED_BOOK") && attributes != null && attributes.contains("enchantments")) {
            val enchantments = attributes.getCompoundOrEmpty("enchantments")
            val name = enchantments.keySet().toTypedArray()[0]
            val level = enchantments.getIntOr(name, 0)
            text = "ENCHANTMENT_" + name.uppercase() + "_" + level
        } else if (text.contains("PET") && attributes != null && attributes.contains("petInfo")) {
            // 1.8.9 read the tag's quoted form and stripped every backslash.
            val petInfo = attributes.getStringOr("petInfo", "").replace("\\", "")
            val json = JsonParser.parseString(petInfo).asJsonObject
            val exp = json.get("exp").asInt
            val tier = json.get("tier").asString
            // TODO(port-link): HypixelApi.getPetLevel(tier, exp, petInfo.contains("GOLDEN_DRAGON"))
            val petLevel = 0
            text = "LVL_" + petLevel + "_" + tier + "_" + json.get("type").asString
        }
        if (text.contains("BRONZE") || text.contains("SILVER") || text.contains("GOLD") || text.contains("DIAMOND")) {
            for (apiName in TROPHY_FISH_API_NAMES) {
                if (text.contains(apiName.uppercase())) return ""
            }
        }
        return text
    }
}
