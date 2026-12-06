package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.common.data.BackpackPreview
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.ContainerPreview
import dev.cd.openextras_reborn.common.data.KeyBindings
import dev.cd.openextras_reborn.common.data.SellMessageParser
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.tracker.SlayerTracker
import dev.cd.openextras_reborn.common.util.InventoryChangeTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.mixin.accessor.AccessorScreen
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.service.PartyFinderFilter
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.StainedGlassPaneBlock
import java.awt.Color
import java.util.Locale
import java.util.WeakHashMap
import java.util.regex.Pattern
import kotlin.math.abs

/**
 * What OpenExtras added to every container screen: the F7 terminal solver, the Party Finder
 * note filters, the bazaar "sell inventory" highlight, bestiary and party numbers on slots, the
 * slot click rules (middle clicks, slayer quest locks, reward chests, kismet rerolls), and the
 * backpack and ender chest previews.
 *
 * Ported from OpenExtras render.MixinGuiContainer.
 */
object ContainerScreenFeatures {
    private val mc: Minecraft get() = Minecraft.getInstance()

    /** The terminal open (its type), or -1; tooltips are hidden in a terminal. */
    @JvmField var terminalPhase = -1

    /** Whether the last chest opened was the storage menu (for the ender chest previews). */
    @JvmField var storageMenuOpen = false

    /** Item names the bazaar would sell with "Sell Inventory Now" (shared by every screen). */
    private var sellItems: MutableSet<String>? = null

    /** The preview drawn last frame (shared by every screen); stays while previews are frozen. */
    private var preview: ContainerPreview? = null

    /** What each open container screen keeps. */
    private class ScreenState {
        var mouseX = 0
        var mouseY = 0
        var includeBox: EditBox? = null
        var excludeBox: EditBox? = null
        var partyFinder = false
        var terminalType = -1
        var terminalString = ""
        var paneCount = 1
        var hasChest = false
        var counter = 0
        var counterTick = 0
        var isBazaar = false
    }

    private val states = WeakHashMap<AbstractContainerScreen<*>, ScreenState>()

    private fun state(screen: AbstractContainerScreen<*>) = states.getOrPut(screen) { ScreenState() }

    private fun chestName(screen: AbstractContainerScreen<*>) = screen.title.legacyText

    @JvmStatic
    fun onInit(screen: AbstractContainerScreen<*>) {
        if (screen !is ContainerScreen && screen !is InventoryScreen) return
        val s = state(screen)
        val access = screen as AccessorAbstractContainerScreen
        BackpackPreview.previewFrozen = false
        s.terminalType = -1
        terminalPhase = -1
        s.partyFinder = false
        if (OerConfig.showPartyFinderInfo && screen is ContainerScreen && chestName(screen).contains("Party Finder")) {
            val x = access.oerLeftPos - 130
            val y = access.oerTopPos + 40
            s.partyFinder = true
            s.includeBox = textBox(screen, x, y, PartyFinderFilter.requiredNoteWords) { PartyFinderFilter.requiredNoteWords = it }
            s.excludeBox = textBox(screen, x, y + 40, PartyFinderFilter.excludedNoteWords) { PartyFinderFilter.excludedNoteWords = it }
        }
        s.mouseX = 0
        s.mouseY = 0
        s.isBazaar = false
        if (OerConfig.highlightInstaSellItems && screen is ContainerScreen && LocationTracker.onSkyblock) {
            val name = chestName(screen)
            if (name.contains("Bazaar")) {
                s.isBazaar = true
                s.hasChest = true
                sellItems = HashSet()
            } else if (name.contains("Are you sure?") && !LocationTracker.subLocation.contains("Kuudra")) {
                s.isBazaar = true
                s.hasChest = true
            }
        }
        if (OerConfig.terminalSolver && screen is ContainerScreen && (MiscFeatures.currentFloor == "F7" || MiscFeatures.currentFloor == "M7")) {
            val name = chestName(screen)
            s.hasChest = true
            // A terminal's screen leaves the storage menu flag as it was.
            if (detectTerminal(s, name)) return
        }
        if (OerConfig.showEnderChestPreviews && screen is ContainerScreen) {
            storageMenuOpen = chestName(screen).contains("Storage")
        }
    }

