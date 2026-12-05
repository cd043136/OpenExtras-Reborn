package dev.cd.openextras_reborn.screens

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.screens.guieditor.AutoWidthFlatButton
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier

/**
 * The settings screen's "Updater" page: the banner, the running and latest versions and a
 * "Check for Updates" button. Update checks are disabled, so the button does nothing and the
 * latest version reads "Update checks are disabled".
 *
 * Ported from OpenExtras screens.PatchNotesScreen.
 */
class PatchNotesScreen private constructor() : OerScreen() {
    override fun initGui() {
        super.initGui()
        buttonList.add(AutoWidthFlatButton(0, width / 2, 7 * height / 24 + 102, "Check for Updates"))
    }

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawRect(g, 0, 0, width, height, 0x20000000)
        val bannerScale = width / 4.0f / 960.0f
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate((3 * width / 8).toFloat(), (height / 40).toFloat())
        pose.scale(bannerScale, bannerScale)
        LegacyGui.drawModalRectWithCustomSizedTexture(g, BANNER, 0, 0, 0f, 0f, 960, 540, 960, 540)
        pose.popMatrix()

        pose.pushMatrix()
        pose.translate((width / 2).toFloat(), (7 * height / 24).toFloat())
        pose.scale(2.0f, 2.0f)
        LegacyGui.drawCenteredString(g, "Current Version:", 0, 0, 15876147)
        LegacyGui.drawCenteredString(g, VERSION, 0, 10, 11449528)
        LegacyGui.drawCenteredString(g, "Latest Version:", 0, 23, 1944767)
        LegacyGui.drawCenteredString(g, "Update checks are disabled", 0, 33, 11449528)
        pose.popMatrix()
    }

    companion object {
        private val BANNER: Identifier =
            Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "textures/gui/patch_notes_banner.png")

        private val VERSION: String = FabricLoader.getInstance().getModContainer(OpenExtrasReborn.MOD_ID)
            .map { it.metadata.version.friendlyString }.orElse("")

        val instance: PatchNotesScreen by lazy { PatchNotesScreen() }
    }
}
