package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.mixin.accessor.AccessorScreen
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.block.StainedGlassPaneBlock
import java.awt.Color
import java.util.TreeMap
import java.util.WeakHashMap
import java.util.regex.Pattern

/**
 * The Hypixel "Pets" chest, kept as a chest: pets coloured by level (or as favourites or the
 * summoned one), a Favorite button to mark pets, and the legacy swap menu, which shows the pets
 * in a custom order (sorted by name, or swapped around with the Swap button) and forwards
 * clicks and tooltips to the pet shown.
 *
 * Ported from OpenExtras render.MixinGuiContainerPets.
 */
object PetSwapMenu {
    private val mc: Minecraft get() = Minecraft.getInstance()

    private class ScreenState {
        var isPet = false

        /** For each of the 28 pet cells (4 rows of 7), the chest slot shown there (0: none). */
        var slots: IntArray? = null
        val petMap = TreeMap<String, Int>()
        var swapMode = -1
        var favoriteSelected = false
        var petSwapSelected = false
        var favoriteButton: Button? = null
        var swapButton: Button? = null
    }

    private val states = WeakHashMap<AbstractContainerScreen<*>, ScreenState>()

    @JvmStatic
    fun onInit(screen: AbstractContainerScreen<*>) {
        val s = states.getOrPut(screen) { ScreenState() }
        s.isPet = false
        s.slots = null
        if (screen !is ContainerScreen) return
        val name = screen.title.legacyText
        val access = screen as AccessorScreen
        val left = (screen as AccessorAbstractContainerScreen).oerLeftPos
        val top = (screen as AccessorAbstractContainerScreen).oerTopPos
        if (OerConfig.legacyPetSwapMenu && name.contains("Pets") && !name.contains("Offer")) {
            // Only the first page of a paged pets menu.
            if (!name.contains("(") || name.contains("1/")) {
                s.isPet = true
                s.petMap.clear()
                if (OerConfig.showPetSwapButton) {
                    s.swapButton = Button.builder(Component.literal("Swap")) { button ->
                        enableButtons(s)
                        s.favoriteSelected = false
                        s.petSwapSelected = true
                        button.active = false
                    }.bounds(left + 180, top + 45, 70, 20).build().also { access.invokeOerAddRenderableWidget(it) }
                }
                s.swapMode = -1
            }
        }
        if (OerConfig.allowFavoritingPets && name.contains("Pets") && !name.contains("Offer")) {
            s.favoriteSelected = false
            s.favoriteButton = Button.builder(Component.literal("Favorite")) { button ->
                enableButtons(s)
                button.active = false
                s.favoriteSelected = true
                s.petSwapSelected = false
            }.bounds(left + 180, top + 70, 70, 20).build().also { access.invokeOerAddRenderableWidget(it) }
        }
    }

    private fun enableButtons(s: ScreenState) {
        s.favoriteButton?.active = true
        s.swapButton?.active = true
    }

    /** The pet cell (0 to 27) of a chest slot, or -1 outside the 4×7 pet area. */
    private fun cellOf(slotIndex: Int): Int {
        if (slotIndex < 9 || slotIndex > 45 || slotIndex % 9 % 8 == 0) return -1
        val row = slotIndex / 9
        val cell = (row - 1) * 7 + (slotIndex - row * 9 - 1)
        return if (cell < 28) cell else -1
    }

    /** The chest slot shown in [slot]'s cell, or 0. */
    private fun mappedSlot(s: ScreenState, slot: Slot): Int {
        val slots = s.slots ?: return 0
        val cell = cellOf(slot.index)
        return if (cell == -1) 0 else slots[cell]
    }

    /** After the screen: works out the order once, by name or from the saved swaps. */
    @JvmStatic
    fun onRenderAfter(screen: AbstractContainerScreen<*>) {
        val s = states[screen] ?: return
        if (!s.isPet) return
        try {
            val menuSlots = screen.menu.slots
            if (OerConfig.legacyPetMenuScan && s.petMap.isEmpty()) {
                var i = 9
                while (i < menuSlots.size && i <= 45) {
                    val stack = menuSlots[i].item
                    if (!stack.isEmpty) {
                        val matcher = PET_PATTERN.matcher(stack.hoverName.legacyText)
                        if (matcher.find()) s.petMap[matcher.group("petName")] = menuSlots[i].index
                    }
                    i++
                }
                if (s.petMap.isNotEmpty()) {
                    val slots = IntArray(28)
                    s.petMap.values.forEachIndexed { cell, slotIndex -> slots[cell] = slotIndex }
                    s.slots = slots
                }
            } else if (OerConfig.showPetSwapButton && s.slots == null) {
                val slots = IntArray(28)
                for (j in 0 until 54) {
                    val cell = cellOf(j)
                    if (cell != -1) slots[cell] = j
                }
                s.slots = slots
                val invalid = HashSet<KeyValueEntry>()
                for (entry in OerConfig.petOrder) {
                    val from = entry.key.toIntOrNull()
                    val to = entry.value?.toIntOrNull()
                    if (from == null || to == null || from !in 0..27 || to !in 0..27) {
                        invalid.add(entry)
                        continue
                    }
                    swap(slots, from, to)
                }
                OerConfig.petOrder.removeAll(invalid)
                ConfigManager.save()
            }
        } catch (_: Exception) {
        }
    }

