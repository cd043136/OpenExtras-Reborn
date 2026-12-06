package dev.cd.openextras_reborn.screens.menus.wardrobe

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.screens.guieditor.FakePlayerEntity
import dev.cd.openextras_reborn.screens.guieditor.ItemIconButton
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import dev.cd.openextras_reborn.screens.menus.custommenu.CustomMenuHandler
import dev.cd.openextras_reborn.screens.menus.custommenu.CustomMenuScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.joml.Quaternionf
import org.joml.Vector2f
import org.joml.Vector3f
import kotlin.math.atan

/**
 * The custom wardrobe: the two pages' 18 sets as players in two rows inside a frame, the page not
 * shown greyed out. Clicking a player equips that set, clicking the greyed row turns the page,
 * the number keys 1 to 9 equip too; hovering a piece shows its lore (Show Lore).
 *
 * Ported from OpenExtras screens.menus.wardrobe.WardrobeMenuScreen.
 */
class WardrobeMenuScreen(handler: CustomMenuHandler) : CustomMenuScreen(handler) {
    override fun onItemsUpdated() {
        if (previews.isEmpty()) {
            for (i in 0 until 18) previews.add(WardrobePreviewPlayer(i))
        }
        val items = handler.items!!
        for (i in 0 until 9) {
            val status = items[i + 36] ?: continue
            val dye = status.wardrobeDye() ?: continue
            val preview = previews[if (WardrobeMenuHandler.page == 2) i + 9 else i]
            preview.equipped = dye == DyeColor.LIME
            preview.isInvisible = false
            preview.setArmorPiece(3, items[i])
            preview.setArmorPiece(2, items[i + 9])
            preview.setArmorPiece(1, items[i + 18])
            preview.setArmorPiece(0, items[i + 27])
            if (dye == DyeColor.RED) {
                preview.locked = true
                preview.setArmorPiece(3, named(ItemStack(Items.BEDROCK), "§cLocked"))
            } else if (dye == DyeColor.GRAY) {
                preview.setArmorPiece(3, named(ItemStack(Items.GLASS), "§aOpen"))
            }
            if (preview.equipped) previews.forEach { if (it !== preview) it.equipped = false }
        }
        buttonList.clear()
        buttonList.add(OerButton(-100, width - 150, height - 120, "Custom Menu", OerConfig.customWardrobeMenu))
        buttonList.add(OerButton(-1, width - 150, height - 90, "Edit Sets", showVanilla))
        buttonList.add(OerButton(0, width - 150, height - 60, "Show Lore", OerConfig.wardrobeLore))
        buttonList.add(OerButton(1, width - 150, height - 30, "Player Head Movement", OerConfig.playerHeadMovement))
        buttonList.add(WardrobeBackButton(8, width / 2 - 30, (height / 2 + 125.0f * heightScale + 5.0f).toInt(), 48, items))
    }

    private fun named(stack: ItemStack, name: String): ItemStack {
        stack.set(DataComponents.CUSTOM_NAME, TextCompat.fromLegacy(name))
        return stack
    }

