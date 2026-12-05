package dev.cd.openextras_reborn.common.data

import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/** Farming crops, with their icon items. Ported from OpenExtras common.data.CropType. */
enum class CropType {
    CARROT,
    CANE,
    POTATO,
    WHEAT,
    PUMPKIN,
    MELON,
    COCO,
    CACTUS,
    FUNGI,
    WART,
    ;

    /** The crop's icon (FUNGI: a brown mushroom). */
    fun createIcon(): ItemStack = when (this) {
        CANE -> ItemStack(Items.SUGAR_CANE)
        COCO -> ItemStack(Items.COCOA_BEANS)
        MELON -> ItemStack(Items.MELON_SLICE)
        WHEAT -> ItemStack(Items.WHEAT)
        CACTUS -> ItemStack(Items.CACTUS)
        CARROT -> ItemStack(Items.CARROT)
        POTATO -> ItemStack(Items.POTATO)
        // 1.8.9's pumpkin block had the carved face.
        PUMPKIN -> ItemStack(Items.CARVED_PUMPKIN)
        WART -> ItemStack(Items.NETHER_WART)
        else -> ItemStack(Items.BROWN_MUSHROOM)
    }
}
