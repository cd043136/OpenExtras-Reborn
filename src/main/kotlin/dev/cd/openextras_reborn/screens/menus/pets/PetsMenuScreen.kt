package dev.cd.openextras_reborn.screens.menus.pets

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.settings.SettingsSearchField
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.screens.guieditor.ItemIconButton
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import dev.cd.openextras_reborn.screens.menus.custommenu.MenuBackButton
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.core.component.DataComponents
import net.minecraft.resources.Identifier
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock
import org.joml.Vector2f
import java.awt.Color
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The custom pets menu: the page's 28 pets as badges in a 7×4 grid (or, with Default Pets Menu,
 * in the chest's own slots), page dots, page arrows, the menu's buttons, an optional favourites
 * bar, and a search box (Ctrl+F) that lists matching pets from every page. With Reorganize Pets
 * Menu the pets follow the saved order and can be dragged around (Move Elements, Ctrl+drag);
 * pets can get custom colours and skins.
 *
 * It is never opened itself: [PetsMenuHandler] draws it over the "Pets" chest and hands it the
 * mouse and keys. It is laid out in GUI-scale-2 units and drawn [guiScale] times that.
 *
 * Ported from OpenExtras screens.menus.pets.PetsMenuScreen and its small button classes.
 */
class PetsMenuScreen(private val handler: PetsMenuHandler) : LegacyScreen() {
    /** The search results, shown instead of the page while there are any. */
    private val extraButtons = ArrayList<LegacyButton>()
    private var searchField = SettingsSearchField(0, 0, 0)
    private var searchText = ""
    private var clearSearchOnInit = false
    private var lastClickTime = -1L
    private var guiLeft = 0
    private var guiTop = 0
    private var dragOffsetX = 0
    private var dragOffsetY = 0
    private var lastMouseX = 0
    private var lastMouseY = 0
    private var moveElements = false
    private var editPetSkins = false
    private var editPetColors = false

    /** The chest slot under the mouse (Default Pets Menu). */
    private var pendingClickSlot: Slot? = null

    override fun initGui() {
        searchField = SettingsSearchField(0, 0, 0)
        searchField.setText(searchText)
        searchField.highlighted = true
        searchField.canLoseFocus = true
        searchField.setFocused(false)
        if (clearSearchOnInit) {
            searchField.setText("")
            searchText = ""
            extraButtons.clear()
        }
        clearSearchOnInit = false
        menuScale = if (OerConfig.defaultPetsMenu) 1.0f else (mc.window.findBestMonitor()?.currentMode?.height ?: 1080) / 1080.0f
        (handler.originalScreen as? AccessorAbstractContainerScreen)?.let {
            guiLeft = it.oerLeftPos
            guiTop = it.oerTopPos
        }
        buttonList.clear()
        buttonList.add(OerButton(-100, width - 150, height - 150, "Custom Menu", OerConfig.customPetsMenu))
        buttonList.add(TooltipOerButton(-1, width - 150, height - 120, "Show Percentage", OerConfig.showPercentageInMenu, SHOW_PERCENTAGE_TOOLTIP))
        buttonList.add(PercentageColorButton(-2, width - 40, height - 120 - 5))
        buttonList.add(OerButton(0, width - 150, height - 30, "Show Lore", OerConfig.showLoreInMenu))
        buttonList.add(OerButton(-3, width - 150, height - 90, "Favorites Bar", OerConfig.showPetFavoritesBar))
        buttonList.add(OerButton(-4, width - 150, height - 60, "Only Favorites", OerConfig.onlyPetFavoritesBar))
        val left = (width / 2 - 200.0f * menuScale).toInt()
        if (!OerConfig.defaultPetsMenu) {
            buttonList.add(MenuSlotButton(1, 46, left, -30, 40))
            buttonList.add(MenuSlotButton(2, 50, left, 0, 60))
            buttonList.add(MenuSlotButton(3, 51, left, 30, 80))
            buttonList.add(MenuBackButton(8, width / 2 - 30, (height / 2 + 150.0f * menuScale + 5.0f).toInt(), 48, handler.items))
            buttonList.add(PageArrowButton(4, 46, height / 2 - 50, 45, backwards = true))
            buttonList.add(PageArrowButton(5, width - 100, height / 2 - 50, 53, backwards = false))
        }
        buttonList.add(TooltipOerButton(6, 30, height - 80, "Move Elements", moveElements, MOVE_ELEMENTS_TOOLTIP))
        buttonList.add(TooltipOerButton(7, 30, height - 110, "Reset Pet Order", false, RESET_ORDER_TOOLTIP))
        buttonList.add(TooltipOerButton(-10, 30, height - 140, "Edit Pet Skins", editPetSkins, EDIT_SKINS_TOOLTIP) { OerConfig.customPetSkins })
        if (OerConfig.customPetColorsEnabled) buttonList.add(OerButton(-11, 30, height - 50, "Edit Pet Colors", editPetColors))
        layoutPetButtons()
    }

