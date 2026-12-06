package dev.cd.openextras_reborn.event.hooks

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.misc.MuseumHelper
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.AbstractSkullBlock

/**
 * Items drawn in GUIs and the hotbar.
 *
 * Ported from OpenExtras MixinRenderItem and MixinGuiIngame.
 */
object ItemRenderHooks {
    /**
     * Before an item is drawn in a GUI: its rarity background (Render Rarities Everywhere) and the
     * museum box (Render Museum Overlay Everywhere). Returns whether a larger head's scale was
     * pushed, to pop in [afterGuiItem].
     */
    @JvmStatic
    fun beforeGuiItem(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int): Boolean {
        if (stack.isEmpty) return false
        if (OerConfig.renderItemRarities && OerConfig.renderRaritiesEverywhere) RenderUtils.drawRarityBackground(graphics, stack, x, y)
        if (LocationTracker.onSkyblock && OerConfig.showUncollectedMuseumItems && OerConfig.renderMuseumOverlayEverywhere) {
            MuseumHelper.drawMuseumBox(graphics, stack, x, y)
        }
        if (!OerConfig.largerHeads || (stack.item as? BlockItem)?.block !is AbstractSkullBlock) return false
        // Larger Heads: 1.8.9 scaled head models by 1.2 about their centre.
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x + 8.0f, y + 8.0f)
        pose.scale(1.2f, 1.2f)
        pose.translate(-(x + 8.0f), -(y + 8.0f))
        return true
    }

    @JvmStatic
    fun afterGuiItem(graphics: GuiGraphicsExtractor) {
        graphics.pose().popMatrix()
    }

    /** A hotbar item's rarity background (Render Rarities In Hotbar). */
    @JvmStatic
    fun beforeHotbarItem(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int) {
        if (LocationTracker.onSkyblock && OerConfig.renderItemRarities && !OerConfig.renderRaritiesEverywhere && OerConfig.renderRaritiesInHotbar) {
            RenderUtils.drawRarityBackground(graphics, stack, x, y)
        }
    }
}
