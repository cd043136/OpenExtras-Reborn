package dev.cd.openextras_reborn.skyblock.skills.experiments

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ChestSlotDrawEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.ContainerTooltipEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.container.SlotClickEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.StainedGlassBlock
import net.minecraft.world.level.block.StainedGlassPaneBlock
import java.util.TreeMap

/**
 * Enchanting experiments: Chronomatron's colour pattern (listed beside the chest, the next three
 * colours highlighted), Ultrasequencer's numbers kept on their slots (the next three
 * highlighted), Superpairs' revealed items kept, and optionally wrong clicks blocked.
 *
 * 1.8.9 told stained glass and stained clay colours apart by item damage; 26.3 has one item per
 * colour, so the colour is read from the block.
 *
 * Ported from OpenExtras skyblock.skills.experiments.ExperimentationHelper.
 */
object ExperimentationHelper {
    private enum class Mode { NONE, CHRONO, ULTRA, SUPER }

    private const val PATTERN_TITLE = "§4§nPattern:"

    private var mode = Mode.NONE
    /** Ultrasequencer: number → slot, and slot → number. */
    private var ultraOrder = TreeMap<Int, Int>()
    private var ultraNumbers = HashMap<Int, Int>()
    private var superpairsItems = HashMap<Int, ItemStack>()
    /** Chronomatron: step → colour. */
    private var chronoPattern = TreeMap<Int, DyeColor>()
    private var patternTooltip = mutableListOf(PATTERN_TITLE)
    private var exitModeButton: LegacyButton? = null
    private var chronoStep = 0
    private var memorizing = false
    private var awaitingNextColor = false

    private fun block(stack: ItemStack) = (stack.item as? BlockItem)?.block

    private fun isStainedPane(stack: ItemStack) = block(stack) is StainedGlassPaneBlock
    private fun isStainedGlass(stack: ItemStack) = block(stack) is StainedGlassBlock
    private fun isStainedClay(stack: ItemStack): Boolean {
        val block = block(stack) ?: return false
        return DyeColor.entries.any { Blocks.DYED_TERRACOTTA.pick(it) == block }
    }

    /** The colour of stained glass or stained clay (1.8.9's item damage). */
    private fun colorOf(stack: ItemStack): DyeColor? = when (val block = block(stack)) {
        is StainedGlassBlock -> block.color
        null -> null
        else -> DyeColor.entries.firstOrNull { Blocks.DYED_TERRACOTTA.pick(it) == block }
    }

    /** Panes, glass panes and bookshelves are the board; anything else is a symbol. */
    private fun isSymbol(stack: ItemStack) =
        !stack.isEmpty && !isStainedPane(stack) && !stack.`is`(Items.GLASS_PANE) && !stack.`is`(Items.BOOKSHELF)

    private fun isColored(stack: ItemStack) = isStainedGlass(stack) || isStainedClay(stack)

    private fun onSlotCleared(event: SetSlotEvent) {
        val stack = event.stack
        if (!isSymbol(stack)) return
        if (mode == Mode.ULTRA && ultraOrder.containsValue(event.slot)) {
            ultraOrder.remove(stack.count)
            ultraNumbers.remove(event.slot)
        }
    }

    private fun recordSlot(event: SetSlotEvent) {
        val stack = event.stack
        if (!isSymbol(stack)) return
        when (mode) {
            Mode.ULTRA -> {
                ultraOrder[stack.count] = event.slot
                ultraNumbers[event.slot] = stack.count
            }
            Mode.CHRONO -> {
                if (isStainedClay(stack)) {
                    if (awaitingNextColor) {
                        awaitingNextColor = false
                        chronoPattern[chronoStep++] = colorOf(stack)!!
                        val name = stack.hoverName.legacyText
                        patternTooltip.add(if (patternTooltip.size == 1) "$name §c◀" else name)
                    }
                    return
                }
                awaitingNextColor = true
            }
            Mode.SUPER -> {
                if (isStainedGlass(stack)) return
                superpairsItems[event.slot] = stack.copy()
            }
            Mode.NONE -> {}
        }
    }

    @SubscribeEvent
    fun onOpenWindow(event: OpenWindowEvent) {
        mode = Mode.NONE
        memorizing = false
        if (!LocationTracker.onSkyblock || event.guiId != "minecraft:chest" || !OerConfig.experimentationHelper) return
        val title = Utils.stripFormatting(event.title.legacyText)
        if (title.contains("Stake")) return
        if (!title.contains("Chronomatron") && !title.contains("Ultrasequencer") && !title.contains("Superpairs")) return
        when {
            title.contains("Chronomatron") -> {
                mode = Mode.CHRONO
                chronoStep = 0
                awaitingNextColor = true
            }
            title.contains("Ultraseq") -> mode = Mode.ULTRA
            title.contains("Superpairs") && !title.contains("Reward") -> mode = Mode.SUPER
        }
        ultraOrder = TreeMap()
        ultraNumbers = HashMap()
        chronoPattern = TreeMap()
        superpairsItems = HashMap()
    }

