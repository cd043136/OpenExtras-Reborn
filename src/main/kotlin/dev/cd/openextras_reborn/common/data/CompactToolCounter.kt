package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.world.item.ItemStack
import java.text.NumberFormat
import java.util.Locale

/**
 * Counts blocks towards the next Compact enchantment proc on a mining tool.
 *
 * Ported from OpenExtras common.data.CompactToolCounter.
 */
class CompactToolCounter(val tool: ItemStack) {
    private var toolUuid: String? = null
    var hasCompact = false
        private set
    private var startCount = 0
    var compactBlocks = 0
        private set
    private var blocksPerProc = 0

    init {
        val itemUuid = Utils.getItemUuid(tool)
        if (itemUuid.isNotEmpty()) {
            toolUuid = itemUuid
            val extra = Utils.getExtraAttributes(tool)
            if (extra != null && extra.contains("compact_blocks") && extra.contains("enchantments") &&
                extra.getCompoundOrEmpty("enchantments").contains("compact")
            ) {
                compactBlocks = extra.getIntOr("compact_blocks", 0)
                startCount = compactBlocks
                val level = extra.getCompoundOrEmpty("enchantments").getIntOr("compact", 0)
                blocksPerProc = 425 - 25 * level
                hasCompact = true
                ChatUtils.sendInfo(
                    "New tool registered with compact level " + level + " and current count: " +
                        NumberFormat.getInstance(Locale.US).format(startCount.toLong()),
                )
            } else {
                hasCompact = false
            }
        } else {
            toolUuid = null
            hasCompact = false
        }
    }

    fun update(stack: ItemStack) {
        val extra = Utils.getExtraAttributes(stack) ?: return
        compactBlocks = extra.getIntOr("compact_blocks", 0)
        val mined = compactBlocks - startCount
        MiningTracker.addBlocksMined(mined)
        blocksCounted += mined
        startCount = compactBlocks
        val perProc = 425 - 25 * extra.getCompoundOrEmpty("enchantments").getIntOr("compact", 0)
        if (perProc == blocksPerProc) return
        ChatUtils.sendInfo("This item has been updated! It (may) not be accurate until the next proc!")
        blocksPerProc = perProc
    }

    companion object {
        private var blocksCounted = -31415

        /** One less than the blocks counted since the last reset. */
        val procCount: Int get() = blocksCounted - 1

        fun resetProcCount() {
            blocksCounted = 0
        }
    }
}
