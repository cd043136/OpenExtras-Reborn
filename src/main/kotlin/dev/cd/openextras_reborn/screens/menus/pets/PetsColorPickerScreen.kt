package dev.cd.openextras_reborn.screens.menus.pets

import dev.cd.openextras_reborn.command.CommandColorPickerScreen
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * A colour picker drawn over the pets menu (it is never opened itself: the menu handler draws it
 * and hands it the input). E or Escape closes it and runs the close callback. A pet's picker
 * ([forPet]) also has "Favorite Color" and "Reset" boxes, the Chroma box moved left of them.
 *
 * Ported from OpenExtras screens.menus.pets.PetsColorPickerScreen, PetColorPickerScreen and
 * PetColorPickerScreen2.
 */
class PetsColorPickerScreen(private val forPet: Boolean) : CommandColorPickerScreen() {
    lateinit var favoriteButton: OerButton
        private set
    lateinit var resetButton: OerButton
        private set

    override fun initGui() {
        super.initGui()
        if (!forPet) return
        val center = width / 2
        val half = (16 + LegacyGui.font.width("Favorite Color")) / 2
        favoriteButton = OerButton(1002, center - half, (0.875 * height + 20.0).toInt(), "Favorite Color", false)
        buttonList.add(favoriteButton)
        resetButton = OerButton(1001, center + half + 10, (0.875 * height + 20.0).toInt(), "Reset", false)
        buttonList.add(resetButton)
        seeThroughButton.xPosition = center - half - 16 - 10 - LegacyGui.font.width("Chroma")
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_E || keyCode == LegacyInput.KEY_ESCAPE) {
            PetsMenuHandler.customScreen = null
            closeCallback?.invoke()
            return
        }
        super.keyTyped(typedChar, keyCode)
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val guiScale = PetsMenuScreen.guiScale
        val pose = g.pose()
        pose.pushMatrix()
        pose.scale(guiScale, guiScale)
        super.drawScreen(g, (mouseX / guiScale).toInt(), (mouseY / guiScale).toInt(), partialTicks)
        pose.popMatrix()
    }
}