    /**
     * Makes the pet buttons: the search results if there are any, else the favourites bar (Favorites
     * Bar) and the page's pets, which with Reorganize Pets Menu first take the saved order.
     */
    fun layoutPetButtons() {
        val pets = handler.pets
        if (OerConfig.reorganizePetsMenu && pets != null) reorderPets(pets)
        buttonList.removeIf { it is PetGridButton }
        val top = (height / 2 - 75.0f * menuScale).toInt()
        val left = (width / 2 - 150.0f * menuScale).toInt()
        if (extraButtons.isNotEmpty()) {
            buttonList.removeIf { it is PetButton }
            setGridSize(extraButtons.size)
            if (OerConfig.defaultPetsMenu) {
                placeInChestGrid(extraButtons)
            } else {
                extraButtons.forEach { (it as? PetGridButton)?.layout(width / 2, height / 2) }
            }
            buttonList.addAll(extraButtons)
            return
        }
        if (OerConfig.showPetFavoritesBar) {
            PetGridButton.nextIndex = 0
            val favorites = ArrayList<PetGridButton>()
            for (uuid in OerConfig.favoritePetsList) {
                var index = 0
                for (pet in PetData.pets) {
                    if (pet.uuid != "" && pet.uuid == uuid) {
                        val stack = pet.displayStack ?: break
                        val button = PetGridButton(listEntry(pet, stack, index))
                        favorites.add(button)
                        buttonList.add(button)
                        break
                    }
                    index++
                }
            }
            setGridSize(favorites.size)
            val bar = handler.favoritesBar
            when {
                OerConfig.onlyPetFavoritesBar && OerConfig.defaultPetsMenu -> placeInChestGrid(favorites)
                OerConfig.onlyPetFavoritesBar -> favorites.forEach { it.layout(width / 2, height / 2) }
                OerConfig.defaultPetsMenu -> favorites.forEach { it.layout(width / 2, guiTop) }
                else -> favorites.forEach { it.layout((width * bar.xRatio).toInt(), (bar.yRatio * height).toInt()) }
            }
        }
        buttonList.removeIf { it is PetButton && it !is PetGridButton }
        if (pets != null) {
            val shown = !OerConfig.showPetFavoritesBar || !OerConfig.onlyPetFavoritesBar
            for (row in 0 until 4) {
                for (column in 0 until 7) {
                    val slot = row * 7 + column
                    val button = if (OerConfig.defaultPetsMenu) {
                        PetButton(slot, pets[slot], 8 + guiLeft + 18 * (column + 1), 18 + guiTop + 18 * (row + 1), true)
                    } else {
                        PetButton(slot, pets[slot], (left + 50 * column * menuScale).toInt(), (top + row * 50 * menuScale).toInt())
                    }
                    buttonList.add(button.withVisible(shown))
                }
            }
        }
        buttonList.forEach { if (it is PetButton) it.scale *= menuScale }
    }

    /**
     * The saved order (Pet Order List) for this page first, then pets the profile doesn't know,
     * then the rest. Slots past the last placed pet keep what they held, so a pet can show twice
     * (what Reset Pet Order fixes).
     */
    private fun reorderPets(pets: Array<PetEntry?>) {
        val copy = pets.copyOf()
        val byUuid = HashMap<String, PetEntry>()
        val withoutUuid = ArrayDeque<PetEntry>()
        for (entry in copy) {
            if (entry == null) continue
            val data = PetData.updateFromItemStack(entry.stack) ?: continue
            val uuid = data.uuid
            if (uuid.isNotEmpty()) {
                byUuid[uuid] = entry.withUuid(uuid)
            } else {
                entry.missingUuid = true
                withoutUuid.add(entry)
            }
        }
        val start = (handler.page - 1) * 28
        val order = OerConfig.petOrderList
        var index = 0
        val remaining = ArrayList(copy.asList())
        var i = start
        while (i < start + 28 && i < order.size) {
            val uuid = order[i]
            if (uuid.isNotEmpty()) byUuid[uuid]?.let { pets[index++] = it }
            i++
        }
        while (withoutUuid.isNotEmpty() && index != 28) pets[index++] = withoutUuid.poll()
        remaining.removeAll(pets.asList())
        for (entry in remaining) {
            if (index == 28) break
            pets[index++] = entry
        }
    }

    /** A pet of the pet list as a grid entry: its head named and lored "Click to (de)spawn.". */
    private fun listEntry(pet: PetData, stack: ItemStack, index: Int): PetEntry {
        val active = PetData.activePet != null && PetData.activePet!!.uuid == pet.uuid
        stack.set(DataComponents.CUSTOM_NAME, TextCompat.fromLegacy(pet.displayText))
        Utils.setLore(stack, listOf("Click to " + (if (active) "despawn" else "spawn") + "."))
        var progress = (pet.petXp / pet.totalPetXp).toFloat()
        if (pet.totalPetXp == 0.0) progress = 1.0f
        return PetEntry(stack, index).withUuid(pet.uuid).withProgress(progress)
    }

    private fun setGridSize(count: Int) {
        PetGridButton.COLUMNS = (width - 220) / 50
        PetGridButton.ROWS = if (count <= 1) 1 else (count - 1) / PetGridButton.COLUMNS + 1
    }