    @SubscribeEvent
    fun onInitGuiPost(event: GuiScreenEvent.InitGuiEvent.Post) {
        if (mode != Mode.CHRONO && mode != Mode.ULTRA) return
        val gui = event.gui as? AbstractContainerScreen<*> ?: return
        gui as AccessorAbstractContainerScreen
        val button = exitModeButton
        if (button == null) {
            exitModeButton = LegacyButton(999, gui.oerLeftPos + 180, gui.oerTopPos + 70, 70, 20, "Exit Mode")
        } else {
            button.xPosition = gui.oerLeftPos + 180
            button.yPosition = gui.oerTopPos + 70
        }
    }

    private fun nthKey(map: TreeMap<Int, *>, n: Int): Int? = map.keys.elementAtOrNull(n)

    @SubscribeEvent
    fun onChestSlotDraw(event: ChestSlotDrawEvent) {
        if (mode == Mode.NONE) return
        val slot = event.slot
        if (!slot.hasItem()) return
        val g = event.graphics ?: return
        val stack = slot.item
        val index = slot.index
        when {
            mode == Mode.ULTRA && !memorizing -> {
                if (ultraOrder.containsValue(index)) event.isCanceled = true
                // The next three numbers, brightest first.
                val colors = intArrayOf(OerConfig.firstExperimentationColor, OerConfig.secondExperimentationColor, OerConfig.thirdExperimentationColor)
                for (n in 0..2) {
                    val key = nthKey(ultraOrder, n) ?: break
                    if (ultraOrder[key] == index) event.highlightSlot(slot, colors[n])
                }
                ultraNumbers[index]?.let {
                    event.isCanceled = true
                    val text = it.toString()
                    val font = LegacyGui.font
                    LegacyGui.drawString(g, text, (slot.x + 9 - font.width(text) / 2).toFloat(), slot.y + font.lineHeight / 2.0f, 16777215)
                    return
                }
                if (isStainedPane(stack) && !stack.`is`(Items.STAINED_GLASS_PANE.black())) {
                    event.isCanceled = true
                    g.item(ItemStack(Items.STAINED_GLASS_PANE.white()), slot.x, slot.y)
                }
            }
            mode == Mode.CHRONO && !memorizing -> {
                if (chronoPattern.isEmpty() || !isColored(stack)) return
                val color = colorOf(stack)
                val colors = intArrayOf(OerConfig.firstExperimentationColor, OerConfig.secondExperimentationColor, OerConfig.thirdExperimentationColor)
                for (n in 0..2) {
                    val key = nthKey(chronoPattern, n) ?: break
                    if (chronoPattern[key] == color) {
                        event.highlightSlot(slot, colors[n])
                        return
                    }
                }
            }
            mode == Mode.SUPER -> {
                if (isStainedGlass(stack)) event.highlightSlotRgba(slot, 51, 255, 255, 160)
                superpairsItems[index]?.let {
                    event.isCanceled = true
                    g.item(it, slot.x, slot.y)
                    g.itemDecorations(LegacyGui.font, it, slot.x, slot.y)
                }
            }
        }
    }

    /** Slot 49 says when to memorise; the board's slots are recorded or cleared accordingly. */
    @SubscribeEvent
    fun onSetSlot(event: SetSlotEvent) {
        if (mode == Mode.NONE || event.slot !in 0..54) return
        if (event.slot == 49) {
            if (event.stack.isEmpty) return
            val name = Utils.stripFormatting(event.stack.hoverName.legacyText)
            if (name.contains("Remember the pattern!")) {
                chronoPattern.clear()
                patternTooltip = mutableListOf(PATTERN_TITLE)
                ultraNumbers.clear()
                chronoStep = 0
                memorizing = true
            } else if (name.contains("Timer")) {
                if (memorizing) chronoStep = 0
                memorizing = false
            }
            return
        }
        if (event.slot >= 45) return
        if (memorizing) {
            if (mode == Mode.CHRONO) recordSlot(event)
        } else {
            if (mode == Mode.SUPER) recordSlot(event)
            if (mode == Mode.ULTRA || mode == Mode.CHRONO) onSlotCleared(event)
        }
    }

