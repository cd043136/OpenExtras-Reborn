package dev.cd.openextras_reborn.config.gui.waypoints

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyTextField
import dev.cd.openextras_reborn.common.tracker.WaypointStore
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import java.awt.Color

/**
 * Import and export of waypoint folders, opened by the folders screen's Sharing button: a box
 * for the shared text with Import, Import from Clipboard and Export ALL (which fills the box with
 * every folder), and an "Ingame Confirmation" switch (report folders that already exist). A
 * successful import goes back to the folders.
 *
 * OpenExtras showed this as a separate desktop window, which the game can't open any more
 * (it runs without desktop windowing); this screen has the same controls and texts.
 * Ported from OpenExtras common.tracker.WaypointStore.openImportExportWindow.
 */
class WaypointSharingScreen(private val parentScreen: Screen?) : OerScreen() {
    private lateinit var textField: LegacyTextField
    private lateinit var confirmBox: OerButton
    private var failed = false

    override fun initGui() {
        super.initGui()
        val text = if (::textField.isInitialized) textField.text else ""
        val confirm = !::confirmBox.isInitialized || confirmBox.toggled
        textField = LegacyTextField(0, width / 2 - 150, height / 2 - 38, 300, 20).apply {
            maxStringLength = Int.MAX_VALUE
            setText(text)
            setFocused(true)
        }
        buttonList.add(LegacyButton(1, width / 2 - 150, height / 2 - 8, 95, 20, "Import"))
        buttonList.add(LegacyButton(2, width / 2 - 50, height / 2 - 8, 100, 20, "Import from Clipboard"))
        buttonList.add(LegacyButton(3, width / 2 + 55, height / 2 - 8, 95, 20, "Export ALL"))
        confirmBox = OerButton(4, width / 2 - 150, height / 2 + 22, "Ingame Confirmation", confirm)
        buttonList.add(confirmBox)
    }

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 128).rgb, Color(0, 0, 0, 192).rgb)
        LegacyGui.drawCenteredString(g, "§fImport / Export Waypoints", width / 2, 24, 0)
        LegacyGui.drawString(g, "Waypoints:", width / 2 - 150, height / 2 - 50, Color.white.rgb)
        textField.drawTextBox(g)
        LegacyGui.drawCenteredString(
            g, "Exporting here exports ALL Waypoints. Choose specific ones ingame.", width / 2, height / 2 + 50, 0xA0A0A0,
        )
        if (failed) LegacyGui.drawCenteredString(g, "Something went wrong.. Check info provided.", width / 2, height / 2 + 66, 0xFF5555)
    }

    override fun actionPerformed(button: LegacyButton) {
        when (button.id) {
            1 -> importText(textField.text, confirmBox.toggled)
            2 -> importText(LegacyInput.clipboard, true)
            3 -> textField.setText(WaypointStore.exportAllBase64())
        }
    }

    private fun importText(text: String, confirm: Boolean) {
        failed = !runCatching { WaypointStore.importWaypoints(text, confirm) }.getOrDefault(false)
        if (!failed) displayGuiScreen(parentScreen)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            displayGuiScreen(parentScreen)
            return
        }
        textField.textboxKeyTyped(typedChar, keyCode)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        textField.mouseClicked(mouseX, mouseY, mouseButton)
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun updateScreen() {
        textField.updateCursorCounter()
    }
}
