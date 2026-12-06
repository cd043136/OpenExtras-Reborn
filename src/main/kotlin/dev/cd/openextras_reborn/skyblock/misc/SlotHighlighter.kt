package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.common.data.BackpackPreview
import dev.cd.openextras_reborn.common.data.ChatColor
import dev.cd.openextras_reborn.common.data.ItemMatcher
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.GuiOpenChangeEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.SlotEvent
import dev.cd.openextras_reborn.event.container.SlotEventType
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.screens.guieditor.GuiEditorScreen
import dev.cd.openextras_reborn.screens.menus.OerTextField
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.TextAlignment
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import java.util.regex.Pattern

/**
 * (stack, slot number, in a chest, chest name) to an ARGB colour, 0 for none.
 */
typealias SlotColorFunction = (ItemStack, Int, Boolean, String) -> Int

/**
 * Colours container slots: background highlighters under the item, overlay highlighters over it,
 * worked out when a slot changes and drawn from the cached colours. Also the inventory search
 * bar (at the Search Bar HUD's position), which dims items that match none of the search terms;
 * the "+" button beside it lists the terms.
 *
 * Ported from OpenExtras skyblock.misc.SlotHighlighter.
 */
object SlotHighlighter {
    private const val SEARCH_WIDTH = 120
    private const val SEARCH_HEIGHT = 20
    private val ENDER_CHEST_PAGE_PATTERN = Pattern.compile("Ender Chest Page (?<page>\\d+)$")

    private val overlayHighlighters = LinkedHashSet<SlotColorFunction>()
    private val backgroundHighlighters = LinkedHashSet<SlotColorFunction>()
    private val backgroundColors = IntArray(104)
    private val overlayColors = IntArray(104)
    lateinit var searchBarHud: SearchBarHud
        private set
    var searchMatchers: Array<Array<ItemMatcher>>? = null
    private var searchX = 0
    private var searchY = 0
    private var searchField: OerTextField? = null
    private var searchButton: LegacyButton? = null
    private var searchToggled = false
    private var searchText: String? = null
    private var chestName = ""
    private var inChest = false

    fun init() {
        searchBarHud = SearchBarHud()
        addOverlayHighlighter(::searchHighlight)
        addOverlayHighlighter(::duplicateHighlight)
    }

    fun addBackgroundHighlighter(function: SlotColorFunction) {
        backgroundHighlighters.add(function)
    }

    fun addOverlayHighlighter(function: SlotColorFunction) {
        overlayHighlighters.add(function)
    }

    /** Items without data (1.8.9's NBT-less stacks) get no colour. */
    private fun apply(functions: Set<SlotColorFunction>, colors: IntArray, stack: ItemStack, slot: Int) {
        if (slot !in colors.indices) return
        for (function in functions) {
            if (stack.isEmpty || stack.componentsPatch.isEmpty) continue
            val color = function(stack, slot, inChest, chestName)
            if (color != 0) colors[slot] = color
        }
    }

    private fun clear(slot: Int) {
        if (slot !in backgroundColors.indices) return
        backgroundColors[slot] = 0
        overlayColors[slot] = 0
    }

    /** A slot's item changed (Slot.setChanged). */
    @JvmStatic
    fun updateSlot(slot: Slot) {
        if (!LocationTracker.onSkyblock || Minecraft.getInstance().gui.screen() == null) return
        val number = slot.index
        if (number < 0) return
        clear(number)
        if (slot.hasItem()) updateColors(slot.item, number)
    }

    fun updateSlotItem(stack: ItemStack, slot: Int) {
        clear(slot)
        updateColors(stack, slot)
    }

    private fun updateColors(stack: ItemStack, slot: Int) {
        apply(backgroundHighlighters, backgroundColors, stack, slot)
        apply(overlayHighlighters, overlayColors, stack, slot)
    }

    fun recomputeAll() {
        backgroundColors.fill(0)
        overlayColors.fill(0)
        val player = Minecraft.getInstance().player ?: return
        for (slot in player.containerMenu.slots) {
            if (!slot.item.isEmpty) updateColors(slot.item, slot.index)
        }
    }

