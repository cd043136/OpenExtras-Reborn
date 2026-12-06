package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.SkyblockItem
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.SlotClickEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.StainedGlassPaneBlock

/**
 * Museum tracking: reads what the player donated from the museum menus and donation clicks, marks
 * items still to donate (a slot background, or a box over every item with Render Museum Overlay
 * Everywhere), and names an item's museum category in its tooltip.
 *
 * Ported from OpenExtras skyblock.misc.MuseumHelper.
 */
object MuseumHelper {
    fun init() {
        SlotHighlighter.addBackgroundHighlighter(::uncollectedColor)
    }

    /** Whether [skyblockId] is still to donate (and counted: specials only with Render Special Museum Items). */
    private fun isUndonated(skyblockId: String): Boolean {
        if (skyblockId.isEmpty() || skyblockId in OerConfig.museumItems) return false
        return (OerConfig.renderSpecialMuseumItems && skyblockId in SkyblockItem.MUSEUM_SPECIAL_IDS) || skyblockId in SkyblockItem.MUSEUM_DONATABLE_IDS
    }

    private val boxColor: Int
        get() {
            val c = OerConfig.museumBoxColor
            return ColorUtils.rgbaToInt(ColorUtils.getRed(c), ColorUtils.getGreen(c), ColorUtils.getBlue(c), ColorUtils.getAlpha(c))
        }

    /** The box over an item still to donate, drawn wherever items are (Render Museum Overlay Everywhere). */
    fun drawMuseumBox(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int) {
        if (!isUndonated(Utils.getSkyblockId(stack))) return
        // TODO(port): 1.8.9 drew the box over the item (z 300); here it goes in with the item's own layer.
        LegacyGui.drawGradientRect(graphics, x, y, x + 16, y + 16, boxColor, boxColor)
    }

    private fun uncollectedColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!OerConfig.showUncollectedMuseumItems || OerConfig.renderMuseumOverlayEverywhere) return 0
        return if (isUndonated(Utils.getSkyblockId(stack))) boxColor else 0
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_HUB) return
        val screen = event.screen as? ContainerScreen ?: return
        val name = screen.title.string
        try {
            if (!name.contains("Museum") || !name.contains("➜")) return
            if (name.contains("Rarities") || name.contains("Weapons")) {
                readCategory(event.items)
            } else if (name.contains("Special Items")) {
                forEachMenuItem(event.items) { item ->
                    val id = Utils.getSkyblockId(item)
                    if (id.isNotEmpty()) OerConfig.museumItems.add(id)
                }
            }
            ConfigManager.save()
        } catch (e: Exception) {
            ChatUtils.sendError(
                "An error was caught while attempting to parse museum items. Please send the log file in support. You can disable this " +
                    "message by turning off §a\"Show Error Messages\"§c, but some features may not work as intended.",
            )
            OpenExtrasReborn.LOGGER.error("Museum parsing failed", e)
        }
    }

    /** The 7×4 middle of a museum menu page. */
    private inline fun forEachMenuItem(items: List<ItemStack>, action: (ItemStack) -> Unit) {
        for (row in 1 until 5) {
            for (column in 1 until 8) {
                val index = row * 9 + column
                if (index >= items.size) break
                if (!items[index].isEmpty) action(items[index])
            }
        }
    }

    /**
     * A Weapons or Rarities page: grey dye is a missing item, lime dye a donated one (both by
     * name), anything else donated by id. Names no item has are tried again without their first
     * word; of those only the donated ones count, and they are marked donatable as well (as in
     * OpenExtras).
     */
    private fun readCategory(items: List<ItemStack>) {
        val missing = HashSet<String>()
        val donatedNames = HashSet<String>()
        val donatedIds = HashSet<String>()
        forEachMenuItem(items) { item ->
            if (item.item is DyeItem) {
                val text = Utils.stripFormatting(TextCompat.formattedText(item.hoverName)).replace(Regex("[^\\w\\s\\-']"), "").trim()
                when (item.get(DataComponents.DYE)) {
                    DyeColor.GRAY -> missing.add(text)
                    DyeColor.LIME -> donatedNames.add(text)
                    else -> {}
                }
            } else {
                val id = Utils.getSkyblockId(item)
                if (id.isNotEmpty()) donatedIds.add(id)
            }
        }
        val found = HashSet<String>()
        val museumItems = HashSet(OerConfig.museumItems)
        for (item in SkyblockItem.ITEMS_BY_ID.values) {
            if (item.name.isEmpty()) continue
            if (item.name in missing) {
                SkyblockItem.MUSEUM_DONATABLE_IDS.add(item.skyblockId)
                found.add(item.name)
            }
            if (item.name in donatedNames) {
                museumItems.add(item.skyblockId)
                found.add(item.name)
            }
        }
        donatedNames.removeAll(found)
        val shortened = donatedNames.filter { it.contains(" ") }.map { it.split(" ", limit = 2)[1] }.toSet()
        for (item in SkyblockItem.ITEMS_BY_ID.values) {
            if (item.name.isNotEmpty() && item.name in shortened) {
                SkyblockItem.MUSEUM_DONATABLE_IDS.add(item.skyblockId)
                museumItems.add(item.skyblockId)
            }
        }
        museumItems.addAll(donatedIds)
        OerConfig.museumItems = museumItems
    }

    /** Confirming a donation records the item; clicking a Special Item (taking it out) forgets it. */
    @SubscribeEvent
    fun onSlotClick(event: SlotClickEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.areaName != "Hub") return
        val container = event.container as? ContainerScreen ?: return
        val name = container.title.string
        if (name == "Confirm Donation") {
            if (event.slotId != 20 || !isStainedClay(event.slot.item)) return
            val stack = container.menu.container.getItem(4)
            if (stack.isEmpty || (stack.item as? BlockItem)?.block is StainedGlassPaneBlock) return
            val id = Utils.getSkyblockId(stack)
            if (id.isNotEmpty()) {
                OerConfig.museumItems.add(id)
                ConfigManager.save()
            }
        } else if (name.contains("Museum") && name.contains("Special Items") && name.contains("➜") && event.slot.hasItem()) {
            val id = Utils.getSkyblockId(event.slot.item)
            if (id.isNotEmpty()) {
                OerConfig.museumItems.remove(id)
                ConfigManager.save()
            }
        }
    }

    /** 1.8.9's stained hardened clay is 26.3's dyed terracotta. */
    private fun isStainedClay(stack: ItemStack): Boolean {
        val block = (stack.item as? BlockItem)?.block ?: return false
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).path.endsWith("_terracotta") && block != net.minecraft.world.level.block.Blocks.TERRACOTTA
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onItemTooltip(event: ItemTooltipEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.showMuseumItemType) return
        try {
            val id = Utils.getSkyblockId(event.itemStack)
            if (id.isEmpty()) return
            val text = when (id) {
                in SkyblockItem.MUSEUM_SPECIAL_IDS -> "§aMuseum: §dSpecial"
                in SkyblockItem.MUSEUM_DONATABLE_IDS -> "§aMuseum: §3Weapons/Rarities"
                else -> return
            }
            event.toolTip.add(event.toolTip.size - if (Minecraft.getInstance().options.advancedItemTooltips) 3 else 1, text)
        } catch (_: Exception) {
        }
    }
}