    private fun swap(slots: IntArray, a: Int, b: Int) {
        val slot = slots[a]
        slots[a] = slots[b]
        slots[b] = slot
    }

    /**
     * Before a slot's item. In the swap menu the cell shows its mapped pet (coloured) instead,
     * returning true; in other pet chests the pets are coloured under their item.
     */
    @JvmStatic
    fun onSlotItem(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, slot: Slot): Boolean {
        val s = states[screen] ?: return false
        if (screen is ContainerScreen) {
            val name = screen.title.legacyText
            if (!s.isPet && name.contains("Pet") && (OerConfig.petColors || OerConfig.allowFavoritingPets || OerConfig.showSelectedPet)) {
                if (name.contains("Pets")) petsMenuColor(s, g, slot) else if (name.contains("Choose")) choosePetsColor(screen, s, g, slot)
            }
        }
        if (!s.isPet || s.slots == null || !slot.hasItem()) return false
        try {
            val mapped = mappedSlot(s, slot)
            if (mapped == 0) return false
            val stack = screen.menu.slots[mapped].item
            if (stack.isEmpty) return false
            if (OerConfig.petColors || OerConfig.allowFavoritingPets) {
                var color = Color(0, 0, 0, 0)
                if (OerConfig.petColors) color = levelColor(levelOf(stack.hoverName.legacyText), withMax = false)
                if (OerConfig.allowFavoritingPets) {
                    val uuid = Utils.getItemUuid(stack)
                    if (uuid.isNotEmpty() && uuid in OerConfig.favoritedPets) color = Color(OerConfig.favoritesColor, true)
                }
                fill(g, slot.x, slot.y, color)
            }
            g.item(stack, slot.x, slot.y)
            g.itemDecorations(mc.font, stack, slot.x, slot.y)
        } catch (_: Exception) {
        }
        return true
    }

    private fun fill(g: GuiGraphicsExtractor, x: Int, y: Int, color: Color) {
        g.fill(x, y, x + 16, y + 16, color.rgb)
    }

    private fun levelOf(name: String) = name.split("Lvl ")[1].split("]")[0].toInt()

    /** The level colours, half see-through; [withMax] adds magenta from level 101. */
    private fun levelColor(level: Int, withMax: Boolean): Color = when {
        withMax && level >= 101 -> Color(240, 26, 240, 127)
        level >= 95 -> Color(255, 0, 0, 127)
        level >= 90 -> Color(230, 166, 31, 127)
        level >= 80 -> Color(247, 237, 56, 127)
        level >= 60 -> Color(183, 247, 56, 127)
        level >= 30 -> Color(56, 247, 192, 127)
        else -> Color(176, 234, 247, 127)
    }

    private fun petsMenuColor(s: ScreenState, g: GuiGraphicsExtractor, slot: Slot) {
        if (!slot.hasItem() || slot.index > 44 || (s.isPet && s.slots != null)) return
        try {
            val stack = slot.item
            var color = Color(0, 0, 0, 0)
            if (OerConfig.petColors) color = levelColor(levelOf(stack.hoverName.legacyText), withMax = true)
            if (OerConfig.allowFavoritingPets && OerConfig.favoritedPets.isNotEmpty()) {
                val uuid = Utils.getItemUuid(stack)
                if (uuid.isNotEmpty() && uuid in OerConfig.favoritedPets) color = Color(OerConfig.favoritesColor, true)
            }
            if (OerConfig.showSelectedPet) {
                val lore = Utils.getLore(stack)
                val action = lore.lastOrNull { it.contains("Click to") }
                if (action != null && action.contains("despawn")) color = Color(OerConfig.selectedPetColor, true)
            }
            fill(g, slot.x, slot.y, color)
        } catch (_: Exception) {
        }
    }

