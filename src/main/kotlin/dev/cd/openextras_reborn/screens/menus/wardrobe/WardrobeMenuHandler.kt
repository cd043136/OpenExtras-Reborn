package dev.cd.openextras_reborn.screens.menus.wardrobe

import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.GuiOpenChangeEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.screens.menus.custommenu.CustomMenuHandler
import dev.cd.openextras_reborn.screens.menus.custommenu.CustomMenuScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack

/**
 * Shows the Wardrobe as a row of players wearing each set (Custom Wardrobe Menu). "Edit Sets"
 * switches back to Hypixel's chest until the wardrobe is opened again.
 *
 * Ported from OpenExtras screens.menus.wardrobe.WardrobeMenuHandler.
 */
object WardrobeMenuHandler : CustomMenuHandler("Wardrobe") {
    private val PAGE_PATTERN = Regex("Wardrobe \\((?<page>\\d)/\\d\\)")

    /** The wardrobe page shown, 1 or 2 (read from the title). */
    var page = 1

    // made on first use: a screen needs the client's font
    override val screen: CustomMenuScreen by lazy { WardrobeMenuScreen(this) }

    override fun isEnabled(): Boolean = !WardrobeMenuScreen.showVanilla && OerConfig.customWardrobeMenu

    /** Opening the wardrobe again (not turning its page) leaves "Edit Sets". */
    @SubscribeEvent
    fun onGuiOpenChange(event: GuiOpenChangeEvent) {
        if (!WardrobeMenuScreen.showVanilla) return
        val newScreen = event.newScreen as? ContainerScreen ?: return
        if (!titleMatches(newScreen.title.string)) return
        val oldScreen = event.oldScreen
        if (oldScreen is ContainerScreen && oldScreen.title.string.contains("Wardrobe")) return
        WardrobeMenuScreen.showVanilla = false
        active = true
        items = arrayOfNulls(newScreen.menu.container.containerSize)
    }

    /** Slot updates keep the previews current under "Edit Sets" too. */
    @SubscribeEvent
    override fun onSetSlot(event: SetSlotEvent) {
        if (!active && !WardrobeMenuScreen.showVanilla) return
        storeSlot(event)
    }

    override fun onSlotUpdated(event: SetSlotEvent) {
        val previews = WardrobeMenuScreen.previews
        if (previews.isEmpty()) return
        var index = event.slot % 9
        if (page == 2) index += 9
        val stack = event.stack.takeUnless { it.isEmpty }
        if (event.slot in 36..43) {
            val preview = previews[index]
            if (stack == null || stack.item !is DyeItem) return
            when (stack.get(DataComponents.DYE)) {
                DyeColor.RED -> {
                    preview.locked = true
                    preview.equipped = false
                    preview.empty = false
                }
                DyeColor.LIME -> {
                    preview.equipped = true
                    preview.locked = false
                    preview.empty = false
                }
                DyeColor.GRAY -> {
                    preview.empty = true
                    preview.equipped = false
                    preview.locked = false
                }
                else -> preview.equipped = false
            }
            if (preview.equipped) previews.forEach { if (it !== preview) it.equipped = false }
            return
        }
        if (event.slot >= 36) return
        previews[index].setArmorPiece(3 - event.slot / 9, stack)
    }

    override fun titleMatches(text: String): Boolean {
        val match = PAGE_PATTERN.find(text) ?: return false
        page = match.groups["page"]!!.value.toInt()
        return true
    }
}

/** The status dye under a set: red locked, lime equipped, grey empty. */
internal fun ItemStack.wardrobeDye(): DyeColor? = if (item is DyeItem) get(DataComponents.DYE) else null