    private fun textBox(screen: AbstractContainerScreen<*>, x: Int, y: Int, text: String, onChange: (String) -> Unit): EditBox {
        val box = EditBox(mc.font, x, y, 120, 20, Component.empty())
        box.value = text
        box.isFocused = false
        box.setResponder(onChange)
        (screen as AccessorScreen).invokeOerAddRenderableWidget(box)
        return box
    }

    /** Sets the terminal type from the chest's name; true if it is a terminal. */
    private fun detectTerminal(s: ScreenState, name: String): Boolean {
        when (name) {
            "Correct all the panes!" -> s.terminalType = 0
            "Click in order!" -> {
                s.terminalType = 2
                s.paneCount = 1
                s.counter = 1
                // Re-counts the panes a few times a second, depending on the frame rate.
                s.counterTick = minOf(mc.fps / 20.0, 10.0).toInt().coerceAtLeast(4)
            }
            "Navigate the maze!" -> s.terminalType = 4
            "Click the button on time!" -> s.terminalType = 5
            "Change all to same color!" -> {
                s.terminalType = 6
                s.counter = 1
                s.counterTick = minOf(mc.fps / 10.0, 10.0).toInt().coerceAtLeast(6)
            }
            else -> {
                val selectAll = SELECT_ALL_PATTERN.matcher(name)
                val startsWith = STARTS_WITH_PATTERN.matcher(name)
                when {
                    selectAll.find() -> {
                        s.terminalType = 3
                        s.terminalString = selectAll.group("color")
                    }
                    startsWith.find() -> {
                        s.terminalType = 1
                        s.terminalString = startsWith.group("letter")
                    }
                    else -> {
                        terminalPhase = -1
                        s.terminalType = -1
                        return false
                    }
                }
            }
        }
        terminalPhase = s.terminalType
        return true
    }

    /** A click on the screen: a click outside a Party Finder text box takes its focus away. */
    @JvmStatic
    fun onMouseClicked(screen: AbstractContainerScreen<*>, event: MouseButtonEvent) {
        val s = states[screen] ?: return
        if (!s.partyFinder || !OerConfig.showPartyFinderInfo) return
        for (box in listOfNotNull(s.includeBox, s.excludeBox)) {
            if (box.isFocused && !box.isMouseOver(event.x(), event.y())) {
                box.isFocused = false
                if (screen.focused === box) screen.focused = null
            }
        }
    }

    /**
     * A key in a container screen. While a Party Finder text box has focus the keys go to it
     * (Escape only unfocuses it). The freeze key freezes or unfreezes the preview. Returns true
     * to stop the screen handling the key.
     */
    @JvmStatic
    fun onKeyPressed(screen: AbstractContainerScreen<*>, event: KeyEvent): Boolean {
        if (screen !is ContainerScreen && screen !is InventoryScreen) return false
        val s = state(screen)
        var handled = false
        if (OerConfig.showPartyFinderInfo && s.partyFinder) {
            val focused = listOfNotNull(s.includeBox, s.excludeBox).firstOrNull { it.isFocused }
            if (focused != null) {
                if (event.isEscape()) {
                    s.includeBox?.isFocused = false
                    s.excludeBox?.isFocused = false
                    screen.focused = null
                } else {
                    focused.keyPressed(event)
                }
                handled = true
            }
        }
        if (OerConfig.freezePreviews && KeyBindings.freezePreviews.matches(event) && preview != null) {
            BackpackPreview.previewFrozen = !BackpackPreview.previewFrozen
        }
        return handled
    }