    /** Default Pets Menu: [buttons] in the chest's 7×4 pet slots, those past 28 to the right. */
    private fun placeInChestGrid(buttons: List<LegacyButton>) {
        for ((i, button) in buttons.withIndex()) {
            val row = i / 7
            val column = i % 7
            var x = 8 + guiLeft + 18 * (column + 1)
            var y = 18 + guiTop + 18 * (row + 1)
            if (i > 27) {
                x += 170
                y -= 72
            }
            button.xPosition = x
            button.yPosition = y
        }
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val mx = (mouseX / guiScale).toInt()
        val my = (mouseY / guiScale).toInt()
        val pose = g.pose()
        pose.pushMatrix()
        pose.scale(guiScale, guiScale)
        try {
            drawMenu(g, mx, my, partialTicks)
        } catch (_: Exception) {
        }
        pose.popMatrix()
    }

    private fun drawMenu(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        searchField.drawTextBox(g)
        if (mc.level != null && !OerConfig.defaultPetsMenu) {
            LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(240, 223, 235, 24).rgb, Color(240, 223, 235, 48).rgb)
        }
        if (!OerConfig.defaultPetsMenu) {
            if (extraButtons.isNotEmpty()) {
                drawGridFrame(g, (width / 2).toFloat(), (height / 2).toFloat())
            } else if (OerConfig.showPetFavoritesBar) {
                val bar = handler.favoritesBar
                if (OerConfig.onlyPetFavoritesBar) {
                    drawGridFrame(g, (width / 2).toFloat(), (height / 2).toFloat())
                } else {
                    drawGridFrame(g, bar.xRatio * width, bar.yRatio * height)
                }
            }
        }
        if (OerConfig.defaultPetsMenu) drawChestBackground(g, mouseX, mouseY, partialTicks) else super.drawScreen(g, mouseX, mouseY, partialTicks)
        val centerX = width / 2
        val centerY = height / 2
        lastMouseX = mouseX
        lastMouseY = mouseY
        if (handler.pets != null) {
            val selected = selectedButton
            if (selected != null && dragging) {
                selected.xPosition = mouseX - dragOffsetX
                selected.yPosition = mouseY - dragOffsetY
                drawDropMarker(g, getSlotAt(mouseX, mouseY))
            }
            val startX = centerX - 10 * (handler.maxPage - 1) / 2.0
            for (i in 0 until handler.maxPage) {
                val y = (centerY + 125.0f * menuScale).toInt()
                val color = if (i + 1 == handler.page) -3026999 else -9079694
                RenderUtils.drawFilledCircle(g, (startX + i * 10).toInt(), y, 3, color)
            }
        }
        val pending = pendingClickSlot
        if (OerConfig.showLoreInMenu && OerConfig.defaultPetsMenu && pending != null && pending.hasItem()) {
            renderToolTip(g, pending.item, mouseX, mouseY)
        }
        if ((OerConfig.reorganizePetsMenu || OerConfig.customPetColorsEnabled || OerConfig.customPetSkins ||
                OerConfig.showPercentageInMenu || OerConfig.showLoreInMenu || OerConfig.showPetFavoritesBar) && !dragging
        ) {
            for (button in buttonList) drawButtonExtras(g, button, mouseX, mouseY)
        }
    }

    /** The purple frame round a grid of pets centred on ([centerX], [centerY]). */
    private fun drawGridFrame(g: GuiGraphicsExtractor, centerX: Float, centerY: Float) {
        val light = Color(195, 81, 240, 100).rgb
        val dark = Color(195, 81, 240, 164).rgb
        val x = centerX.toInt()
        val halfWidth = (min(PetGridButton.nextIndex, PetGridButton.COLUMNS) * 25 * menuScale + 25.0f).toInt()
        val halfHeight = 2.0f + 25.0f * menuScale * PetGridButton.ROWS
        val top = (centerY.toInt() - halfHeight).toInt()
        val bottom = (centerY.toInt() + halfHeight).toInt()
        LegacyGui.drawRect(g, x - halfWidth - 2, top - 2, x + halfWidth + 2, top + 2, light)
        LegacyGui.drawRect(g, x - halfWidth - 2, bottom - 2, x + halfWidth + 2, bottom + 2, dark)
        LegacyGui.drawGradientRect(g, x - halfWidth - 2, top + 2, x - halfWidth + 2, bottom - 2, light, dark)
        LegacyGui.drawGradientRect(g, x + halfWidth - 2, top + 2, x + halfWidth + 2, bottom - 2, light, dark)
    }

    /** A thin red line left of the place a dragged pet would go. */
    private fun drawDropMarker(g: GuiGraphicsExtractor, slot: Int) {
        if (slot < 0) return
        val column = slot % 7
        val row = slot / 7
        if (OerConfig.defaultPetsMenu) {
            val x = guiLeft + 8 + 18 + column * 18
            val y = guiTop + 18 + 18 + row * 18
            LegacyGui.drawRect(g, x - 1, y, x + 1, y + 16, -53522)
        } else {
            val top = (height / 2 - 100.0f * menuScale).toInt()
            val left = (width / 2 - 200.0f * menuScale).toInt()
            val x = (left + (column * 50 + 25 + 2) * menuScale).toInt()
            val y = (top + (row * 50 + 25) * menuScale).toInt()
            LegacyGui.drawRect(g, x - 1, (y - 18.0f * menuScale).toInt(), x + 1, (y + 18.0f * menuScale).toInt(), -53522)
        }
    }

    /** Tooltips (Show Lore, unknown pets) and, on the favourites bar, how many pages away a pet is. */
    private fun drawButtonExtras(g: GuiGraphicsExtractor, button: LegacyButton, mouseX: Int, mouseY: Int) {
        if (!button.visible) return
        if ((OerConfig.reorganizePetsMenu || OerConfig.customPetColorsEnabled || OerConfig.customPetSkins || OerConfig.showPercentageInMenu) &&
            button is PetButton && button !is PetGridButton
        ) {
            val pet = button.pet
            if (pet != null && pet.missingUuid && isMouseOverAlt(mouseX, mouseY, button.xPosition, button.yPosition, button.drawScale) && pet.stack != null) {
                LegacyGui.drawHoveringText(g, UNKNOWN_PET_LORE, mouseX, mouseY)
                return
            }
        }
        if (OerConfig.showLoreInMenu) {
            if (button.isMouseOver() && button is ItemIconButton) {
                button.currentIcon?.let { renderToolTip(g, it, mouseX, mouseY) }
            } else if (button is PetGridButton) {
                val stack = button.pet?.stack
                if (isMouseOverAlt(mouseX, mouseY, button.xPosition, button.yPosition, button.drawScale) && stack != null) {
                    LegacyGui.drawHoveringText(g, listOf(stack.hoverName.legacyText), mouseX, mouseY)
                }
            } else if (button is PetButton) {
                val stack = button.pet?.stack
                if (isMouseOverAlt(mouseX, mouseY, button.xPosition, button.yPosition, button.drawScale) && stack != null) {
                    renderToolTip(g, stack, mouseX, mouseY)
                }
            }
        }
        if (OerConfig.showPetFavoritesBar && button is PetGridButton && isMouseOver(mouseX, mouseY, button.xPosition, button.yPosition, button.drawScale)) {
            val pet = button.pet ?: return
            val petPage = pet.slot / 28 + 1
            val text = (abs(handler.page - petPage) + 1).toString()
            val textWidth = LegacyGui.font.width(text)
            if (OerConfig.defaultPetsMenu) {
                LegacyGui.drawStringNoShadow(g, text, button.xPosition + 8 - textWidth / 2, button.yPosition + 8 - 4, 16711680)
            } else {
                val pose = g.pose()
                pose.pushMatrix()
                pose.translate((button.xPosition - textWidth).toFloat(), button.yPosition - 4.5f)
                pose.scale(3.0f, 3.0f)
                LegacyGui.drawStringNoShadow(g, text, 0, 0, 8261078)
                pose.popMatrix()
            }
        }
    }

    private fun renderToolTip(g: GuiGraphicsExtractor, stack: ItemStack, mouseX: Int, mouseY: Int) {
        val at = g.pose().transformPosition(mouseX.toFloat(), mouseY.toFloat(), Vector2f())
        g.setTooltipForNextFrame(LegacyGui.font, stack, at.x.toInt(), at.y.toInt())
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        super.mouseClicked(mouseX, mouseY, mouseButton)
        if (mouseButton == 0) {
            val field = searchField
            field.setFocused(
                !field.focused && mouseX >= field.xPosition && mouseY >= field.yPosition &&
                    mouseX < field.xPosition + field.width && mouseY < field.yPosition + field.height,
            )
        }
        val pending = pendingClickSlot
        if (OerConfig.defaultPetsMenu && pending != null) {
            (handler.originalScreen as? AccessorAbstractContainerScreen)?.invokeOerSlotClicked(pending, pending.index, mouseButton, ContainerInput.PICKUP)
        }
    }

    override fun actionPerformed(button: LegacyButton) {
        if (!button.visible) return
        when (button) {
            is OerButton -> settingButtonPressed(button)
            is ItemIconButton -> clickSlot(button.iconIndex, false)
            is PetGridButton -> gridPetPressed(button)
            is PetButton -> pagePetPressed(button)
        }
    }

    private fun settingButtonPressed(button: OerButton) {
        val toggled = button.toggled
        when (button.id) {
            0 -> OerConfig.showLoreInMenu = toggled
            -100 -> OerConfig.customPetsMenu = toggled
            -1 -> OerConfig.showPercentageInMenu = toggled
            -2 -> openPercentageColorPicker()
            -3 -> {
                OerConfig.showPetFavoritesBar = toggled
                layoutPetButtons()
            }
            -4 -> {
                OerConfig.onlyPetFavoritesBar = toggled
                layoutPetButtons()
            }
            6 -> moveElements = toggled
            7 -> if (toggled) {
                button.toggled = false
                OerConfig.petOrderList.clear()
                PetData.refreshDisplayOrder()
                layoutPetButtons()
            }
            -10 -> editPetSkins = toggled
            -11 -> editPetColors = toggled
        }
    }

    private fun openPercentageColorPicker() {
        try {
            val picker = PetsColorPickerScreen(false)
            picker.setColor(OerConfig.percentageColor)
            picker.closeCallback = {
                OerConfig.useChromaPercentage = picker.seeThroughButton.toggled
                OerConfig.percentageColor = picker.getColor()
                moveElements = false
                editPetColors = false
                editPetSkins = false
                extraButtons.clear()
            }
            picker.init(width, height)
            handler.customScreen = picker
            picker.seeThroughButton.toggled = OerConfig.useChromaPercentage
        } catch (_: Exception) {
        }
    }

    /** A pet of the page: colour, skin, drag, or (normally) a click on its slot. */
    private fun pagePetPressed(button: PetButton) {
        val pet = button.pet ?: return
        when {
            OerConfig.customPetColorsEnabled && editPetColors && !pet.missingUuid -> openPetColorPicker(pet)
            OerConfig.customPetSkins && editPetSkins -> editSkin(pet)
            OerConfig.reorganizePetsMenu && moveElements && LegacyInput.isCtrlKeyDown() -> {
                if (pet.missingUuid) return
                dragging = true
                dragOffsetX = lastMouseX - button.xPosition
                dragOffsetY = lastMouseY - button.yPosition
            }
            else -> {
                clickSlot(pet.slot, true)
                if (OerConfig.showActivePet || OerConfig.reorganizePetsMenu) trackSummon(pet.stack, pet.stack, checkSummoned = true, slot = pet.slot)
            }
        }
    }

    /** A pet of the favourites bar or the search results: on this page it is clicked, else the page turns towards it. */
    private fun gridPetPressed(button: PetGridButton) {
        val pet = button.pet ?: return
        if (OerConfig.customPetColorsEnabled && editPetColors && !pet.missingUuid) {
            openPetColorPicker(pet)
            return
        }
        if (moveElements && LegacyInput.isCtrlKeyDown()) {
            OerConfig.favoritePetsList.remove(pet.uuid)
            layoutPetButtons()
            return
        }
        val items = handler.items ?: return
        handler.warnIfNotRaritySort(items[52])
        val petPage = pet.slot / 28 + 1
        if (petPage != handler.page) {
            clickSlot(if (petPage > handler.page) 53 else 45, false)
            return
        }
        val index = pet.slot % 28
        var slot = index / 7 * 9 + index % 7 + 10
        val stack = items[slot]
        val data = PetData.findMatching(stack)
        if (data == null || data.uuid == "" || data.uuid != pet.uuid) {
            ChatUtils.sendError("Searching for correct pet...")
            val byItem = PetData.findMatching(pet.stack)
            val name: String? = if (byItem != null) {
                byItem.namePrefix.trim()
            } else {
                val matcher = PetData.PET_NAME_PATTERN.matcher(pet.stack?.hoverName?.legacyText ?: "")
                if (matcher.find()) matcher.group() else null
            }
            if (name != null) {
                var i = 0
                while (i < items.size) {
                    // an empty slot ends the search as OpenExtras's did
                    val item = items[i] ?: return
                    if (item.hoverName.legacyText.contains(name)) break
                    i++
                }
                slot = i
            }
        }
        if (slot == 0) {
            ChatUtils.sendError("Could not find correct pet.")
            return
        }
        clickSlot(slot, true)
        if (OerConfig.showActivePet || OerConfig.reorganizePetsMenu) trackSummon(stack, stack, checkSummoned = false, slot = pet.slot)
    }

    /**
     * Follows a click on a pet: with Convert to Item on (slot 50's lime dye) it leaves the pet list
     * and the saved order; clicking the summoned pet despawns it; any other pet becomes the active
     * pet. [checkSummoned] is whether the conversion only despawns the summoned pet (page pets) or
     * always does (grid pets). The order entry of a pet without UUID is found by [slot], as
     * OpenExtras did.
     */
    private fun trackSummon(stack: ItemStack?, clicked: ItemStack?, checkSummoned: Boolean, slot: Int) {
        var despawned = false
        val activeItem = handler.items?.get(50)
        if (activeItem != null && activeItem.item is DyeItem && activeItem.get(DataComponents.DYE) == DyeColor.LIME) {
            despawned = true
            if (!checkSummoned || isSummoned(clicked)) {
                val active = PetData.activePet ?: return
                active.clearLastXp()
                PetData.activePet = null
            }
            val data = PetData.findMatching(stack) ?: return
            PetData.pets.remove(data)
            val uuid = data.uuid
            if (uuid.isNotEmpty()) {
                if (OerConfig.petOrderList.remove(uuid)) PetData.refreshDisplayOrder()
            } else {
                val index = (handler.page - 1) * 28 + slot
                if (index in OerConfig.petOrderList.indices) {
                    OerConfig.petOrderList.removeAt(index)
                    PetData.refreshDisplayOrder()
                }
            }
        }
        if (clicked == null) return
        if (isSummoned(clicked)) {
            val active = PetData.activePet ?: return
            active.clearLastXp()
            PetData.activePet = null
            despawned = true
        }
        if (!despawned) PetData.setActivePet(stack)
    }

    private fun isSummoned(stack: ItemStack?): Boolean =
        stack != null && Utils.getLore(stack).joinToString().contains("Click to despawn")

    /** Edit Pet Skins: Ctrl-click clears the pet's skin, a click starts picking one (O over another head within 15 s). */
    private fun editSkin(pet: PetEntry) {
        val stack = handler.items?.get(pet.slot) ?: return
        if ((stack.item as? BlockItem)?.block !is AbstractSkullBlock) return
        if (LegacyInput.isCtrlKeyDown()) {
            if (OerConfig.customPetSkull.removeIf { it.key == pet.skullOwner }) {
                ChatUtils.sendInfo("Cleared texture for skull. You may need to swap lobbies to see effects.")
            } else {
                ChatUtils.sendError("Unable to clear texture for skull")
            }
        } else {
            handler.skinTargetOwner = pet.skullOwner
            handler.skinPickStartTime = System.currentTimeMillis()
            ChatUtils.sendInfo("Hover over another skull and hit 'o' within 15 seconds to retexture this current pet skin!")
            editPetSkins = false
            mc.player?.closeContainer()
        }
    }

    /** Edit Pet Colors: a picker for the pet's colour, with Favorite Color and Reset. */
    private fun openPetColorPicker(pet: PetEntry) {
        val uuid = pet.uuid ?: return
        var color = Color.YELLOW.rgb
        var existing: KeyValueEntry? = null
        for (entry in OerConfig.customPetColors) {
            if (entry.key == uuid) {
                color = entry.value!!.toInt()
                existing = entry
                break
            }
        }
        val picker = PetsColorPickerScreen(true)
        if (color != -1) picker.setColor(color)
        picker.closeCallback = { petColorPicked(picker, uuid, pet, existing) }
        picker.init(width, height)
        handler.customScreen = picker
        picker.seeThroughButton.toggled = color == -1
        picker.favoriteButton.toggled = pet.favorite
    }

    /** Saves the picked colour (chroma is -1), or removes it with Reset; Favorite Color marks the pet. */
    private fun petColorPicked(picker: PetsColorPickerScreen, uuid: String, pet: PetEntry, existing: KeyValueEntry?) {
        var reset = false
        var color = 0
        if (picker.favoriteButton.toggled) {
            OerConfig.favoritedPets.add(uuid)
            pet.favorite = true
        } else {
            pet.favorite = false
            OerConfig.favoritedPets.remove(uuid)
        }
        if (picker.resetButton.toggled) {
            if (existing != null) {
                OerConfig.customPetColors.remove(existing)
                reset = true
            }
        } else if (picker.seeThroughButton.toggled) {
            color = -1
            if (existing != null) existing.value = "-1" else OerConfig.customPetColors.add(KeyValueEntry(uuid, "-1"))
        } else {
            val picked = picker.getColor()
            color = picked
            if (existing != null) {
                if (picked != -1) {
                    existing.value = "" + picked
                } else {
                    reset = true
                    OerConfig.customPetColors.remove(existing)
                }
            } else {
                OerConfig.customPetColors.add(KeyValueEntry(uuid, "" + picked))
            }
        }
        handler.customScreen = null
        pet.customColor = color
        pet.hasCustomColor = !reset
    }

    // OpenExtras divided by the scale here although the mouse already came in GUI-scale-2 units
    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        val mx = (mouseX / guiScale).toInt()
        val my = (mouseY / guiScale).toInt()
        val selected = selectedButton
        val pets = handler.pets
        if (state == 0 && selected is PetButton && selected !is PetGridButton && dragging && pets != null) {
            dragging = false
            dropPet(selected, if (OerConfig.defaultPetsMenu) getSlotAt(mx, my) else getSlotAt(selected.xPosition, selected.yPosition), pets)
            layoutPetButtons()
        }
        super.mouseReleased(mx, my, state)
    }

    /** A dragged pet dropped on the favourites bar (slot -2) is favourited; on another pet it moves before it in the saved order. */
    private fun dropPet(button: PetButton, slot: Int, pets: Array<PetEntry?>) {
        val uuid = button.pet?.uuid ?: return
        if (slot == -2) {
            if (!OerConfig.favoritePetsList.contains(uuid)) OerConfig.favoritePetsList.add(uuid)
            return
        }
        if (slot == -1 || slot >= pets.size) return
        val target = pets[slot] ?: return
        if (target.missingUuid || target.uuid == uuid || !OerConfig.petOrderList.remove(uuid)) return
        val order = OerConfig.petOrderList
        for (i in order.indices) {
            if (order[i] == target.uuid) {
                order.add(i, uuid)
                PetData.refreshDisplayOrder()
                return
            }
        }
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        when {
            searchField.focused -> {
                if (keyCode == LegacyInput.KEY_ESCAPE) {
                    searchField.setFocused(false)
                    return
                }
                if (searchField.textboxKeyTyped(typedChar, keyCode)) search()
            }
            keyCode == LegacyInput.KEY_E || keyCode == LegacyInput.KEY_ESCAPE -> {
                mc.player?.closeContainer()
                moveElements = false
                editPetSkins = false
                editPetColors = false
                extraButtons.clear()
                ConfigManager.save()
            }
            keyCode == LegacyInput.KEY_F && LegacyInput.isCtrlKeyDown() && !LegacyInput.isShiftKeyDown() && !LegacyInput.isAltKeyDown() ->
                searchField.setFocused(true)
            else -> super.keyTyped(typedChar, keyCode)
        }
    }

    /** Lists the pets (with a UUID) whose name contains the search text, from the whole pet list. */
    private fun search() {
        extraButtons.clear()
        val text = searchField.text
        if (text == "") {
            searchField.highlighted = true
        } else {
            PetGridButton.nextIndex = 0
            var index = 0
            for (pet in PetData.pets) {
                if (pet.uuid != "" && pet.namePrefix.lowercase().contains(text.lowercase(Locale.ROOT))) {
                    pet.displayStack?.let { extraButtons.add(PetGridButton(listEntry(pet, it, index))) }
                }
                index++
            }
            searchField.highlighted = extraButtons.isNotEmpty()
        }
        searchText = searchField.text
        layoutPetButtons()
    }

    /**
     * Default Pets Menu: the chest's background, the pets in its middle slots, its other slots
     * (the one under the mouse highlighted and clickable) and its title, "Favorite Pets" when only
     * the favourites bar shows.
     */
    private fun drawChestBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val container = handler.originalScreen as? AbstractContainerScreen<*> ?: return
        val accessor = container as AccessorAbstractContainerScreen
        val x = (container.width - accessor.oerImageWidth) / 2
        val y = (container.height - accessor.oerImageHeight) / 2
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST_GUI_TEXTURE, x, y, 0.0f, 0.0f, 176, 125, 256, 256)
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST_GUI_TEXTURE, x, y + 108 + 17, 0.0f, 126.0f, 176, 96, 256, 256)
        super.drawScreen(g, mouseX, mouseY, partialTicks)
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(guiLeft.toFloat(), guiTop.toFloat())
        pendingClickSlot = null
        for ((i, slot) in container.menu.slots.withIndex()) {
            if (i > 9 && i < 45 && i % 9 > 0 && i % 9 < 8) continue
            accessor.invokeOerExtractSlot(g, slot, mouseX, mouseY)
            if (isMouseOver(mouseX, mouseY, guiLeft + slot.x, guiTop + slot.y, 1.0f)) {
                pendingClickSlot = slot
                LegacyGui.drawGradientRect(g, slot.x, slot.y, slot.x + 16, slot.y + 16, -2130706433, -2130706433)
            }
        }
        val title = if (OerConfig.showPetFavoritesBar && OerConfig.onlyPetFavoritesBar) "Favorite Pets" else container.title.string
        LegacyGui.drawStringNoShadow(g, title, 8, 6, 4210752)
        pose.popMatrix()
    }

    /** Left-clicks chest slot [slot], at most once every 50 ms; a pet click ([closeMenus]) leaves the edit modes and the search. */
    private fun clickSlot(slot: Int, closeMenus: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastClickTime < 50L) return
        lastClickTime = now
        val player = mc.player ?: return
        mc.gameMode?.handleContainerInput(handler.windowId, slot, 0, ContainerInput.PICKUP, player)
        if (closeMenus) {
            moveElements = false
            editPetSkins = false
            editPetColors = false
            clearSearchOnInit = true
        }
    }

    /** The pet place (0 to 27) at ([mouseX], [mouseY]), -2 for the favourites bar, or -1. */
    private fun getSlotAt(mouseX: Int, mouseY: Int): Int {
        if (OerConfig.showPetFavoritesBar) {
            val bar = handler.favoritesBar
            var barX = bar.xRatio * width
            var barY = bar.yRatio * height
            if (OerConfig.onlyPetFavoritesBar) {
                barX = (width / 2).toFloat()
                barY = (height / 2).toFloat()
            }
            val halfWidth = PetGridButton.nextIndex * 25 + 25
            if (mouseX > barX - halfWidth && mouseX < barX + halfWidth && mouseY > barY - 30.0f && mouseY < barY + 30.0f) return -2
        }
        if (OerConfig.defaultPetsMenu) {
            val top = guiTop + 18 + 18
            val left = guiLeft + 8 + 18
            if (mouseX > left && mouseX < left + 126 && mouseY > top && mouseY < top + 72) {
                return 7 * ((mouseY - top) / 18) + (mouseX - left) / 18
            }
        } else {
            val top = (height / 2 - 100.0f * menuScale).toInt()
            val bottom = (height / 2 + 100.0f * menuScale).toInt()
            val left = (width / 2 - 200.0f * menuScale).toInt()
            val right = (width / 2 + 150.0f * menuScale).toInt()
            if (mouseX > left && mouseX < right && mouseY > top && mouseY < bottom) {
                val column = ((mouseX - left) / (50.0f * menuScale)).toInt()
                val row = ((mouseY - top) / (50.0f * menuScale)).toInt()
                return 7 * row + column
            }
        }
        return -1
    }

    /** New items in the chest: the item buttons show them and the pets are laid out again. */
    fun refreshButtons() {
        for (button in buttonList) {
            if (button is ItemIconButton) button.icons = handler.items
        }
        layoutPetButtons()
    }

    /** Chest slot [iconIndex] next to the grid, or in the bottom left ([barX]) while the grid shows something else. */
    private inner class MenuSlotButton(id: Int, iconIndex: Int, private val xPos: Int, private val rowOffset: Int, private val barX: Int) :
        ItemIconButton(id, xPos, 0, iconIndex, handler.items) {
        override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
            val screenHeight = this@PetsMenuScreen.height
            if (extraButtons.isNotEmpty() || OerConfig.onlyPetFavoritesBar && OerConfig.showPetFavoritesBar) {
                xPosition = barX
                yPosition = screenHeight - 30
            } else {
                xPosition = xPos
                yPosition = screenHeight / 2 + rowOffset - 8
            }
            super.drawButton(g, mouseX, mouseY)
        }
    }

    /**
     * A big red arrow for the next page (or, [backwards], the previous one), shown while the chest
     * has an arrow in slot [iconIndex] and the page grid is on screen; a fifth bigger when hovered.
     */
    private inner class PageArrowButton(id: Int, x: Int, y: Int, iconIndex: Int, private val backwards: Boolean) :
        ItemIconButton(id, x, y, iconIndex, handler.items) {
        override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
            height = 100
            width = 54
            if (extraButtons.isNotEmpty() || OerConfig.onlyPetFavoritesBar && OerConfig.showPetFavoritesBar) return
            val stack = handler.items?.get(iconIndex) ?: return
            if (stack.item != Items.ARROW) return
            hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
            val pose = g.pose()
            pose.pushMatrix()
            pose.translate(xPosition.toFloat(), yPosition.toFloat())
            if (backwards) {
                pose.rotate(Math.PI.toFloat())
                pose.translate(-width.toFloat(), -height.toFloat())
            }
            pose.scale(0.125f, 0.125f)
            if (hovered) {
                pose.translate(-width.toFloat(), -height.toFloat())
                pose.scale(1.2f, 1.2f)
            }
            LegacyGui.drawModalRectWithCustomSizedTexture(g, GeneratedTextures.pageArrow(), 0, 0, 0.0f, 0.0f, 435, 800, 435, 800)
            pose.popMatrix()
        }
    }

    companion object {
        private val CHEST_GUI_TEXTURE: Identifier = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png")

        private val UNKNOWN_PET_LORE = listOf(
            "§cUnknown Pet!",
            "§7This pet has a question mark as it does not have a uuid in the API.",
            "§7This will prevent you from being able to use certain features on this pet.",
            "§7To fix this, remove the pet and add it back to the menu.",
        )
        private val SHOW_PERCENTAGE_TOOLTIP = listOf("§aShow Percentage", "§7Having this on will disable alpha.")
        private val MOVE_ELEMENTS_TOOLTIP = listOf(
            "§aMove Elements",
            "§7Requires §aFavorites Bar §7or §aReorganize Pets Menu §7to be on.",
            "",
            "§7Hold §cControl §7and Drag to move pets in menu around.",
            "§7Hold and Drag into favorites bar to preserve it as a favorite pet",
            "§7Control Click a favorited pet to remove it.",
        )
        private val RESET_ORDER_TOOLTIP = listOf("§aReset Elements", "§7Resets reordered pets, or fixes duplicates that appear in the menu.")
        private val EDIT_SKINS_TOOLTIP = listOf("§aEdit Pet Skins", "§7Hold §cControl §7 and Click to reset skins, or click normally to modify skin.")

        /** The screen's drawing scale over GUI scale 2 (1 with Default Pets Menu). */
        var guiScale = 1.0f

        /** The monitor's height over 1080 (1 with Default Pets Menu). */
        var menuScale = 1.0f

        /** A pet is being dragged (Move Elements). */
        var dragging = false

        /** Over a pet badge: its disc (radius 12 × [drawScale]) or square, or the 16×16 slot. */
        fun isMouseOver(mouseX: Int, mouseY: Int, x: Int, y: Int, drawScale: Float): Boolean {
            if (OerConfig.defaultPetsMenu) return mouseX > x && mouseX < x + 16 && mouseY > y && mouseY < y + 16
            if (OerConfig.squarePetIcons) {
                return mouseX > x - 12.0f * drawScale && mouseX < x + 12.0f * drawScale &&
                    mouseY > y - 12.0f * drawScale && mouseY < y + 12.0f * drawScale
            }
            return ((mouseX - x) * (mouseX - x) + (mouseY - y) * (mouseY - y)).toFloat() < 144.0f * drawScale * drawScale
        }

        /** Over the square inside a pet's disc, for its tooltip. */
        fun isMouseOverAlt(mouseX: Int, mouseY: Int, x: Int, y: Int, drawScale: Float): Boolean {
            if (OerConfig.defaultPetsMenu) return mouseX > x && mouseX < x + 16 && mouseY > y && mouseY < y + 16
            val half = (drawScale * 12.0f).toDouble() * sqrt(2.0) / 2.0
            return mouseX >= x - half && mouseY >= y - half && mouseX < x + half && mouseY < y + half
        }
    }
}
