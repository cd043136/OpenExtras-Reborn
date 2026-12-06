package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.BackpackPreview
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.NamedValue
import dev.cd.openextras_reborn.common.data.SellMessageParser
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.ItemValueUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.GuiOpenChangeEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.Container
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.TreeMap
import java.util.TreeSet
import java.util.regex.Pattern

/**
 * Chest screens: dungeon reward chest profit (and Croesus chest colours), the Bazaar's
 * "Sell Sacks Now" lore sorted by price, and storage previews read from closed backpacks.
 *
 * Ported from OpenExtras features.ContainerFeatures.
 */
object ContainerFeatures {
    private val BACKPACK_SLOT_PATTERN = Pattern.compile("Backpack Slot (?<number>\\d+)")
    private val BACKPACK_PAGE_PATTERN = Pattern.compile(".*Backpack \\((?<page>\\d+)/\\d+\\)")
    private val SACK_SELL_PATTERN = Pattern.compile(".*(?<amount>\\d|,)+.*x .*for §6(?<coins>(?:\\d|,|\\.)+) coins")

    /** A reward chest's profit when its contents couldn't be priced. */
    const val UNKNOWN_PROFIT = 314159265

    /** The backpack item clicked in the Storage menu (set by the container screen mixin). */
    @JvmField var openedBackpackItem: ItemStack? = null
    @JvmField var rewardChestCost = 0
    @JvmField var rewardChestProfit = 0

    /** Profit → chest title, for each reward chest opened this run. */
    @JvmField val rewardChestProfits = TreeMap<Int, String>()

    /** The open reward chest's inventory, to label its title with [rewardChestProfit]. */
    @JvmField var rewardChestInventory: Container? = null
    private var lastProcessedScreen: Screen? = null

    init {
        SlotHighlighter.addBackgroundHighlighter(::chestHighlight)
    }

    @SubscribeEvent
    fun onGuiScreenChange(event: GuiOpenChangeEvent) {
        if (!OerConfig.showStoragePreviews) return
        val oldScreen = event.oldScreen as? ContainerScreen ?: return
        val inventory = oldScreen.menu.container
        val name = oldScreen.title.legacyText
        if (name.contains("Backpack")) {
            val contents = Array<ItemStack?>(maxOf(0, inventory.containerSize - 9)) { inventory.getItem(it + 9).copy() }
            val opened = openedBackpackItem
            val id = if (opened != null) {
                Utils.getItemUuid(opened)
            } else {
                val matcher = BACKPACK_PAGE_PATTERN.matcher(Utils.stripFormatting(name))
                if (!matcher.find()) return
                CachedData.backpackSlotIds[matcher.group("page")]
            } ?: return
            CachedData.backpackContents[id] = contents
            openedBackpackItem = null
            if (OerConfig.cacheBackpackData) BackpackPreview.reloadBackpackSlots()
            return
        }
        if (!name.contains("Storage")) return
        for (slot in 27 until 45) {
            if (slot >= inventory.containerSize) break
            val stack = inventory.getItem(slot)
            if (stack.isEmpty || !stack.has(DataComponents.CUSTOM_NAME)) continue
            val matcher = BACKPACK_SLOT_PATTERN.matcher(Utils.stripFormatting(rawDisplayName(stack)))
            val uuid = Utils.getItemUuid(stack)
            if (matcher.find() && uuid != "") CachedData.backpackSlotIds[matcher.group("number")] = uuid
        }
        if (OerConfig.cacheBackpackData) BackpackPreview.reloadBackpackSlots()
    }

    @SubscribeEvent
    fun onWindowItems(event: ContainerItemsEvent) {
        val screen = event.screen ?: return
        if (OerConfig.showDungeonProfit) processRewardChest(screen, event.items)
        if (OerConfig.sortSackPrices) sortBazaarSellSacks(screen, event.items)
    }

    /** The item's custom name as set, or "" (1.8.9's raw `display.Name`). */
    private fun rawDisplayName(stack: ItemStack): String = stack.get(DataComponents.CUSTOM_NAME)?.legacyText ?: ""

    /** A lore line naming a cost: "… Coins" (but not "… are …") or "FREE". */
    private fun isCostLine(line: String): Boolean = (!line.contains("are") && line.contains("Coins")) || line.contains("FREE")

    /** "5,000,000 Coins" → 5000000. */
    private fun parseCoins(line: String): Int = Utils.stripFormatting(line).replace(Regex("(,|\\s|Coins)"), "").replace(" ", "").toInt()

    /** The reward chest's contents' value less its cost (slot 31's "Open Reward Chest" lore). */
    private fun processRewardChest(screen: Screen, items: List<ItemStack>) {
        if (screen !is ContainerScreen || lastProcessedScreen === screen) return
        val stack = items.getOrNull(31) ?: return
        if (stack.isEmpty || !stack.has(DataComponents.CUSTOM_NAME)) return
        if (!stack.hoverName.legacyText.contains("§aOpen Reward Chest")) return
        for (line in Utils.getLore(stack)) {
            if (!isCostLine(line)) continue
            rewardChestCost = if (line.lowercase().contains("free")) 0 else parseCoins(line)
            val value = containerValue(items)
            rewardChestProfit = if (value >= 0) containerValue(items) - rewardChestCost else UNKNOWN_PROFIT
            rewardChestInventory = screen.menu.container
            lastProcessedScreen = screen
            rewardChestProfits[rewardChestProfit] = screen.title.legacyText
        }
    }

