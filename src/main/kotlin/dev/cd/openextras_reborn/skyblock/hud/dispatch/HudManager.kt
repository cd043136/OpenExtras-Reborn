package dev.cd.openextras_reborn.skyblock.hud.dispatch

import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.screens.guieditor.GuiEditorScreen
import dev.cd.openextras_reborn.screens.guieditor.GuiElementOptionsScreen
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import java.util.concurrent.ConcurrentHashMap

/**
 * Draws every registered HUD element at its place and scale, after the experience bar, and the
 * big centred title some features show for a few seconds.
 *
 * Ported from OpenExtras skyblock.hud.dispatch.HudManager.
 */
object HudManager {
    /** Every element's settings by name, as the config file saves them. Concurrent: saving reads it off-thread. */
    val guiElements: MutableMap<String, HudElement> = ConcurrentHashMap()

    val elements: MutableSet<HudElement> = HashSet()

    /** The graphics being drawn to; set while the HUD renders. */
    lateinit var graphics: GuiGraphicsExtractor
        private set

    var screenWidth = 0
        private set
    var screenHeight = 0
        private set

    val font: Font
        get() = Minecraft.getInstance().font

    /** Runs [draw] with the HUD drawing to [g] (the HUD editor's previews). */
    fun drawTo(g: GuiGraphicsExtractor, draw: () -> Unit) {
        val previous = if (::graphics.isInitialized) graphics else null
        graphics = g
        try {
            draw()
        } finally {
            if (previous != null) graphics = previous
        }
    }

    var title = ""
    private var titleEndTime = -1L
    private var lastErrorTime = -1L

    fun init() {
        // After the experience bar's background, which (unlike the level number) is drawn at level 0 too.
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.INFO_BAR,
            Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "hud"),
        ) { graphics, _ ->
            if (!OerConfig.guiDisplay) return@attachElementAfter
            this.graphics = graphics
            screenWidth = graphics.guiWidth()
            screenHeight = graphics.guiHeight()
            renderAll()
            renderTitle()
        }
    }

    /** Takes the saved settings of an element with the same name, or saves this one's. */
    fun register(element: HudElement) {
        val saved = guiElements[element.name]
        if (saved != null) {
            guiElements[element.name] = element.copySettingsFrom(saved)
        } else {
            guiElements[element.name] = element
            ConfigManager.save()
        }
        elements.add(element)
    }

    private fun renderAll() {
        if (OerConfig.showOnlyInSkyblock && !LocationTracker.onSkyblock) return
        val screen = Minecraft.getInstance().gui.screen()
        if (screen is GuiEditorScreen || screen is GuiElementOptionsScreen) return
        val pose = graphics.pose()
        pose.pushMatrix()
        for (element in elements) {
            try {
                if (element.isEnabled() && element.shouldRenderHere()) {
                    element.applyTransform()
                    try {
                        element.render()
                    } finally {
                        element.undoTransform()
                    }
                }
            } catch (e: Exception) {
                if (OerConfig.showErrorMessage) {
                    val now = System.currentTimeMillis()
                    if (now - lastErrorTime > 5000L) {
                        lastErrorTime = now
                        ChatUtils.sendError(
                            "An error was caught while attempting to render gui elements. Please send the log file in support. You can disable this message by turning off §a\"Show Error Messages\"§c, but some features may not work as intended.",
                        )
                    }
                    OpenExtrasReborn.LOGGER.error("Catching", e)
                    OpenExtrasReborn.LOGGER.error("Last Class: " + element.javaClass)
                }
            }
        }
        pose.popMatrix()
    }

    /** White, four times the size, centred a little above the middle of the screen. */
    private fun renderTitle() {
        if (System.currentTimeMillis() > titleEndTime) {
            title = ""
            return
        }
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate((screenWidth / 2).toFloat(), (screenHeight / 2).toFloat())
        pose.scale(4.0f, 4.0f)
        graphics.text(font, title, -font.width(title) / 2, -10, -0x1, true)
        pose.popMatrix()
    }

    /** A red title, with the warning sound unless the same text is already showing. */
    fun showWarningTitle(text: String, seconds: Int) {
        if (text !in title) OeSounds.warning()
        showTitle("§c$text", seconds)
    }

    fun showTitle(text: String, seconds: Int) {
        title = text
        titleEndTime = System.currentTimeMillis() + seconds * 1000L
    }

    fun clearTitle() {
        title = ""
        titleEndTime = System.currentTimeMillis()
    }
}