    /** Before the screen's widgets: the Party Finder labels and legend, and the terminal counts. */
    @JvmStatic
    fun onRenderBackground(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor) {
        val s = states[screen] ?: return
        try {
            val access = screen as AccessorAbstractContainerScreen
            if (s.partyFinder) drawPartyFinderLegend(g, access)
            val items = sellItems
            if (s.isBazaar && items != null && items.isEmpty()) {
                val stack = screen.menu.slots[38].item
                if (stack.has(DataComponents.CUSTOM_NAME) && stack.hoverName.legacyText.contains("Sell Inventory Now")) {
                    for (line in Utils.getLore(stack)) SellMessageParser.parse(line)?.let { items.add(it.name) }
                }
            } else if (s.isBazaar && chestName(screen).contains("Are you sure?")) {
                val stack = screen.menu.slots[11].item
                if (!stack.isEmpty && (!stack.has(DataComponents.CUSTOM_NAME) || !stack.hoverName.legacyText.contains("Selling whole inventory"))) {
                    s.isBazaar = false
                }
            }
            if (s.terminalType == 2 && s.hasChest && s.counter % s.counterTick == 0) {
                for (i in 0 until 28) {
                    val stack = screen.menu.slots[i].item
                    if (paneColor(stack) == DyeColor.LIME && stack.count >= s.paneCount) s.paneCount = stack.count + 1
                }
            }
            if (s.terminalType == 6 && s.hasChest && s.counter % s.counterTick == 0) {
                val moves = IntArray(5)
                for (index in COLOR_GRID) {
                    val stack = screen.menu.slots[index].item
                    if (paneColor(stack) == null) continue
                    for (target in 0 until 5) moves[target] += abs(colorMoves(stack, target))
                }
                var best = 0
                for (target in 1 until 5) if (moves[target] < moves[best]) best = target
                DungeonFeatures.terminalColorTarget = best
            }
            s.counter++
        } catch (_: Exception) {
            if (OerConfig.showErrorMessage) {
                ChatUtils.sendError("An error was caught while rendering certain mixins. You can disable this message by turning off §aShow Error Messages")
            }
        }
    }

    private fun drawPartyFinderLegend(g: GuiGraphicsExtractor, access: AccessorAbstractContainerScreen) {
        LegacyGui.drawString(g, "Include:", access.oerLeftPos - 130, access.oerTopPos + 25, 0xC0C0C0)
        LegacyGui.drawString(g, "Exclude:", access.oerLeftPos - 130, access.oerTopPos + 65, 0xC0C0C0)
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate((access.oerLeftPos + access.oerImageWidth + 10).toFloat(), (access.oerTopPos + 25).toFloat())
        LegacyGui.drawGradientRect(g, 0, 0, 140, 80, Color(10, 10, 10, 200).rgb, Color(10, 10, 10, 140).rgb)
        LegacyGui.drawRect(g, 5, 17, 15, 27, Color.green.rgb)
        LegacyGui.drawString(g, " - Meets Requirements", 15, 18, Color.green.rgb)
        val under = Color(252, 142, 68, 170).rgb
        LegacyGui.drawRect(g, 5, 35, 15, 45, under)
        LegacyGui.drawString(g, " - Under Requirements", 15, 36, under)
        LegacyGui.drawRect(g, 5, 53, 15, 63, Color.red.rgb)
        LegacyGui.drawString(g, " - Cannot join", 15, 54, Color.red.rgb)
        pose.popMatrix()
    }

    /** The colour of a stained glass pane item, or null for anything else. */
    private fun paneColor(stack: ItemStack): DyeColor? = ((stack.item as? BlockItem)?.block as? StainedGlassPaneBlock)?.color

    /**
     * Clicks to turn a pane into [target] (0 green, 1 blue, 2 red, 3 orange, 4 anything else):
     * left clicks only, or negative for right clicks when that is shorter.
     */
    private fun colorMoves(stack: ItemStack, target: Int): Int {
        val color = when (paneColor(stack)) {
            DyeColor.GREEN -> 0
            DyeColor.BLUE -> 1
            DyeColor.RED -> 2
            DyeColor.ORANGE -> 3
            else -> 4
        }
        val moves = (target + 5 - color % 5) % 5
        if (OerConfig.onlyLeftClickColors) return moves
        return if (5 - moves < moves) moves - 5 else moves
    }

    /** Over a slot's item (before its count): terminal hints, sell highlights, numbers. True skips the count. */
    @JvmStatic
    fun onSlotOverlay(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, slot: Slot): Boolean {
        val s = states[screen] ?: ScreenState()
        var cancel = false
        try {
            if (s.terminalType != -1) cancel = colorTerminalSlot(s, g, slot)
            if (s.isBazaar) highlightSellItem(g, slot)
            if (OerConfig.drawPlayerCount) drawPartyNumber(g, slot)
            if (OerConfig.drawBestiaryInfo) drawBestiaryInfo(screen, g, slot)
        } catch (_: Exception) {
        }
        return cancel
    }