    /** The number keys 1 to 9 equip that set of the page. */
    override fun onKeyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode < 2 || keyCode > 10) return
        clickSlot(keyCode - 2 + 36)
    }

    override fun drawMenuBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {}

    override fun drawMenuForeground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val centerX = width / 2
        val centerY = height / 2
        if (previews.size != 18) return
        val spacing = 60
        val firstX = centerX + spacing / 2 - spacing * 9 / 2
        val left = firstX - 10 - 30
        val top = centerY - 85
        val right = firstX + 550 - 30
        val bottom = centerY + 15 + 100
        val middle = bottom - 100
        val frame = -16282461
        LegacyGui.drawRect(g, left, top, right, top - 3, frame)
        LegacyGui.drawRect(g, right - 3, top, right, bottom, frame)
        LegacyGui.drawRect(g, left, middle, right, middle - 3, frame)
        LegacyGui.drawRect(g, left, bottom, right, bottom + 3, frame)
        LegacyGui.drawRect(g, left, top, left + 3, bottom, frame)
        val shadeTop = top + if (WardrobeMenuHandler.page == 1) 100 else 0
        val shadeBottom = middle + if (WardrobeMenuHandler.page == 1) 100 else 0
        selectedPreview = null
        for (i in 0 until 9) {
            val x = firstX + i * spacing
            drawPreview(g, x, centerY, 40, x - mouseX, centerY * 9 / 8 - mouseY, mouseX, mouseY, previews[i])
        }
        for (i in 0 until 9) {
            val x = firstX + i * spacing
            drawPreview(g, x, 100 + centerY, 40, x - mouseX, 100 + centerY * 9 / 8 - mouseY, mouseX, mouseY, previews[i + 9])
        }
        // over the players (1.8.9 drew it 300 higher)
        g.nextStratum()
        LegacyGui.drawRect(g, left + 3, shadeTop, right - 3, shadeBottom, -1870032223)
        mouseInArea = mouseX > left + 3 && mouseX < right - 3 && mouseY > shadeTop && mouseY < shadeBottom
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        super.mouseClicked(mouseX, mouseY, mouseButton)
        if (mouseInArea) {
            when (WardrobeMenuHandler.page) {
                1 -> clickSlot(53)
                2 -> clickSlot(45)
            }
            return
        }
        val preview = selectedPreview ?: return
        if (!preview.locked) clickSlot(preview.slotIndex % 9 + 36)
    }

    override fun actionPerformed(button: LegacyButton) {
        if (!button.visible) return
        if (button is OerButton) {
            val toggled = button.toggled
            when (button.id) {
                0 -> OerConfig.wardrobeLore = toggled
                -100 -> {
                    OerConfig.customWardrobeMenu = toggled
                    if (!toggled) handler.originalScreen?.init(handler.originalWidth, handler.originalHeight)
                }
                1 -> OerConfig.playerHeadMovement = toggled
                -1 -> {
                    handler.active = !toggled
                    showVanilla = toggled
                    if (toggled) handler.originalScreen?.init(handler.originalWidth, handler.originalHeight)
                }
            }
            return
        }
        if (button is ItemIconButton) clickSlot(button.iconIndex)
    }

    /**
     * One set: [preview] standing at ([x], [y]), [size] pixels per block, looking towards the
     * mouse ([dx], [dy] away). The piece under the mouse is picked by height, and on the shown
     * page the hovered player is drawn a tenth bigger and can be clicked.
     */
    private fun drawPreview(g: GuiGraphicsExtractor, x: Int, y: Int, size: Int, dx: Int, dy: Int, mouseX: Int, mouseY: Int, preview: WardrobePreviewPlayer) {
        var scale = size
        var hoveredArmor: ItemStack? = null
        val onShownPage = preview.slotIndex / 9 == WardrobeMenuHandler.page - 1
        val relY = mouseY - y
        if (dx > -20 && dx < 20 && relY < 5 && relY > -80) {
            if (onShownPage) selectedPreview = preview
            val piece = when {
                relY < -60 -> 3
                relY < -32 -> 2
                relY < -11 -> 1
                else -> 0
            }
            hoveredArmor = preview.getCurrentArmor(piece)
            if (onShownPage) scale = (scale * 1.1f).toInt()
        }
        if (preview.equipped) LegacyGui.drawRect(g, x - 25, y - 80, x + 25, y + 10, -15279325)
        drawPlayer(g, x, y, scale, dx, dy, preview)
        if (hoveredArmor != null && OerConfig.wardrobeLore) {
            val at = g.pose().transformPosition(mouseX.toFloat(), mouseY.toFloat(), Vector2f())
            g.setTooltipForNextFrame(font, hoveredArmor, at.x.toInt(), at.y.toInt())
        }
    }

    /**
     * 1.8.9 drew the player tilted 25° towards the viewer, its body turned by `atan(dx / 40) * 20`,
     * its head by twice that and its pitch `-atan(dy / 40) * 20` (Player Head Movement), or facing
     * forward looking 10° up.
     */
    private fun drawPlayer(g: GuiGraphicsExtractor, x: Int, y: Int, size: Int, dx: Int, dy: Int, preview: WardrobePreviewPlayer) {
        val state = mc.entityRenderDispatcher.getRenderer(preview).createRenderState(preview, 1.0f)
        state.shadowPieces.clear()
        state.outlineColor = 0
        if (state is LivingEntityRenderState) {
            if (OerConfig.playerHeadMovement) {
                val xAngle = atan(dx / 40.0f)
                state.bodyRot = 180.0f + xAngle * 20.0f
                state.yRot = xAngle * 20.0f
                state.xRot = -atan(dy / 40.0f) * 20.0f
            } else {
                state.bodyRot = 180.0f
                state.yRot = 0.0f
                state.xRot = -10.0f
            }
            state.boundingBoxWidth /= state.scale
            state.boundingBoxHeight /= state.scale
            state.scale = 1.0f
        }
        val tilt = Quaternionf().rotateX(25.0f * (Math.PI.toFloat() / 180.0f))
        val rotation = Quaternionf().rotateZ(Math.PI.toFloat()).mul(tilt)
        // the picture is placed in screen units, outside the menu's scaling
        val halfWidth = (state.boundingBoxWidth * size).toInt().coerceAtLeast(1)
        val height = (state.boundingBoxHeight * size).toInt()
        val pose = g.pose()
        val topLeft = pose.transformPosition((x - halfWidth).toFloat(), (y - height).toFloat(), Vector2f())
        val bottomRight = pose.transformPosition((x + halfWidth).toFloat(), y.toFloat(), Vector2f())
        val translation = Vector3f(0f, state.boundingBoxHeight / 2.0f, 0f)
        g.entity(
            state, size * guiScale, translation, rotation, tilt,
            topLeft.x.toInt(), topLeft.y.toInt(), bottomRight.x.toInt(), bottomRight.y.toInt(),
        )
    }

    override fun onMenuClosed() {
        ConfigManager.save()
    }

    companion object {
        val previews = ArrayList<WardrobePreviewPlayer>()
        private var selectedPreview: WardrobePreviewPlayer? = null
        private var mouseInArea = false

        /** "Edit Sets": Hypixel's own chest is shown. */
        var showVanilla = false
    }
}

/** A wardrobe set shown as a player. [slotIndex] is 0 to 17 over both pages. */
class WardrobePreviewPlayer(val slotIndex: Int) : FakePlayerEntity() {
    var equipped = false
    var locked = false
    var empty = false
}

/** The Back button under the wardrobe (slot 48). Ported from OpenExtras screens.menus.wardrobe.WardrobeSlotButton. */
private class WardrobeBackButton(id: Int, x: Int, y: Int, iconIndex: Int, icons: Array<ItemStack?>) :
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
