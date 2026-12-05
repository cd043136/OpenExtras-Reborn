package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.world.item.ItemStack
import java.text.NumberFormat
import java.util.Locale

/**
 * A farming tool's crop (the last crop name in its SkyBlock id) and its "mined_crops" counter.
 *
 * Ported from OpenExtras common.data.FarmingToolCounter.
 */
class FarmingToolCounter(private val tool: ItemStack) {
    private val toolId: String = Utils.getSkyblockId(tool)
    private var crop: CropType? = null
    private var cropIcon: ItemStack? = null
    private var minedCrops = 0L

    init {
        if (toolId.isNotEmpty()) {
            var match: CropType? = null
            for (type in CropType.entries) {
                if (toolId.contains(type.name)) match = type
            }
            crop = match
            // OpenExtras threw here for a tool matching no crop.
            cropIcon = match?.createIcon()
            minedCrops = 0L
            update()
        } else {
            crop = null
            cropIcon = null
            minedCrops = 0L
        }
    }

    fun update() {
        val extra = Utils.getExtraAttributes(tool) ?: return
        minedCrops = extra.getLongOr("mined_crops", 0L)
    }

    fun getMinedCropsText(): String = if (minedCrops != 0L) NUMBER_FORMAT.format(minedCrops) else "N/A"

    fun getCropIcon(): ItemStack? = cropIcon

    private companion object {
        val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)
    }
}
