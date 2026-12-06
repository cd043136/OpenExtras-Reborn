package dev.cd.openextras_reborn.config.gui.cosmetics

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyGui.FONT_HEIGHT
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.settings.SettingsTheme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier

/**
 * The cosmetics screen's theme textures: the Edit Menu Theme when the screen is first laid out,
 * kept from then on (static fields set once in OpenExtras; the theme slider doesn't touch them).
 */
private object CosmeticsTheme {
    val edit: Identifier by lazy { GeneratedTextures.theme(OerConfig.editMenuTheme, "editbutton") }
    val filledStar: Identifier by lazy { GeneratedTextures.theme(OerConfig.editMenuTheme, "filledstar") }
    val unfilledStar: Identifier by lazy { GeneratedTextures.theme(OerConfig.editMenuTheme, "unfilledstar") }
}

/** The cosmetics screen drew its widgets at GUI scale 2 and scaled the mouse to match. */
private fun virtual(mouse: Int): Int = (mouse / CosmeticsScreen.scale).toInt()

/** A cosmetic's Buy button. Ported from OpenExtras config.gui.cosmetics.CosmeticToggleButton. */
class CosmeticToggleButton(id: Int, @JvmField var x: Int, @JvmField var y: Int, private val buttonWidth: Int, private val buttonHeight: Int) :
    LegacyButton(id, x, y, buttonWidth, buttonHeight, "") {
    @JvmField var active = true
    @JvmField var shown = true
    @JvmField var textColor = 0

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!shown) return
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        hovered = mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), (y - FONT_HEIGHT / 3.0).toFloat())
        pose.scale(0.25f, 0.25f)
        if (hovered) {
            pose.translate(-16.0f, -9.0f)
            pose.scale(1.12f, 1.12f)
        }
        LegacyGui.drawTexturedModalRect(g, CosmeticsTheme.edit, 0, 0, 0, 0, 256, 144, SettingsTheme.TINT_90)
        pose.popMatrix()
        val color = when {
            textColor != 0 -> textColor
            !active -> 10526880
            hovered -> 16777120
            else -> 14737632
        }
        LegacyGui.drawCenteredString(g, "Buy", x + buttonWidth / 2, (y - FONT_HEIGHT / 3.0 + (buttonHeight - 10) / 2).toInt(), color)
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        return active && shown && mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
    }
}

/** The favourite star in front of a cosmetic. Ported from OpenExtras config.gui.cosmetics.CosmeticFavoriteButton. */
class CosmeticFavoriteButton(id: Int, @JvmField var x: Int, @JvmField var y: Int, private val buttonWidth: Int, private val buttonHeight: Int, private val entry: CosmeticEntry) :
    LegacyButton(id, x, y, buttonWidth, buttonHeight, "") {
    @JvmField var active = true
    @JvmField var shown = true

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!shown) return
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        hovered = mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
        val texture = if (entry.favorite) CosmeticsTheme.filledStar else CosmeticsTheme.unfilledStar
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        if (hovered) {
            pose.translate((-buttonWidth / 8.0).toFloat(), (-buttonHeight / 8.0).toFloat())
            pose.scale(1.2f, 1.2f)
        }
        pose.scale(0.25f, 0.25f)
        LegacyGui.drawTexturedModalRect(g, texture, 0, 0, 0, 0, 64, 64, SettingsTheme.TINT_90)
        pose.popMatrix()
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
        val mx = virtual(mouseX)
        val my = virtual(mouseY)
        return active && shown && mx >= x && my >= y && mx < x + buttonWidth && my < y + buttonHeight
    }
}
