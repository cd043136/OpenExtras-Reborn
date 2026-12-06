package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.ChatPacketReceivedEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * Bingo List: reads the goals from the Bingo Card menu (paper for the player's own goals, iron and
 * emerald blocks for community goals) and crosses them off when Hypixel announces one done.
 *
 * Ported from OpenExtras skyblock.misc.BingoHelper.
 */
object BingoHelper {
    private var readingGoals = false
    private var readingCommunityGoals = false

    fun init() {
        BingoListHud()
    }

    /** The line after "BINGO GOAL COMPLETE!" / "COMMUNITY GOAL COMPLETE!" names the goal. */
    @SubscribeEvent
    fun onChatPacket(event: ChatPacketReceivedEvent) {
        if (!LocationTracker.onSkyblock || !LocationTracker.bingoProfile) return
        val cleanText = Utils.stripFormatting(TextCompat.unformattedText(event.message))
        if (cleanText.startsWith("BINGO GOAL COMPLETE!")) {
            readingGoals = true
        } else if (readingGoals) {
            OerConfig.bingoGoals.removeIf { cleanText.contains(Utils.stripFormatting(it)) }
            readingGoals = false
        }
        if (cleanText.startsWith("COMMUNITY GOAL COMPLETE!")) {
            readingCommunityGoals = true
        } else if (readingCommunityGoals) {
            val iterator = OerConfig.communityBingoGoals.iterator()
            while (iterator.hasNext()) {
                if (cleanText.contains(Utils.stripFormatting(iterator.next()))) {
                    iterator.remove()
                    ChatUtils.sendInfo("Community Goal Completed! Open menu to update to new community goal.")
                }
            }
            readingCommunityGoals = false
        }
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!LocationTracker.onSkyblock || !LocationTracker.bingoProfile || !OerConfig.showBingoList) return
        val screen = event.screen as? ContainerScreen ?: return
        if (screen.title.string != "Bingo Card") return
        val goals = ArrayList<String>()
        val communityGoals = ArrayList<String>()
        for (row in 0 until 5) {
            for (column in 2 until 7) {
                val item = event.items.getOrNull(row * 9 + column) ?: continue
                when {
                    item.isEmpty -> {}
                    item.item == Items.PAPER -> parseGoal(item, goals)
                    item.item == Items.IRON_BLOCK || item.item == Items.EMERALD_BLOCK -> parseGoal(item, communityGoals)
                }
            }
        }
        OerConfig.bingoGoals = goals
        OerConfig.communityBingoGoals = communityGoals
        ConfigManager.save()
    }

    /** The lore from its third line up to the first blank one, unless the goal is reached. */
    private fun parseGoal(item: ItemStack, list: MutableList<String>) {
        val lore = Utils.getLore(item)
        if ((2 until lore.size).any { lore[it].contains("GOAL REACHED") }) return
        list.add(lore.drop(2).takeWhile { it.isNotEmpty() }.joinToString(" "))
    }
}