    @SubscribeEvent
    fun onInitGuiPost(event: GuiScreenEvent.InitGuiEvent.Post) {
        if (!LocationTracker.onSkyblock || !OerConfig.searchBar || event.gui !is AbstractContainerScreen<*>) return
        val window = Minecraft.getInstance().window
        searchX = (searchBarHud.xRatio * window.guiScaledWidth).toInt()
        searchY = (searchBarHud.yRatio * window.guiScaledHeight).toInt()
        val field = searchField ?: OerTextField(0, searchX, searchY, SEARCH_WIDTH, SEARCH_HEIGHT, "Search: ").also { searchField = it }
        field.xPosition = searchX
        field.yPosition = searchY
        field.maxStringLength = 250
        val button = searchButton
        if (button == null) {
            // The first button sits at the search bar's y plus its width, as in OpenExtras.
            searchButton = LegacyButton(1, searchY + SEARCH_WIDTH + 3, searchY, 20, 20, "+")
            searchToggled = false
        } else {
            button.xPosition = searchX + SEARCH_WIDTH + 3
            button.yPosition = searchY
        }
        val text = searchText
        if (text == null) {
            field.setText("")
        } else {
            field.setText(text)
            searchMatchers = ItemMatcher.parseGroups(text)
        }
        field.setFocused(false)
        field.canLoseFocus = true
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!LocationTracker.onSkyblock || event.gui !is AbstractContainerScreen<*> || !OerConfig.searchBar || !event.buttonState) return
        val x = event.mouseX.toInt()
        val y = event.mouseY.toInt()
        searchField?.let { field ->
            field.mouseClicked(x, y, event.button)
            if (event.button == 1 && x <= searchX + SEARCH_WIDTH && x >= searchX && y <= searchY + SEARCH_HEIGHT && y >= searchY) {
                searchText = ""
                field.setText("")
                recomputeAll()
            }
        }
        if (searchButton?.mousePressed(x, y) == true) searchToggled = !searchToggled
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    fun onKeyboardInputPre(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        val keyCode = LegacyInput.keyCode(event.key)
        if (!handleKey(event.gui, 0.toChar(), keyCode)) return
        event.isCanceled = true
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    fun onCharTypedPre(event: GuiScreenEvent.CharTypedEvent.Pre) {
        if (!handleKey(event.gui, event.typedChar, LegacyInput.KEY_NONE)) return
        event.isCanceled = true
    }

    /** Typing goes into the focused search bar; Escape only unfocuses it. */
    private fun handleKey(gui: net.minecraft.client.gui.screens.Screen, typedChar: Char, keyCode: Int): Boolean {
        val field = searchField ?: return false
        if (!OerConfig.searchBar || gui !is AbstractContainerScreen<*> || !field.focused) return false
        if (keyCode == LegacyInput.KEY_ESCAPE) field.setFocused(false)
        if (keyCode != LegacyInput.KEY_RETURN && keyCode != LegacyInput.KEY_NUMPADENTER) {
            field.textboxKeyTyped(typedChar, keyCode)
            val text = field.text
            if (text.isNotEmpty()) {
                searchText = text
                searchMatchers = ItemMatcher.parseGroups(text)
            } else {
                searchText = null
            }
            recomputeAll()
        }
        return true
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onDrawScreenPost(event: GuiScreenEvent.DrawScreenEvent.Post) {
        if (!LocationTracker.onSkyblock || !OerConfig.searchBar || PetsMenuHandler.active || event.gui !is AbstractContainerScreen<*>) return
        val g = event.graphics
        val field = searchField
        field?.drawTextBox(g)
        searchButton?.drawButton(g, event.mouseX, event.mouseY)
        if (!searchToggled || field == null) return
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(searchX.toFloat(), (searchY + SEARCH_HEIGHT).toFloat())
        val matchers = searchMatchers
        if (searchText != null && matchers != null) {
            val rows = 1 + matchers.sumOf { it.size }
            LegacyGui.drawRect(g, 0, 0, SEARCH_WIDTH, rows * 10, 1621336995)
            LegacyGui.drawStringNoShadow(g, "Targets: " + matchers.size, 0, 0, 12243445)
            var row = 0
            matchers.forEachIndexed { i, group ->
                if (group.isEmpty()) return@forEachIndexed
                val color = if (group[0].color != ChatColor.NONE) ColorUtils.fromChatColor(group[0].color) else 12243445
                LegacyGui.drawStringNoShadow(g, " ${i + 1})    ${group[0]}", 0, ++row * 10, color)
                for (j in 1 until group.size) LegacyGui.drawStringNoShadow(g, "  AND ${group[j]}", 0, ++row * 10, color)
            }
        } else {
            LegacyGui.drawRect(g, 0, 0, SEARCH_WIDTH, 30, 1621336995)
            LegacyGui.drawStringNoShadow(g, "Targets: 0", 0, 10, 12243445)
        }
        pose.popMatrix()
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        backgroundColors.fill(0)
        overlayColors.fill(0)
        if (!LocationTracker.onSkyblock) return
        event.items.forEachIndexed { i, item -> if (!item.isEmpty) updateColors(item, i) }
    }

    @SubscribeEvent
    fun onGuiOpenChange(event: GuiOpenChangeEvent) {
        val screen = event.newScreen ?: return
        backgroundColors.fill(0)
        overlayColors.fill(0)
        inChest = screen is ContainerScreen
        when {
            screen is InventoryScreen -> recomputeAll()
            inChest -> chestName = Utils.stripFormatting(TextCompat.formattedText(screen.title))
            else -> chestName = ""
        }
    }

    @SubscribeEvent
    fun onSlot(event: SlotEvent) {
        if (event.type == SlotEventType.NONE || event.type == SlotEventType.CLICK || !LocationTracker.onSkyblock) return
        val number = event.slot.index
        if (number !in backgroundColors.indices) return
        val color = if (event.type == SlotEventType.TOP) overlayColors[number] else backgroundColors[number]
        if (color != 0) event.highlightSlot(event.slot, color)
    }

    /** The item's name with its formatting, or "" without one. */
    fun rawDisplayName(stack: ItemStack): String = stack.get(DataComponents.CUSTOM_NAME)?.let(TextCompat::formattedText) ?: ""

    /** Red over items that are also on the player's auctions. */
    private fun duplicateHighlight(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!OerConfig.showDuplicateItems) return 0
        if (inChest && !chestName.contains("Auction") && !OerConfig.markDuplicatesEverywhere) return 0
        if (!inChest && !OerConfig.markDuplicatesEverywhere) return 0
        val uuid = Utils.getItemUuid(stack)
        val uuids = MiscFeatures.auctionItemUuids
        return if (uuid.isNotEmpty() && uuids != null && uuid in uuids) ColorUtils.rgbaToInt(255, 0, 0, 130) else 0
    }

    /**
     * Dims items matching no search group; a match takes the group's colour (or a light white).
     * Backpacks and ender chest pages match by their contents.
     */
    private fun searchHighlight(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!OerConfig.searchBar) return 0
        val text = searchText
        val matchers = searchMatchers
        if (text.isNullOrEmpty() || matchers == null) return 0
        var contents = BackpackPreview.getContents(stack)
        if (OerConfig.showEnderChestPreviews && slot in 9 until 18) {
            val name = rawDisplayName(stack)
            if (!name.contains("Locked") && name.contains("Page")) {
                val matcher = ENDER_CHEST_PAGE_PATTERN.matcher(name)
                if (matcher.find()) {
                    try {
                        contents = CachedData.enderChestPages[matcher.group("page").toInt()]
                    } catch (_: Exception) {
                    }
                }
            }
        }
        var anyContentMatched = false
        var matched = false
        var color = ChatColor.NONE
        for (group in matchers) {
            var groupMatches = true
            color = ChatColor.NONE
            for (matcher in group) {
                if (!groupMatches) break
                groupMatches = if (contents == null) {
                    matcher.matches(stack)
                } else {
                    // Once one term matched an item inside, later terms count as matched too.
                    for (inner in contents) if (inner != null && matcher.matches(inner)) anyContentMatched = true
                    anyContentMatched
                }
                if (color == ChatColor.NONE) color = matcher.color
            }
            matched = groupMatches
            if (groupMatches) break
        }
        return when {
            !matched -> ColorUtils.rgbaToInt(0, 0, 0, 100)
            color == ChatColor.NONE -> ColorUtils.rgbaToInt(255, 255, 255, 80)
            else -> ColorUtils.fromChatColor(color)
        }
    }
}

/**
 * Where the inventory search bar sits. Only placed in the HUD editor; it can't be scaled.
 *
 * Ported from OpenExtras skyblock.misc.SearchBarHud.
 */
class SearchBarHud : HudElement("Search Bar", 0.369f, 0.287f) {
    init {
        alignment = TextAlignment.CENTERED
    }

    override fun getHeight() = 20
    override fun getWidth() = 120
    override fun isMovable() = false
    override fun isEnabled() = mc.gui.screen() is GuiEditorScreen && OerConfig.searchBar
    override fun render() {}
    override fun increaseScale() {}
    override fun decreaseScale() {}
    override fun increaseScaleBy(amount: Double) {}
    override fun decreaseScaleBy(amount: Double) {}

    override fun renderPreview() {
        currentRow = 0
        drawRow(16755200, "Search Bar", "")
    }
}