    /**
     * A Croesus chest's profit from its lore, which also gets the profit appended to its cost
     * line. Once annotated it only gives the sign (1 or -1); 0 for opened chests.
     */
    private fun croesusChestProfit(stack: ItemStack): Int {
        // TODO(port): 1.8.9 compared with Items.skull, which covered every skull type.
        if (stack.isEmpty || !stack.`is`(Items.PLAYER_HEAD) || !stack.hoverName.legacyText.contains("Chest")) return 0
        if (!stack.has(DataComponents.LORE)) return 0
        val lore = Utils.getLore(stack)
        var value = 0
        var cost = 0
        var costLine = ""
        var index = 0
        while (index < lore.size) {
            val line = lore[index]
            if (!line.isEmpty() && !line.contains("Contents") && !line.contains("Cost")) {
                if (line.contains("Already opened!") || line.contains("Can't open another chest")) return 0
                if (isCostLine(line)) {
                    if (line.contains("(")) return if (line.contains("+")) 1 else -1
                    costLine = line
                    if (!line.lowercase().contains("free")) cost = parseCoins(line)
                } else {
                    if (line.contains("Click to open!")) break
                    value = (value + loreLineValue(line)).toInt()
                }
            }
            index++
        }
        if (value != 0 && index - 2 in lore.indices) {
            val profit = HudRenderable.NUMBER_FORMAT.format((value - cost).toLong())
            lore[index - 2] = costLine + " " + if (value > cost) "§a(+$profit)" else "§c($profit)"
            Utils.setLore(stack, lore)
        }
        return value - cost
    }

    /** A Croesus chest content line's value: an item by name, or "<Type> Essence x<count>". */
    private fun loreLineValue(line: String): Double {
        var itemId = ItemValueUtils.getItemIdFromName(line)
        var count = 0
        if (itemId.isEmpty()) {
            if (!line.contains("Essence")) {
                ChatUtils.sendError("Could not find: $line")
                return 0.0
            }
            val matcher = ItemValueUtils.ESSENCE_PATTERN.matcher(Utils.stripFormatting(line))
            if (matcher.find()) {
                itemId = "ESSENCE_" + matcher.group("type").uppercase()
                count = matcher.group("count").toInt()
            }
        }
        val prices = MiscFeatures.itemPrices ?: return 0.0
        val price = prices.getOrDefault(itemId, 0.0)
        return if (OerConfig.includeEssenceProfit && count != 0) price * count else price
    }

    /**
     * "Sell Sacks Now" in the Bazaar: its sale lines, kept where the first one was, ordered by
     * coins (lowest first). Sales worth the same are kept once.
     */
    private fun sortBazaarSellSacks(screen: Screen, items: List<ItemStack>) {
        if (screen !is ContainerScreen || lastProcessedScreen === screen) return
        SellMessageParser.recentSales = null
        if (!screen.title.legacyText.contains("Bazaar")) return
        val close = items.getOrNull(49) ?: return
        if (close.isEmpty || !close.hoverName.legacyText.contains("Close")) return
        val sell = items.getOrNull(48) ?: return
        if (sell.isEmpty || !sell.hoverName.legacyText.contains("Sell Sacks Now")) return
        val lore = Utils.getLore(sell)
        if (lore.any { it.contains("Loading") }) return
        lastProcessedScreen = screen
        val lines = ArrayList<String>()
        val sales = TreeSet<NamedValue>()
        var firstSale = 0
        for ((index, line) in lore.withIndex()) {
            val matcher = SACK_SELL_PATTERN.matcher(line)
            if (!matcher.find()) {
                lines.add(line)
                continue
            }
            if (firstSale == 0) firstSale = index
            try {
                sales.add(NamedValue(line, matcher.group("coins").replace(",", "").toDouble()))
            } catch (e: Exception) {
                OpenExtrasReborn.LOGGER.error("Catching", e.cause)
            }
        }
        for (sale in sales) lines.add(firstSale, sale.name)
        SellMessageParser.recentSales = lines
    }

    /** The value of the first 54 items. */
    private fun containerValue(items: List<ItemStack>): Int {
        var value = 0
        var count = 0
        for (stack in items) {
            if (stack.isEmpty) continue
            if (count++ >= 54) return value
            value = (value + if (OerConfig.includeEssenceProfit) ItemValueUtils.getStackValueWithEssence(stack) else ItemValueUtils.getStackValue(stack)).toInt()
        }
        return value
    }

    /** Catacombs reward chests green or red by profit; Croesus runs green to claim, red when opened. */
    private fun chestHighlight(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.showDungeonProfit) return 0
        if (chestName.contains("Master Mode Catacombs - Floor") || chestName.contains("The Catacombs - Floor")) {
            val profit = croesusChestProfit(stack)
            return when {
                profit > 0 -> ColorUtils.rgbaToInt(0, 255, 0, 127)
                profit < 0 -> ColorUtils.rgbaToInt(255, 0, 0, 127)
                else -> 0
            }
        }
        if (chestName.contains("Croesus") && !stack.isEmpty && stack.`is`(Items.PLAYER_HEAD)) {
            for (line in Utils.getLore(stack)) {
                if (line.contains("Chests expire in")) return ColorUtils.rgbaToInt(0, 255, 0, 127)
                if (line.contains("Chests have been opened")) return ColorUtils.rgbaToInt(255, 0, 0, 127)
            }
        }
        return 0
    }
}
