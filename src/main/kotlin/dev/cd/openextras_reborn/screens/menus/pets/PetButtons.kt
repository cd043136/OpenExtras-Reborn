package dev.cd.openextras_reborn.screens.menus.pets

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color

/**
 * A pet in the pets menu: in the custom menu a coloured disc (or square) [scale] times 12 pixels
 * across centred on (x, y) with the pet's head on it, a fifth bigger while hovered; in the chest
 * look (Default Pets Menu) a 16×16 slot. The disc's colour says what the pet is (summoned,
 * favourite, custom colour, level or rarity), and its edge can show the XP progress. A pet the
 * profile doesn't know gets a "?".
 *
 * Ported from OpenExtras screens.menus.pets.PetButton and the pet drawing of PetsMenuScreen.
 */
open class PetButton private constructor(id: Int, val pet: PetEntry?, x: Int, y: Int, size: Int, var scale: Float) :
    LegacyButton(id, x, y, size, size, "") {
    var drawScale = scale

    /** A pet in the custom menu. */
    constructor(id: Int, pet: PetEntry?, x: Int, y: Int) : this(id, pet, x, y, 43, 1.8f)

    /** A pet in a chest slot (Default Pets Menu). */
    constructor(id: Int, pet: PetEntry?, x: Int, y: Int, @Suppress("UNUSED_PARAMETER") slot: Boolean) : this(id, pet, x, y, 16, 1.0f)

    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!visible) return
        val pet = pet ?: return
        val stack = pet.stack ?: return
        drawScale = scale
        if (OerConfig.defaultPetsMenu) {
            hovered = !PetsMenuScreen.dragging && PetsMenuScreen.isMouseOver(mouseX, mouseY, xPosition, yPosition, drawScale)
            drawInSlot(g, pet)
        } else {
            hovered = PetsMenuScreen.isMouseOver(mouseX, mouseY, xPosition, yPosition, drawScale) && !PetsMenuScreen.dragging
            if (hovered) drawScale *= 1.2f
            drawIcon(g, pet, stack)
        }
        if ((OerConfig.reorganizePetsMenu || OerConfig.customPetColorsEnabled || OerConfig.customPetSkins) && pet.missingUuid) {
            val width = LegacyGui.font.width("?")
            if (OerConfig.defaultPetsMenu) {
                LegacyGui.drawStringNoShadow(g, "?", xPosition + 8 - width / 2, yPosition + 8 - 4, 16711680)
            } else {
                val pose = g.pose()
                pose.pushMatrix()
                pose.translate((xPosition - width).toFloat(), (yPosition - 5).toFloat())
                pose.scale(3.0f, 3.0f)
                LegacyGui.drawStringNoShadow(g, "?", 0, 0, 0)
                pose.popMatrix()
            }
        }
    }

    override fun mousePressed(mouseX: Int, mouseY: Int): Boolean = enabled && visible && hovered

    fun withVisible(visible: Boolean): PetButton {
        this.visible = visible
        return this
    }

    /** The chest look: the disc or square behind the head in a 16×16 slot, white when hovered. */
    private fun drawInSlot(g: GuiGraphicsExtractor, pet: PetEntry) {
        val x = xPosition
        val y = yPosition
        if (!PetsMenuScreen.dragging) drawBadge(g, pet, x + 4, y + 4, 8)
        if (hovered) LegacyGui.drawRect(g, x, y, x + 16, y + 16, -2130706433)
        val stack = pet.stack ?: return
        RenderUtils.renderItem(g, stack, x, y)
        g.itemDecorations(LegacyGui.font, stack, x, y)
    }

    /** The custom look: the badge and head, [drawScale] times 16 pixels, centred on the button. */
    private fun drawIcon(g: GuiGraphicsExtractor, pet: PetEntry, stack: net.minecraft.world.item.ItemStack) {
        val x = (xPosition - 7.0f * drawScale).toInt()
        val y = (yPosition - 7.0f * drawScale).toInt()
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(drawScale, drawScale)
        if (!PetsMenuScreen.dragging) drawBadge(g, pet, 2, 2, 12)
        RenderUtils.renderItem(g, stack, 0, 0)
        pose.popMatrix()
    }

    /**
     * The disc (or square, Square Pet Icons) of [size] at ([x], [y]) in the pet's colour, inside
     * a progress ring or frame with Show Percentage.
     */
    private fun drawBadge(g: GuiGraphicsExtractor, pet: PetEntry, x: Int, y: Int, size: Int) {
        val color = highlightColor(pet)
        if (OerConfig.showPercentageInMenu) {
            if (OerConfig.squarePetIcons) {
                RenderUtils.drawCenteredSquare(g, x + 1, y + 1, size - 2, color)
                if (OerConfig.useChromaPercentage) {
                    RenderUtils.drawChromaSquareProgress(g, x, y, size, pet.progress)
                } else {
                    RenderUtils.drawSquareProgress(g, x, y, size, pet.progress, OerConfig.percentageColor, color)
                }
            } else {
                RenderUtils.drawFilledCircle(g, x, y, size, -15461356)
                if (OerConfig.useChromaPercentage) {
                    RenderUtils.drawChromaPieProgress(g, x, y, size, pet.progress)
                } else {
                    RenderUtils.drawPieProgress(g, x, y, size, pet.progress, OerConfig.percentageColor)
                }
                RenderUtils.drawFilledCircle(g, x + 1, y + 1, size - 1, color)
            }
        } else if (OerConfig.squarePetIcons) {
            RenderUtils.drawCenteredSquare(g, x, y, size, color)
        } else {
            RenderUtils.drawFilledCircle(g, x, y, size, color)
        }
    }

    private companion object {
        /**
         * Summoned (Show Selected Pet), favourite, custom colour (chroma for -1), then by level
         * (Pet Colors) or rarity (Render Pet Rarities), else dark grey.
         */
        fun highlightColor(pet: PetEntry): Int {
            if (OerConfig.showSelectedPet && pet.summoned) return OerConfig.selectedPetColor
            if (OerConfig.allowFavoritingPets && pet.favorite) return OerConfig.favoritesColor
            if (OerConfig.customPetColorsEnabled && pet.hasCustomColor) {
                if (pet.customColor == -1) {
                    val rgb = Color.HSBtoRGB((System.currentTimeMillis() % 4000L).toFloat() / 4000.0f, 1.0f, 1.0f)
                    return ColorUtils.argbToInt(255, rgb shr 16 and 255, rgb shr 8 and 255, rgb and 255)
                }
                return pet.customColor
            }
            if (OerConfig.petColors) {
                val level = pet.level
                return when {
                    level >= 101 -> ColorUtils.argbToInt(150, 240, 26, 240)
                    level >= 95 -> ColorUtils.argbToInt(150, 255, 0, 0)
                    level >= 90 -> ColorUtils.argbToInt(150, 230, 166, 31)
                    level >= 80 -> ColorUtils.argbToInt(150, 247, 237, 56)
                    level >= 60 -> ColorUtils.argbToInt(150, 183, 247, 56)
                    level >= 30 -> ColorUtils.argbToInt(150, 56, 247, 192)
                    else -> ColorUtils.argbToInt(150, 176, 234, 247)
                }
            }
            val rarity = pet.rarity
            if (OerConfig.renderPetRarities && rarity != null) return rarity.rgb and -1325400065
            return -15461356
        }
    }
}

