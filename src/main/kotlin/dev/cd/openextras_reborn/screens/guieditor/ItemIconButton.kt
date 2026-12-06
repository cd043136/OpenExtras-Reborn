package dev.cd.openextras_reborn.screens.guieditor

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.RenderUtils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * A 16×16 framed item button. It shows [icon], or the [iconIndex]th of [icons] (a menu's slots, so
 * a click can be passed on to that slot).
 *
 * Ported from OpenExtras screens.guieditor.ItemIconButton.
 */
open class ItemIconButton private constructor(id: Int, x: Int, y: Int) : LegacyButton(id, x, y, 16, 16, "") {
    var icon: ItemStack? = null
    var icons: Array<ItemStack?>? = null
    var iconIndex = 0
        private set

    constructor(id: Int, x: Int, y: Int, icon: ItemStack?) : this(id, x, y) {
        this.icon = icon
    }

    constructor(id: Int, x: Int, y: Int, iconIndex: Int, icons: Array<ItemStack?>?) : this(id, x, y) {
        this.iconIndex = iconIndex
        this.icons = icons
    }

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        drawFrame(g)
        val icon = icon
        if (icon != null) {
            RenderUtils.renderItem(g, icon, xPosition, yPosition)
            return
        }
        val stack = icons?.get(iconIndex) ?: return
        RenderUtils.renderItem(g, stack, xPosition, yPosition)
    }

    protected fun drawFrame(g: GuiGraphicsExtractor) {
        LegacyGui.drawRect(g, xPosition - 1, yPosition - 1, xPosition + width + 1, yPosition + height + 1, -16235438)
        LegacyGui.drawRect(g, xPosition, yPosition, xPosition + width, yPosition + height, -5781039)
    }

    /** [icon], else the [iconIndex]th of [icons] (null for an empty slot), else a boat. */
    val currentIcon: ItemStack?
        get() {
            icon?.let { return it }
            val icons = icons ?: return DEFAULT_ICON
            return icons[iconIndex]
        }

    private companion object {
        val DEFAULT_ICON by lazy { ItemStack(Items.OAK_BOAT) }
    }
}
