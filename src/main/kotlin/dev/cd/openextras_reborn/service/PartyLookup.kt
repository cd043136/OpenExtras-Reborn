package dev.cd.openextras_reborn.service

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.SkillLevel
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.service.HypixelApi.NUMBER_FORMAT
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag

/**
 * A party member's dungeon stats: Catacombs level, secrets, worn armor, the Party Finder items
 * they carry, floor completions and fastest S+ times. Both lookups block; run them off the client
 * thread.
 *
 * Ported from OpenExtras service.HypixelApi (printPartyMemberInfo, getDungeonSummary).
 */
object PartyLookup {
    private const val SEPARATOR = "§c§m--------------------"

    /** Prints [name]'s stats to chat, ending with a click to remove them from the party. */
    fun printPartyMemberInfo(name: String) {
        val uuid = HypixelApi.fetchUuid(name)
        val profile = HypixelApi.fetchSelectedProfile(uuid) ?: return
        val items = ProfileSync.inventoryItems(profile, uuid)
        val catacombsLevel = ProfileStats.catacombsLevelText(profile, uuid)
        val completions = ProfileStats.floorCompletions(profile, uuid, true)
        val fastestTimes = ProfileStats.fastestFloorTimes(profile, uuid, 2, false)
        val secretsFound = HypixelApi.fetchSecretsFound(uuid)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        val hasSpirit = ProfileStats.petSummary(profile, uuid)?.any { it.contains("Legendary Spirit") } ?: false
        ChatUtils.addMessage(text(SEPARATOR))
        ChatUtils.addMessage(text("§b Data For: $rank"))
        ChatUtils.addMessage(text("§a ☠ Cata Level: §e" + Utils.truncate(catacombsLevel.toString(), 5)))
        ChatUtils.addMessage(text("§a Total Secrets Found: §e$secretsFound"))
        ChatUtils.addMessage(text(""))
        itemLines(items).forEach(ChatUtils::addMessage)
        ChatUtils.addMessage("§cSpirit Pet: " + if (hasSpirit) "§aYES" else "§cNO")
        ChatUtils.addMessage(text(""))
        ChatUtils.addMessage(completionsLine(completions!!))
        ChatUtils.addMessage(fastestLine(completions, fastestTimes!!))
        ChatUtils.addMessage(text(SEPARATOR))
        ChatUtils.addMessage(
            text("§aClick here to remove §d$name §afrom the party!").withStyle { it.withClickEvent(ClickEvent.RunCommand("/p remove $name")) },
        )
    }

    /** [name]'s stats as chat lines (with their average skill level); empty without a profile. */
    fun dungeonSummary(name: String): List<Component> {
        val uuid = HypixelApi.fetchUuid(name)
        val profile = HypixelApi.fetchSelectedProfile(uuid) ?: return ArrayList()
        val lines = ArrayList<Component>()
        val items = ProfileSync.inventoryItems(profile, uuid)
        val catacombsLevel = ProfileStats.catacombsLevelText(profile, uuid)
        val averageSkill = Utils.truncate(SkillLevel.averageLevel(*ProfileStats.skills(profile, uuid).map { it!! }.toTypedArray()).toString(), 5)
        val completions = ProfileStats.floorCompletions(profile, uuid, true)
        val fastestTimes = ProfileStats.fastestFloorTimes(profile, uuid, 2, false)
        val secretsFound = HypixelApi.fetchSecretsFound(uuid)
        val rank = HypixelApi.fetchFormattedRank(uuid)
        lines.add(text(SEPARATOR))
        lines.add(text("§b Data For: $rank"))
        lines.add(text("§a ✎ Avg Skill Level: §e$averageSkill"))
        lines.add(text("§a ☠ Cata Level: §e" + Utils.truncate(catacombsLevel.toString(), 5)))
        lines.add(text("§a Total Secrets Found: §e$secretsFound"))
        lines.add(text(""))
        // With only armor known, OpenExtras sent the "N/A" lines for empty armor slots straight to chat.
        lines.addAll(itemLines(items, missingToChat = true))
        lines.add(text(""))
        lines.add(completionsLine(completions!!))
        lines.add(fastestLine(completions, fastestTimes!!))
        lines.add(text(SEPARATOR))
        return lines
    }

    private fun text(legacy: String): MutableComponent = TextCompat.fromLegacy(legacy)

    /**
     * The four armor pieces ("N/A" for an empty slot), then the configured Party Finder items the
     * player carries. With only the armor (the inventory API off) it says so instead.
     */
    private fun itemLines(items: List<ItemStack?>, missingToChat: Boolean = false): List<Component> {
        val lines = ArrayList<Component>()
        if (items.size == 4) {
            for (stack in items) {
                if (stack != null) {
                    lines.add(itemLine(stack))
                } else if (missingToChat) {
                    ChatUtils.addMessage(text(" §aN/A"))
                } else {
                    lines.add(text(" §aN/A"))
                }
            }
            lines.add(text(" §dWeapons: §cInventory Api OFF"))
        } else if (items.size > 4) {
            for (i in 0 until 4) lines.add(items[i]?.let(::itemLine) ?: text(" §aN/A"))
            for (id in OerConfig.partyFinderItems) {
                for (stack in items) {
                    if (stack != null && Utils.getSkyblockId(stack) == id) lines.add(itemLine(stack))
                }
            }
        }
        return lines
    }

    /** " <item name>", with the item's tooltip on hover. */
    private fun itemLine(stack: ItemStack): Component {
        val minecraft = Minecraft.getInstance()
        val flag = if (minecraft.options.advancedItemTooltips) TooltipFlag.ADVANCED else TooltipFlag.NORMAL
        val tooltip = Component.empty()
        stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, flag).forEachIndexed { i, line ->
            if (i > 0) tooltip.append("\n")
            tooltip.append(line)
        }
        return Component.literal(" ").append(stack.hoverName).withStyle { it.withHoverEvent(HoverEvent.ShowText(tooltip)) }
    }

    private fun hoverLine(label: String, hover: String): Component =
        text(label).withStyle { it.withHoverEvent(HoverEvent.ShowText(text(hover))) }

    private fun completionsLine(completions: IntArray): Component {
        val builder = StringBuilder("§cCompletions:\n")
        completions.forEachIndexed { i, count -> builder.append("§e").append(i + 1).append("] §a").append(NUMBER_FORMAT.format(count.toLong())).append("\n") }
        return hoverLine("§b Floor Completions: §7(Hover)", builder.substring(0, builder.length - 1))
    }

    /** One S+ time per floor that has a completion count (OpenExtras counted by completions). */
    private fun fastestLine(completions: IntArray, times: Array<String>): Component {
        val builder = StringBuilder("§cS+:\n")
        for (i in completions.indices) builder.append("§e").append(i + 1).append("] §a").append(times[i]).append("\n")
        return hoverLine("§b Fastest §6S+ §bCompletions: §7(Hover)", builder.substring(0, builder.length - 1))
    }
}
