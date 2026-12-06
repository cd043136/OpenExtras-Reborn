package dev.cd.openextras_reborn.screens.menus.custommenu

import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.screens.guieditor.ItemIconButton
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.item.ItemStack

/**
 * The framed "Back" button under a custom menu, clicking chest slot [iconIndex].
 *
 * Ported from OpenExtras screens.menus.wardrobe.WardrobeSlotButton and
 * screens.menus.pets.MenuBackButton.
 */
class MenuBackButton(id: Int, x: Int, y: Int, iconIndex: Int, icons: Array<ItemStack?>?) :
    ItemIconButton(id, x, y, iconIndex, icons) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        width = 60
        height = 24
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        drawFrame(g)
        LegacyGui.drawStringNoShadow(g, "Back", xPosition + 30 - LegacyGui.font.width("Back") / 2, yPosition + 12 - 4, 864680)
    }
}
