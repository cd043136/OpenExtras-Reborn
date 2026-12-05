package dev.cd.openextras_reborn.common.data

import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/** SkyBlock skills, with display names, colours and icons. Ported from OpenExtras common.data.SkillType. */
enum class SkillType {
    FARMING,
    MINING,
    COMBAT,
    FORAGING,
    FISHING,
    ENCHANTING,
    ALCHEMY,
    TAMING,
    CATACOMBS,
    CARPENTRY,
    ;

    override fun toString(): String = when (this) {
        COMBAT -> "Combat"
        MINING -> "Mining"
        ALCHEMY -> "Alchemy"
        TAMING -> "Taming"
        FARMING -> "Farming"
        FISHING -> "Fishing"
        FORAGING -> "Foraging"
        CARPENTRY -> "Carpentry"
        CATACOMBS -> "Catacombs"
        ENCHANTING -> "Enchanting"
    }

    /** The skill's colour (RGB), despite the name kept from OpenExtras. */
    fun getMaxLevel(): Int = when (this) {
        COMBAT -> 16728866
        MINING -> 8498360
        ALCHEMY -> 308634
        FARMING -> 1498653
        FISHING -> 297435
        FORAGING -> 14589994
        CARPENTRY -> 15246634
        else -> 13903057
    }

    fun getIcon(): ItemStack = when (this) {
        COMBAT -> ItemStack(Items.GOLDEN_SWORD)
        MINING -> ItemStack(Items.PRISMARINE_SHARD)
        ALCHEMY -> ItemStack(Items.GLASS_BOTTLE)
        TAMING -> ItemStack(Items.WHEAT)
        FARMING -> ItemStack(Items.DIAMOND_HOE)
        FISHING -> ItemStack(Items.FISHING_ROD)
        FORAGING -> ItemStack(Items.GOLDEN_AXE)
        CARPENTRY -> ItemStack(Items.CRAFTING_TABLE)
        ENCHANTING -> ItemStack(Items.ENCHANTING_TABLE)
        CATACOMBS -> ItemStack(Items.BOOK)
    }

    companion object {
        @JvmStatic
        fun fromName(text: String): SkillType? {
            val upper = text.uppercase()
            return entries.firstOrNull { upper == it.name }
        }
    }
}
