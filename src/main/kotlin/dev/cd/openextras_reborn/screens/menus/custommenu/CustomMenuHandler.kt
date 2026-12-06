package dev.cd.openextras_reborn.screens.menus.custommenu

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.game.GuiOpenEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.item.ItemStack

/**
 * Replaces one of Hypixel's chest menus with a [CustomMenuScreen]: while [active], the chest stays
 * open underneath but the custom screen is drawn instead and gets the mouse and keys; clicks on it
 * become clicks on the chest's slots. [items] mirrors the chest's slots (null when empty).
 *
 * Ported from OpenExtras screens.menus.custommenu.CustomMenuHandler.
 */
abstract class CustomMenuHandler protected constructor(private val menuTitle: String) {
    /** The chest screen underneath. */
    var originalScreen: Screen? = null
    /** Whether the custom screen covers the chest. */
    var active = false
    var windowId = -1
    var items: Array<ItemStack?>? = null
    var originalWidth = 1920
    var originalHeight = 1080

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!active) return
        // 1.8.9's Hypixel filled its menus slot by slot; a modern client may get the whole chest at
        // once, so its contents are copied in too
        val items = items
        if (items != null) {
            for (slot in 0 until minOf(event.items.size, items.size, 54)) items[slot] = event.items[slot].takeUnless { it.isEmpty }
        }
        screen.initGui()
        screen.onItemsUpdated()
    }

    @SubscribeEvent
    open fun onSetSlot(event: SetSlotEvent) {
        if (!active) return
        storeSlot(event)
    }

    /** Copies a slot update into [items] (slots 0 to 53 only) and passes it on. */
    protected fun storeSlot(event: SetSlotEvent) {
        if (event.slot !in 0..53) return
        val items = items ?: return
        if (event.slot >= items.size) return
        items[event.slot] = event.stack.takeUnless { it.isEmpty }
        onSlotUpdated(event)
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!active) return
        event.isCanceled = true
        try {
            screen.handleMouseInput(event)
        } catch (_: Exception) {
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onKeyboardInputPre(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        if (!active) return
        event.isCanceled = true
        try {
            screen.handleKeyboardInput(event)
        } catch (_: Exception) {
        }
    }

    /** Lays the custom screen out at GUI scale 2, drawn at [CustomMenuScreen.guiScale] times that. */
    @SubscribeEvent
    fun onInitGuiPre(event: GuiScreenEvent.InitGuiEvent.Pre) {
        if (!active || event.gui !is AbstractContainerScreen<*>) return
        screen.guiScale = 2.0f / LegacyGui.scaleFactor
        originalWidth = event.gui.width
        originalHeight = event.gui.height
        originalScreen = event.gui
        screen.width = LegacyGui.displayWidth / 2
        screen.height = LegacyGui.displayHeight / 2
    }

    @SubscribeEvent
    fun onOpenWindow(event: OpenWindowEvent) {
        active = false
        if (!LocationTracker.onSkyblock || event.guiId != CHEST_GUI_ID) return
        windowId = event.windowId
        if (!isEnabled()) return
        val cleanText = TextCompat.stripFormatting(event.title.string)
        if (!updateActiveForTitle(cleanText)) return
        items = arrayOfNulls(event.slotCount)
    }

    @SubscribeEvent
    fun onGuiOpen(event: GuiOpenEvent) {
        if (!active) return
        if (event.gui !is ContainerScreen) {
            active = false
            return
        }
        if (!isEnabled()) active = false
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onDrawScreenPre(event: GuiScreenEvent.DrawScreenEvent.Pre) {
        if (!isEnabled()) active = false
        if (!active) return
        event.isCanceled = true
        screen.drawScreen(event.graphics, event.mouseX, event.mouseY, event.renderPartialTicks)
    }

    open fun titleMatches(text: String): Boolean = menuTitle == text

    protected fun updateActiveForTitle(cleanText: String): Boolean {
        active = titleMatches(cleanText)
        return active
    }

    protected abstract fun isEnabled(): Boolean

    protected abstract fun onSlotUpdated(event: SetSlotEvent)

    protected abstract val screen: CustomMenuScreen

    private companion object {
        const val CHEST_GUI_ID = "minecraft:chest"
    }
}
