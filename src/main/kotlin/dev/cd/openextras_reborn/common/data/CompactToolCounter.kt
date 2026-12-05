package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.world.item.ItemStack
import java.text.NumberFormat
import java.util.Locale

/**
 * Counts blocks towards the next Compact enchantment proc on a mining tool.
 *
 * Ported from OpenExtras common.data.CompactToolCounter.
 */
class CompactToolCounter(private val tool: ItemStack) {
    private var toolUuid: String? = null
    private var hasCompact = false
    private var startCount = 0
    private var compactBlocks = 0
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
        // TODO(port-link): DataFileManager.getMiningLoot().addBlocksMined(mined) (via the mod object)
        procCount += mined
        startCount = compactBlocks
        val perProc = 425 - 25 * extra.getCompoundOrEmpty("enchantments").getIntOr("compact", 0)
        if (perProc == blocksPerProc) return
        ChatUtils.sendInfo("This item has been updated! It (may) not be accurate until the next proc!")
        blocksPerProc = perProc
    }

    fun getBlocksUntilProc(): Int = blocksPerProc - procCount + 1

    fun getTool(): ItemStack = tool

    fun hasCompact(): Boolean = hasCompact

    fun getCompactBlocks(): Int = compactBlocks

    fun getBlocksPerProc(): Int = blocksPerProc

    companion object {
        private var procCount = -31415

        @JvmStatic
        fun getProcCount(): Int = procCount - 1

        @JvmStatic
        fun resetProcCount() {
            procCount = 0
        }
    }
}