    @SubscribeEvent
    fun onItemTooltip(event: ItemTooltipEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.experimentationHelper || mode == Mode.NONE) return
        val stack = event.itemStack
        if (mode == Mode.CHRONO || mode == Mode.ULTRA || isStainedPane(stack) || isStainedGlass(stack)) event.toolTip.clear()
    }

    /** Superpairs: a revealed item's tooltip over its slot. */
    @SubscribeEvent
    fun onContainerTooltip(event: ContainerTooltipEvent) {
        if (!LocationTracker.onSkyblock || mode != Mode.SUPER) return
        val menu = Minecraft.getInstance().player?.containerMenu as? ChestMenu ?: return
        val g = event.graphics ?: return
        val gui = event.container as AccessorAbstractContainerScreen
        for ((key, stack) in superpairsItems.toMap()) {
            val slot = menu.slots.getOrNull(key) ?: continue
            val x = event.mouseX - gui.oerLeftPos
            val y = event.mouseY - gui.oerTopPos
            if (x >= slot.x - 1 && x < slot.x + 16 + 1 && y >= slot.y - 1 && y < slot.y + 16 + 1) {
                g.setTooltipForNextFrame(LegacyGui.font, stack, event.mouseX, event.mouseY)
            }
        }
    }

    /** Ultrasequencer: when slot 49 turns to glowstone, the numbers on the board are read in. */
    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (mode != Mode.ULTRA) return
        val indicator = event.items.getOrNull(49) ?: return
        if (!indicator.`is`(Items.GLOWSTONE)) return
        for (i in 0 until 45) {
            val stack = event.items.getOrNull(i) ?: continue
            if (!isSymbol(stack)) continue
            ultraOrder[stack.count] = i
            ultraNumbers[i] = stack.count
        }
    }

    /**
     * With wrong clicks blocked: only the next number or colour goes through, sent as a middle
     * click; anything else is cancelled (as are all clicks while memorising is over).
     */
    @SubscribeEvent
    fun onSlotClick(event: SlotClickEvent) {
        if (mode != Mode.CHRONO && mode != Mode.ULTRA) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val menu = player.containerMenu as? ChestMenu ?: return
        if (!event.slot.hasItem()) return
        val stack = event.slot.item
        val block = OerConfig.blockWrongExperimentClicks
        if (!memorizing && block) event.isCanceled = true
        fun middleClick() = mc.gameMode?.handleContainerInput(menu.containerId, event.slotId, 2, ContainerInput.CLONE, player)
        if (mode == Mode.ULTRA && block) {
            if (ultraOrder.firstEntry()?.value != event.slotId) {
                if (event.mouseButton == 0 || event.mouseButton == 1) event.isCanceled = true
            } else {
                event.isCanceled = true
                middleClick()
            }
        } else if (mode == Mode.CHRONO) {
            if (!isSymbol(stack)) return
            if (isColored(stack) && chronoPattern[chronoStep] == colorOf(stack)) {
                patternTooltip[chronoStep + 1] = patternTooltip[chronoStep + 1].replace(" §c◀", "")
                chronoPattern.remove(chronoStep++)
                if (chronoStep >= patternTooltip.size - 1) return
                patternTooltip[chronoStep + 1] = patternTooltip[chronoStep + 1] + " §c◀"
                if (block) {
                    event.isCanceled = true
                    middleClick()
                }
            }
            if ((event.mouseButton == 0 || event.mouseButton == 1) && block) event.isCanceled = true
        }
    }

    /** Chronomatron's pattern beside the chest, and the Exit Mode button. */
    @SubscribeEvent
    fun onDrawScreenPost(event: GuiScreenEvent.DrawScreenEvent.Post) {
        if (!LocationTracker.onSkyblock) return
        val gui = event.gui as? AbstractContainerScreen<*> ?: return
        gui as AccessorAbstractContainerScreen
        if (mode == Mode.CHRONO) {
            LegacyGui.drawHoveringText(event.graphics, patternTooltip.toList(), gui.oerLeftPos - 100, gui.oerTopPos - 4 * LegacyGui.font.lineHeight)
        }
        if (mode == Mode.CHRONO || mode == Mode.ULTRA) exitModeButton?.drawButton(event.graphics, event.mouseX, event.mouseY)
    }

    /** The Exit Mode button closes the chest. */
    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!LocationTracker.onSkyblock || event.gui !is ContainerScreen) return
        if (mode != Mode.CHRONO && mode != Mode.ULTRA) return
        val button = exitModeButton ?: return
        if (event.buttonState && button.mousePressed(event.mouseX.toInt(), event.mouseY.toInt())) {
            event.isCanceled = true
            Minecraft.getInstance().player?.closeContainer()
        }
    }
}