    private fun fillSlot(g: GuiGraphicsExtractor, slot: Slot, red: Int, green: Int, blue: Int, alpha: Int) {
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, (alpha shl 24) or (red shl 16) or (green shl 8) or blue)
    }

    private fun highlightSellItem(g: GuiGraphicsExtractor, slot: Slot) {
        val items = sellItems
        if (items.isNullOrEmpty() || !slot.hasItem()) return
        val stack = slot.item
        if (stack.has(DataComponents.CUSTOM_NAME) && Utils.stripFormatting(stack.hoverName.legacyText) in items) fillSlot(g, slot, 255, 0, 0, 170)
    }

    /** A number centred on the slot, as the terminal hints draw it. */
    private fun drawSlotNumber(g: GuiGraphicsExtractor, slot: Slot, text: String, color: Int) {
        LegacyGui.drawString(g, text, (slot.x + 9 - mc.font.width(text) / 2).toFloat(), slot.y + LegacyGui.FONT_HEIGHT / 2.0f, color)
    }

    private fun colorTerminalSlot(s: ScreenState, g: GuiGraphicsExtractor, slot: Slot): Boolean {
        if (!slot.hasItem()) return false
        val stack = slot.item
        val name = Utils.stripFormatting(stack.hoverName.legacyText)
        val lowerName = name.lowercase(Locale.ROOT)
        val wanted = s.terminalString.lowercase(Locale.ROOT)
        when (s.terminalType) {
            1 -> if (lowerName.startsWith(wanted) && !stack.hasFoil()) fillSlot(g, slot, 0, 255, 0, 127)
            2 -> {
                if (paneColor(stack) != DyeColor.RED) return false
                when (stack.count) {
                    s.paneCount -> fillSlot(g, slot, 51, 255, 255, 200)
                    s.paneCount + 1 -> fillSlot(g, slot, 51, 255, 255, 127)
                    s.paneCount + 2 -> fillSlot(g, slot, 51, 255, 255, 63)
                }
                drawSlotNumber(g, slot, stack.count.toString(), 0xFFFFFF)
                return true
            }
            3 -> {
                if (stack.hasFoil()) return false
                if (s.terminalString.equals("silver", ignoreCase = true) && lowerName.contains("light gray")) fillSlot(g, slot, 0, 255, 0, 127)
                if (lowerName.contains("light") && !wanted.contains("light")) return false
                if (lowerName.contains(wanted)) fillSlot(g, slot, 0, 255, 0, 127)
                if (s.terminalString.equals("White", ignoreCase = true) && (name.equals("Wool", ignoreCase = true) || name.contains("Bone Meal"))) fillSlot(g, slot, 0, 255, 0, 127)
                if (s.terminalString.equals("Black", ignoreCase = true) && name.contains("Ink Sac")) fillSlot(g, slot, 0, 255, 0, 127)
                if (s.terminalString.equals("Blue", ignoreCase = true) && name.contains("Lapis Lazuli")) fillSlot(g, slot, 0, 255, 0, 127)
                if (s.terminalString.equals("Brown", ignoreCase = true) && name.contains("Cocoa Bean")) fillSlot(g, slot, 0, 255, 0, 127)
            }
            6 -> {
                val column = slot.index % 9
                if (paneColor(stack) == null || column < 3 || column > 5 || slot.index <= 9 || slot.index >= 33) return false
                val moves = colorMoves(stack, DungeonFeatures.terminalColorTarget)
                if (OerConfig.hideZerosOnChangeColorTerminal && moves == 0) return false
                val color = when {
                    moves == 0 -> 0x00FF00
                    moves < 2 -> 0xFFFF00
                    else -> 0xFF0000
                }
                drawSlotNumber(g, slot, moves.toString(), color)
            }
        }
        return false
    }

    /** The bestiary chests and their search results. */
    private fun isBestiaryChest(screen: AbstractContainerScreen<*>): Boolean {
        val name = chestName(screen)
        if (name.contains("Bestiary") && name.contains("➜")) return true
        if (name != "Search Results" && !name.contains("➜")) return false
        val stack = (screen.menu as? ChestMenu)?.container?.getItem(50) ?: return false
        return !stack.isEmpty && stack.hoverName.legacyText.contains("Search Bestiary")
    }

    /** Over a bestiary mob: its tier progress, or the kills left to the next tier. */
    private fun drawBestiaryInfo(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, slot: Slot) {
        if (!slot.hasItem() || screen !is ContainerScreen || !isBestiaryChest(screen) || slot.index >= 45 || slot.index <= 9) return
        try {
            var text = ""
            for (line in Utils.getLore(slot.item)) {
                if (OerConfig.drawBestiaryPercentage) {
                    val matcher = BESTIARY_PERCENTAGE_PATTERN.matcher(line)
                    if (matcher.find()) {
                        text = matcher.group("text")
                        break
                    }
                } else {
                    val matcher = BESTIARY_KILLS_PATTERN.matcher(line)
                    if (matcher.find()) {
                        val current = matcher.group("curr").replace(",", "").toInt()
                        val max = Utils.parseAbbreviatedNumber(matcher.group("max")).toInt()
                        text = HudRenderable.NUMBER_FORMAT.format((max - current).toLong())
                    }
                }
            }
            if (text.isEmpty()) return
            val pose = g.pose()
            pose.pushMatrix()
            pose.translate((slot.x + 8).toFloat(), (slot.y + 6).toFloat())
            pose.scale(0.5f, 0.5f)
            LegacyGui.drawString(g, text, -mc.font.width(text) / 2, 0, 0x72D9F2)
            pose.popMatrix()
        } catch (_: Exception) {
        }
    }

    /** On a Party Finder party: how many players are in it (5 minus its empty spots). */
    private fun drawPartyNumber(g: GuiGraphicsExtractor, slot: Slot) {
        if (!slot.hasItem()) return
        try {
            val stack = slot.item
            val name = stack.hoverName.legacyText
            if (!name.contains("Party") || name.contains("Party Hat")) return
            val players = (5 - Utils.getLore(stack).count { it.contains("§8 Empty") }).toString()
            LegacyGui.drawString(g, players, slot.x + 19 - 2 - mc.font.width(players), slot.y + 6 + 3, 0xFFFFFF)
        } catch (_: Exception) {
        }
    }

    /**
     * A slot click in a chest. Returns true to drop the click. The rules run in order and
     * a dropped click still goes through the ones after it (as in OpenExtras), except where one
     * stops.
     */
    @JvmStatic
    fun onSlotClicked(screen: AbstractContainerScreen<*>, slot: Slot?, slotId: Int, button: Int, clickType: Int): Boolean {
        var cancel = false
        try {
            val player = mc.player ?: return false
            val menu = player.containerMenu as? ChestMenu ?: return false
            val s = states[screen] ?: ScreenState()
            if (OerConfig.middleClickTerminals && s.terminalType != -1 && slot != null && slot.hasItem() &&
                (s.terminalType != 6 || OerConfig.onlyLeftClickColors)
            ) {
                middleClick(menu, slotId)
                cancel = true
            }
            val text = chestName(screen)
            if (slot == null || slot.item.isEmpty) return cancel
            val stack = slot.item
            val itemName = stack.hoverName.legacyText
            if (OerConfig.middleClickSbMenu && text == "SkyBlock Menu" && clickType != ContainerInput.CLONE.id() && !itemName.contains("Travel")) {
                middleClick(menu, slotId)
                return true
            }
            if (text.contains("Slayer") && itemName.contains("Slayer Quest Complete!")) SlayerTracker.onBossCompletedItem(stack)
            if (OerConfig.lockSlayerQuests) cancel = checkSlayerLock(text, Utils.stripFormatting(itemName)) || cancel
            if (text == "Slayer Sack") {
                InventoryChangeTracker.clearChanges()
                val clean = Utils.stripFormatting(itemName)
                when {
                    clean.contains("Tarantula Web") -> MiscFeatures.lastTarantulaWebDropTime = System.currentTimeMillis()
                    clean.contains("Revenant Flesh") -> MiscFeatures.lastRevenantFleshDropTime = System.currentTimeMillis()
                    clean.contains("Wolf Tooth") -> MiscFeatures.lastWolfToothDropTime = System.currentTimeMillis()
                }
                return cancel
            }
            if (MiscFeatures.inDungeon && REWARD_CHEST_PATTERN.matcher(text).matches()) {
                if (itemName == "§aOpen Reward Chest") {
                    for (line in Utils.getLore(stack)) {
                        if (line.contains("are") || !line.contains("Coins")) continue
                        val coins = Utils.stripFormatting(line).replace(Regex("(,|\\s|Coins)"), "").replace(" ", "").toInt()
                        addLoot("Coins Spent", coins)
                    }
                } else if (itemName == "§aReroll Chest") {
                    if (OerConfig.preventRerollingDungeonChests && !text.contains("Bedrock")) {
                        ChatUtils.sendError("You have been blocked from opening a non bedrock chest with a kismet feather. Toggle this in settings to change.")
                        cancel = true
                    } else if (Utils.getLore(stack).any { it.contains("Click to reroll") }) {
                        addLoot("Rerolls", 1)
                    }
                }
            }
            if (text.contains("Storage") && button == 0 && BackpackPreview.isBackpack(stack)) ContainerFeatures.openedBackpackItem = stack
        } catch (_: Exception) {
        }
        return cancel
    }

    private fun middleClick(menu: ChestMenu, slotId: Int) {
        mc.gameMode?.handleContainerInput(menu.containerId, slotId, 2, ContainerInput.CLONE, mc.player ?: return)
    }

    private fun addLoot(key: String, amount: Int) {
        DungeonLootTracker.addLoot(MiscFeatures.currentFloor, key, amount)
        if (MiscFeatures.currentFloor.contains("M")) DungeonLootTracker.addLoot("F8", key, amount)
    }

    /** Lock Slayer Quests: only the chosen slayer (or the one being tracked) and tier can be started. */
    private fun checkSlayerLock(chest: String, itemName: String): Boolean {
        if (chest == "Slayer") {
            val wanted = if (OerConfig.lockSlayerType == 0) {
                when (SlayerTracker.displayedSlayer) {
                    "rev" -> "Revenant Horror"
                    "tar" -> "Tarantula Broodfather"
                    "sven" -> "Sven Packmaster"
                    "ender" -> "Voidgloom Seraph"
                    else -> ""
                }
            } else {
                SLAYER_TYPES[OerConfig.lockSlayerType]
            }
            if (!itemName.contains(wanted) && !itemName.contains("Complete") && !itemName.contains("Failed") && !itemName.contains("Ongoing")) {
                ChatUtils.addMessage("§3[OE] §cPrevented the activation of a different slayer type")
                return true
            }
        } else if (chest != "" && chest in SLAYER_TYPES) {
            if (!itemName.contains(Utils.intToRoman(OerConfig.lockSlayerTier))) {
                ChatUtils.addMessage("§3[OE] §cPrevented the activation of a different slayer tier")
                return true
            }
        }
        return false
    }

    /** Whether an item's tooltip is hidden: in a terminal, and where a preview shows instead. */
    @JvmStatic
    fun hidesTooltip(stack: ItemStack): Boolean {
        if (OerConfig.terminalSolver && MiscFeatures.currentFloor.contains("7") && terminalPhase != -1) return true
        val name = stack.get(DataComponents.CUSTOM_NAME)?.legacyText ?: ""
        if (OerConfig.showEnderChestPreviews && storageMenuOpen && name.contains("Page") && !name.contains("Locked")) return true
        if (OerConfig.showStoragePreviews) {
            if (Utils.getItemUuid(stack) in CachedData.backpackContents) return true
            if (BackpackPreview.isStorageShortcut(stack)) {
                val shortcut = Utils.getExtraAttributes(stack)?.getInt("shortcut_slot")?.orElse(null) ?: return false
                val backpack = CachedData.backpackSlotIds[(shortcut + 1).toString()]
                if (backpack != null && backpack in CachedData.backpackContents) return true
            }
        }
        return false
    }

    /** After the screen: the preview of the backpack or ender chest page under the mouse (or the frozen one). */
    @JvmStatic
    fun onRenderAfter(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val s = state(screen)
        var canDraw = true
        s.mouseX = mouseX
        s.mouseY = mouseY
        if (BackpackPreview.previewFrozen) {
            preview?.let {
                drawPreview(screen, s, g, it)
                canDraw = false
            }
        } else {
            preview = null
        }
        if (!(OerConfig.showEnderChestPreviews && storageMenuOpen || OerConfig.showStoragePreviews)) return
        val slot = (screen as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
        if (!slot.hasItem()) return
        val stack = slot.item
        if (!stack.has(DataComponents.CUSTOM_NAME)) return
        val unalteredName = stack.get(DataComponents.CUSTOM_NAME)?.legacyText ?: ""
        if (OerConfig.showStoragePreviews) {
            var contents: Array<ItemStack?>? = null
            var title = stack.hoverName.legacyText
            if (BackpackPreview.isBackpack(stack)) {
                contents = CachedData.backpackContents[Utils.getItemUuid(stack)]
            } else if (BackpackPreview.isStorageShortcut(stack)) {
                val shortcut = Utils.getExtraAttributes(stack)?.getInt("shortcut_slot")?.orElse(null)
                if (shortcut != null) {
                    val number = shortcut + 1
                    val backpack = CachedData.backpackSlotIds[number.toString()] ?: return
                    contents = CachedData.backpackContents[backpack]
                    title = "Backpack Slot $number"
                }
            }
            if (contents != null && canDraw) drawPreview(screen, s, g, ContainerPreview(contents, mouseX, mouseY, title, null))
        }
        if (OerConfig.showEnderChestPreviews && unalteredName.contains("Page") && !unalteredName.contains("Locked")) {
            if (slot.index > 17) return
            val matcher = ENDER_CHEST_PAGE_PATTERN.matcher(Utils.stripFormatting(unalteredName))
            if (!matcher.find()) return
            val page = CachedData.enderChestPages[matcher.group("page").toInt()] ?: return
            if (canDraw) drawPreview(screen, s, g, ContainerPreview(page, mouseX, mouseY, stack.hoverName.legacyText, null))
        }
    }

    /** A chest-looking panel with the items, at the mouse, kept on screen; frozen previews show the hovered item's tooltip. */
    private fun drawPreview(screen: AbstractContainerScreen<*>, s: ScreenState, g: GuiGraphicsExtractor, preview: ContainerPreview) {
        this.preview = preview
        val items = preview.items
        val rows = items.size / 9
        // The preview's "rows" and "columns" hold where it is drawn.
        var x = preview.rows
        var y = preview.columns
        if (x + 176 > screen.width) x -= 176
        val height = rows * 18 + 17 + 7
        if (y + height > screen.height) y = screen.height - height
        g.nextStratum()
        LegacyGui.drawTexturedModalRect(g, CHEST_GUI_TEXTURE, x, y, 0, 0, 176, rows * 18 + 17)
        LegacyGui.drawTexturedModalRect(g, CHEST_GUI_TEXTURE, x, y + rows * 18 + 17, 0, 215, 176, 7)
        LegacyGui.drawStringNoShadow(g, preview.title, x + 8, y + 6, 4210752)
        var hovered: ItemStack? = null
        items.forEachIndexed { i, stack ->
            if (stack == null || stack.isEmpty) return@forEachIndexed
            val itemX = x + 8 + i % 9 * 18
            val itemY = y + 18 + i / 9 * 18
            g.item(stack, itemX, itemY)
            g.itemDecorations(mc.font, stack, itemX, itemY)
            if (BackpackPreview.previewFrozen && s.mouseX > itemX && s.mouseX < itemX + 16 && s.mouseY > itemY && s.mouseY < itemY + 16) hovered = stack
        }
        hovered?.let { g.setTooltipForNextFrame(mc.font, it, s.mouseX, s.mouseY) }
    }

    private val CHEST_GUI_TEXTURE: Identifier = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png")
    private val ENDER_CHEST_PAGE_PATTERN = Pattern.compile("Ender Chest Page (?<page>\\d+)$")
    private val SELECT_ALL_PATTERN = Pattern.compile("Select all the (?<color>(\\w|\\s)+) items!")
    private val STARTS_WITH_PATTERN = Pattern.compile("What starts with: '(?<letter>\\w)'\\?")
    private val REWARD_CHEST_PATTERN = Pattern.compile("(Wood|Gold|Emerald|Diamond|Obsidian|Bedrock) Chest")
    private val BESTIARY_KILLS_PATTERN = Pattern.compile("(§3)?-*(§f)?-* §b(?<curr>[\\d,.]+)§3/§b(?<max>[\\d,.kMB]+)")
    private val BESTIARY_PERCENTAGE_PATTERN = Pattern.compile("§7Progress to Tier .+: §b(?<text>[\\d,.]+%)")
    private val SLAYER_TYPES = arrayOf("", "Revenant Horror", "Tarantula Broodfather", "Sven Packmaster", "Voidgloom Seraph")

    /** The middle 3×3 of the "same color" terminal. */
    private val COLOR_GRID = intArrayOf(12, 13, 14, 21, 22, 23, 30, 31, 32)
}