/**
 * A pet in a grid of its own: the favourites bar or the search results. The grid is
 * [COLUMNS] wide and [ROWS] high, its rows centred; each button takes the next place.
 *
 * Ported from OpenExtras screens.menus.pets.PetGridButton.
 */
class PetGridButton(pet: PetEntry) : PetButton(-100 - nextIndex, pet, 0, 0) {
    private val index = nextIndex++

    /** Puts the button in its place of a grid centred on ([x], [y]). */
    fun layout(x: Int, y: Int) {
        var column = index
        var row = 0
        while (column >= COLUMNS) {
            row++
            column -= COLUMNS
        }
        var rowSize = nextIndex
        if (row < ROWS - 1) {
            rowSize = COLUMNS
        } else {
            while (rowSize > COLUMNS) rowSize -= COLUMNS
        }
        val menuScale = PetsMenuScreen.menuScale
        val yOffset = ((row - ROWS / 2.0) * 50.0 * menuScale).toInt()
        if (OerConfig.defaultPetsMenu) {
            val spacing = 9
            yPosition = y + spacing + yOffset - 8
            val rowWidth = (rowSize - 1) * spacing
            xPosition = x - rowWidth + 2 * spacing * column - 8
        } else {
            val spacing = 25
            yPosition = (y + spacing * menuScale - 2.0f + yOffset).toInt()
            val rowWidth = ((rowSize - 1) * spacing * menuScale).toInt()
            xPosition = (x - rowWidth + 2 * spacing * menuScale * column - 2.0f).toInt()
        }
    }

    companion object {
        var COLUMNS = 7
        var ROWS = 1

        /** How many grid buttons have been made since the grid was last cleared. */
        var nextIndex = 0
    }
}

/**
 * An on/off box that shows [tooltip] while hovered; [shownWhen], if given, decides each frame
 * whether it is visible.
 *
 * Ported from OpenExtras screens.menus.pets.ShowPercentageButton, MoveElementsButton,
 * ResetPetOrderButton, EditPetSkinsButton and their tooltips.
 */
class TooltipOerButton(
    id: Int, x: Int, y: Int, text: String, toggled: Boolean,
    private val tooltip: List<String>,
    private val shownWhen: (() -> Boolean)? = null,
) : OerButton(id, x, y, text, toggled) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        shownWhen?.let { visible = it() }
        super.drawButton(g, mouseX, mouseY)
        if (hovered && visible) LegacyGui.drawHoveringText(g, tooltip, mouseX, mouseY)
    }
}

/**
 * The colour wheel next to Show Percentage, 24×24 and a fifth bigger while hovered; it opens the
 * percentage colour picker.
 *
 * Ported from OpenExtras screens.menus.pets.PercentageColorButton.
 */
class PercentageColorButton(id: Int, x: Int, y: Int) : OerButton(id, x, y, "", false) {
    override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        width = 24
        height = 24
        if (!visible) return
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(xPosition.toFloat(), yPosition.toFloat())
        pose.scale(0.09375f, 0.09375f)
        if (hovered) {
            pose.scale(1.2f, 1.2f)
            pose.translate(-5.0f, -5.0f)
        }
        LegacyGui.drawModalRectWithCustomSizedTexture(g, GeneratedTextures.chromaWheel(), 0, 0, 0.0f, 0.0f, 256, 256, 256, 256)
        pose.popMatrix()
    }
}