    /** The pet choice menus: each pet's colour by the level in its "Equip" line. */
    private fun choosePetsColor(screen: AbstractContainerScreen<*>, s: ScreenState, g: GuiGraphicsExtractor, slot: Slot) {
        if (slot.index > 45 || !slot.hasItem()) return
        try {
            var x = slot.x
            var y = slot.y
            if (s.isPet) {
                val mapped = mappedSlot(s, slot)
                if (mapped != 0) {
                    x = screen.menu.slots[mapped].x
                    y = screen.menu.slots[mapped].y
                }
            }
            val line = Utils.getLore(slot.item).first { it.contains("Equip") }
            val matcher = PET_PATTERN.matcher(line)
            if (!matcher.find()) return
            var color = Color(0, 0, 0, 0)
            if (OerConfig.petColors) color = levelColor(matcher.group("level").toInt(), withMax = false)
            if (OerConfig.allowFavoritingPets) {
                val uuid = Utils.getItemUuid(slot.item)
                if (uuid.isNotEmpty() && uuid in OerConfig.favoritedPets) color = Color(OerConfig.favoritesColor, true)
            }
            fill(g, x, y, color)
        } catch (_: Exception) {
        }
    }

    /** In the swap menu, the tooltip of the pet shown in the hovered cell. Returns true if drawn. */
    @JvmStatic
    fun onTooltip(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, hovered: Slot?, mouseX: Int, mouseY: Int): Boolean {
        val s = states[screen] ?: return false
        if (!s.isPet || s.slots == null || hovered == null || !hovered.hasItem()) return false
        val mapped = mappedSlot(s, hovered)
        if (mapped == 0) return false
        val stack = screen.menu.slots[mapped].item
        if (stack.isEmpty) return false
        g.setTooltipForNextFrame(mc.font, stack, mouseX, mouseY)
        return true
    }

    /**
     * A click in the Pets chest: marks a favourite or picks a swap when a button is selected,
     * notes the active pet, and in the swap menu clicks the pet shown instead. True drops the click.
     */
    @JvmStatic
    fun onSlotClicked(screen: AbstractContainerScreen<*>, clicked: Slot?, button: Int, input: ContainerInput): Boolean {
        if (PetsMenuHandler.active) return false
        val s = states[screen] ?: return false
        try {
            val menu = mc.player?.containerMenu as? ChestMenu ?: return false
            val name = screen.title.legacyText
            if (!name.contains("Pets") || name.contains("Offer")) return false
            if (clicked == null || clicked.index > 44) return false
            if (!clicked.hasItem() || isStainedGlassPane(clicked.item)) return false
            if (!isSkull(clicked.item)) return false
            var slot: Slot = clicked
            if (s.isPet && s.slots != null) {
                val mapped = mappedSlot(s, clicked)
                if (mapped != 0) slot = menu.slots[mapped]
            }
            if (s.favoriteSelected) {
                s.favoriteButton?.active = true
                s.favoriteSelected = false
                if (!slot.hasItem()) return true
                val uuid = Utils.getItemUuid(slot.item)
                if (uuid.isNotEmpty()) {
                    if (!OerConfig.favoritedPets.remove(uuid)) OerConfig.favoritedPets.add(uuid)
                    ConfigManager.save()
                }
                return true
            }
            if (s.petSwapSelected) {
                val cell = cellOf(clicked.index)
                val slots = s.slots
                if (cell != -1 && slots != null) {
                    if (s.swapMode == -1) {
                        s.swapMode = cell
                        return true
                    }
                    if (cell != s.swapMode) {
                        swap(slots, s.swapMode, cell)
                        OerConfig.petOrder.add(KeyValueEntry(s.swapMode, cell))
                        s.swapMode = -1
                        ConfigManager.save()
                        s.swapButton?.active = true
                        s.petSwapSelected = false
                        return true
                    }
                }
            }
            if (OerConfig.showActivePet) {
                // Slot 50 holds lime dye while "Convert to item" is on: clicking then doesn't summon.
                if (!menu.container.getItem(50).`is`(Items.DYE.lime())) PetData.setActivePet(slot.item)
            }
            val slots = s.slots
            if (!s.isPet || slots == null) return false
            val cell = cellOf(clicked.index)
            if (cell == -1) return false
            val mapped = slots[cell]
            if (mapped == 0) return false
            mc.gameMode?.handleContainerInput(menu.containerId, mapped, button, input, mc.player ?: return true)
            return true
        } catch (_: Exception) {
        }
        return false
    }

    private fun isStainedGlassPane(stack: ItemStack) = (stack.item as? BlockItem)?.block is StainedGlassPaneBlock

    /** 1.8.9's skull item: every kind of head. */
    private fun isSkull(stack: ItemStack) = (stack.item as? BlockItem)?.block is AbstractSkullBlock

    private val PET_PATTERN = Pattern.compile("§[0-9a-f]\\[Lvl (?<level>\\d+)] §(?<tierColor>[a-f0-9])(?<petName>(\\w|\\s)+)")
}
