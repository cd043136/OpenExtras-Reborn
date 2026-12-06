package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.TextAlignment
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import java.awt.Color
import kotlin.math.cos
import kotlin.math.sin

/**
 * Passes skill XP gains to the active pet, and keeps the Exp Share pets the Active Pet display
 * circles around the icon.
 *
 * Ported from OpenExtras features.PetXpTracker.
 */
object PetXpTracker {
    var pets: List<PetData> = ArrayList()

    fun init() {
        PetDisplayHud()
    }

    fun onSkillXpGained(text: String) {
        val pet = PetData.activePet ?: return
        try {
            if (OerConfig.showActivePet) pet.onXpMessage(text)
        } catch (_: Exception) {
        }
    }

    /** The rarity colour of [pet]'s tier, white for Common and anything unknown. */
    fun rarityColor(pet: PetData): Int = when (pet.tier) {
        "Mythic" -> 14684872
        "Legendary" -> 16755200
        "Epic" -> 11141290
        "Rare" -> 5592575
        "Uncommon" -> 5635925
        else -> 16777215
    }
}

/**
 * Active Pet: the pet's name and XP as text, with the Exp Share pets below in smaller text; or
 * (Icon Display) its head on a disc ringed by its progress, the Exp Share pets circling it at
 * Change Revolution Per Min turns a minute, and optionally the text beside it.
 *
 * Ported from OpenExtras features.PetDisplayHud.
 */
class PetDisplayHud : HudElement("Active Pet", 0.289f, 0.385f), SlowTickListener {
    init {
        TickDispatcher.register(this)
    }

    /** Only the text display can be moved. */
    override fun isMovable() = !OerConfig.useIconDisplay

    override fun getHeight(): Int = when {
        OerConfig.useIconDisplay -> 48
        OerConfig.showExpSharedPets -> 20 + PetXpTracker.pets.size * 10 + 5
        else -> 10
    }

    override fun getWidth(): Int = when {
        !OerConfig.useIconDisplay -> measuredWidth
        OerConfig.addPetTextDisplay -> 120
        else -> 48
    }

    override fun isEnabled() = OerConfig.showActivePet

    override fun render() {
        currentRow = 0
        if (!OerConfig.useIconDisplay) {
            renderText()
            return
        }
        val pose = HudManager.graphics.pose()
        pose.translate(8.0f, 8.0f)
        pose.scale(2.0f, 2.0f)
        val pet = PetData.activePet
        if (pet == null) {
            drawNotAvailable()
            return
        }
        drawPetIcon(pet)
        var orbiting = false
        if (OerConfig.showExpSharedPets && PetXpTracker.pets.isNotEmpty()) {
            // The spacing divides by the whole pet list, as in OpenExtras.
            val step = Math.PI * 2 / PetData.petList.size
            PetXpTracker.pets.forEachIndexed { i, shared ->
                drawOrbitingPet(shared, step * i + System.currentTimeMillis() * OerConfig.changeRevolutionPerMin * 2.0 * Math.PI / 60000.0)
            }
            orbiting = true
        }
        pose.scale(0.5f, 0.5f)
        pose.translate(-8.0f, -8.0f)
        if (!OerConfig.addPetTextDisplay) return
        val x = 54 + if (orbiting) 15 else 0
        pose.translate(x.toFloat(), 6.0f)
        drawPetRow(PetXpTracker.rarityColor(pet), pet.namePrefix)
        drawPetRow(PetXpTracker.rarityColor(pet), pet.xpSuffix)
        pose.translate(-x.toFloat(), -6.0f)
    }

    private fun renderText() {
        val pet = PetData.activePet
        if (pet == null) {
            drawPetRow(16755200, "No Pet Equipped")
        } else {
            drawPetRow(PetXpTracker.rarityColor(pet), pet.displayText)
        }
        if (!OerConfig.showExpSharedPets || PetData.petList.isEmpty() || PetData.activePet == null) return
        drawPetRow(3468261, "-------")
        currentRow++
        val pose = HudManager.graphics.pose()
        pose.scale(0.7f, 0.7f)
        for (shared in PetXpTracker.pets) drawScaledLine(PetXpTracker.rarityColor(shared), shared.displayText)
        pose.scale(1.4285715f, 1.4285715f)
    }

    /** A red "N/A", left aligned, then the icon scale undone. */
    private fun drawNotAvailable() {
        val saved = alignment
        alignment = TextAlignment.LEFT
        drawString("N/A", 0, HudManager.font.lineHeight / 2, 16711680)
        alignment = saved
        val pose = HudManager.graphics.pose()
        pose.scale(0.5f, 0.5f)
        pose.translate(-8.0f, -8.0f)
    }

    /** Like a label-only row, except right aligned text ignores the label/value spacing. */
    private fun drawPetRow(color: Int, text: String) {
        val y = currentRow * 10
        when (alignment) {
            TextAlignment.LEFT -> drawStyledString(text, 0, y, color)
            TextAlignment.CENTERED -> drawStyledString("$text  ", getWidth() / 2 - HudManager.font.width("$text  ") / 2, y, color)
            else -> drawStyledString(text, getWidth() - HudManager.font.width(text), y, color)
        }
        currentRow++
    }

    /** A row drawn at 0.7 scale, its alignment worked out at full size. */
    private fun drawScaledLine(color: Int, text: String) {
        when (alignment) {
            TextAlignment.LEFT -> {
                drawRow(color, text, "")
                return
            }
            TextAlignment.CENTERED ->
                drawStyledString(text, (getWidth() / 2 / 0.7 - HudManager.font.width(text) / 2).toInt(), currentRow * 10, color)
            else -> drawStyledString(text, (getWidth() / 0.7 - HudManager.font.width(text)).toInt(), currentRow * 10, color)
        }
        currentRow++
    }

    /** The disc: a dark ring filled to the pet's progress (cyan or chroma), grey, then the rarity colour. */
    private fun drawPetIcon(pet: PetData) {
        val g = HudManager.graphics
        circle(12, -15461356)
        if (OerConfig.iconChromaPercentage) {
            RenderUtils.drawChromaPieProgress(g, 8 - 6, 8 - 6, 12, pet.progressPercent / 100.0f)
        } else {
            RenderUtils.drawPieProgress(g, 8 - 6, 8 - 6, 12, pet.progressPercent / 100.0f, Color.cyan.rgb)
        }
        circle(11, Color.lightGray.darker().rgb)
        circle(8, pet.color)
        pet.displayStack?.let { renderItemStack(it) }
    }

    /** An Exp Share pet a third the size, 17 pixels out at [angle]. */
    private fun drawOrbitingPet(pet: PetData, angle: Double) {
        val g = HudManager.graphics
        val pose = g.pose()
        val dx = (17.0 * cos(angle)).toFloat()
        val dy = (17.0 * sin(angle)).toFloat()
        pose.translate(dx, dy)
        pose.translate(5.2f, 5.2f)
        pose.scale(0.33333334f, 0.33333334f)
        RenderUtils.drawPieProgress(g, 8 - 6, 8 - 6, 12, pet.progressPercent / 100.0f, Color.cyan.rgb)
        circle(11, Color.lightGray.darker().rgb)
        circle(8, pet.color)
        pet.displayStack?.let { renderItemStack(it) }
        pose.scale(3.0f, 3.0f)
        pose.translate(-5.2f, -5.2f)
        pose.translate(-dx, -dy)
    }

    /** A disc of [radius] centred on (8, 8). */
    private fun circle(radius: Int, color: Int) {
        RenderUtils.drawFilledCircle(HudManager.graphics, 8 - radius / 2, 8 - radius / 2, radius, color)
    }

    override fun renderPreview() {
        if (!OerConfig.useIconDisplay) {
            render()
            return
        }
        val pose = HudManager.graphics.pose()
        pose.translate(8.0f, 8.0f)
        pose.scale(2.0f, 2.0f)
        drawNotAvailable()
    }

    /** The text display is 120 wide, plus room for the XP, total XP and percentage shown. */
    override fun onTick() {
        if (OerConfig.useIconDisplay) return
        measuredWidth = 120
        if (OerConfig.showPetExp) {
            measuredWidth += 70
            if (OerConfig.useTotalPetExp) measuredWidth += 30
        }
        if (OerConfig.showPercentNeeded) measuredWidth += 30
    }
}
