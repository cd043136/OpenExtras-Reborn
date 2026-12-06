package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.KeyBindings
import dev.cd.openextras_reborn.common.util.LegacyItems
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.NbtCopyUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.nbt.StringTag
import net.minecraft.resources.Identifier

/**
 * Dev mode tools: the dev key copies the hovered item's NBT, tooltips list the item's SkyBlock
 * data, and a sound log lists every sound played.
 *
 * OpenExtras showed the sound log in a separate Swing window; 26.3 runs headless, so it is a
 * panel down the right edge of the screen, newest sound at the bottom. Clicking it (with a
 * screen open) pauses and resumes it.
 *
 * Ported from OpenExtras features.DevTools, SoundLogPanel and SoundLogPauseListener.
 */
object DevTools {
    private const val PANEL_WIDTH = 200
    private const val MAX_LINES = 500

    var loaded = false
        private set

    private val soundLog = ArrayList<String>()
    private var shownLines: List<String> = emptyList()
    private var paused = false

    /** Registers the tools and opens the sound log, once. */
    fun load() {
        if (loaded) return
        loaded = true
        EventBus.register(this)
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "sound_log"),
        ) { graphics, _ -> renderSoundLog(graphics) }
    }

    @SubscribeEvent
    fun onKeyboardInputPre(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        if (!OerConfig.devMode || !KeyBindings.devKey.matches(KeyEvent(event.key, event.scanCode, event.modifiers))) return
        val screen = event.gui as? AbstractContainerScreen<*> ?: return
        val slot = (screen as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
        if (slot.hasItem()) NbtCopyUtils.copyNbtToClipboard(LegacyItems.toTag(slot.item), "NBT Data copied to clipboard!")
    }

    /** "object_id" and each SkyBlock attribute, above the advanced tooltip's id line. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onItemTooltip(event: ItemTooltipEvent) {
        if (!OerConfig.devMode || !LocationTracker.onSkyblock) return
        val stack = event.itemStack
        if (stack.isEmpty || stack.componentsPatch.isEmpty) return
        val extraAttributes = Utils.getExtraAttributes(stack)
        val index = if (Minecraft.getInstance().options.advancedItemTooltips) event.toolTip.size - 1 else event.toolTip.size
        event.toolTip.add(index, "§3object_id:" + Integer.toHexString(System.identityHashCode(stack)))
        if (extraAttributes == null || extraAttributes.isEmpty) return
        try {
            for (key in extraAttributes.keySet()) {
                val tag = extraAttributes.get(key)
                val value = if (tag is StringTag) tag.value() else tag.toString()
                event.toolTip.add(index, "§8skyblock_" + key.replace(" ", "_") + ":" + value)
            }
        } catch (_: Exception) {
            event.toolTip.add(index, "§cAn Error Occurred")
        }
    }

    @SubscribeEvent
    fun onSoundPlay(event: PlaySoundEvent) {
        if (!OerConfig.devMode) return
        val sound = event.sound
        if (sound.pitch == 0.0f && sound.volume == 0.0f && event.soundName == "entity.player.hurt") return
        if (event.soundName == "block.stone.step") return
        soundLog.add(0, event.soundName + " - " + sound.volume + ":" + sound.pitch + " - " + event.category)
        if (soundLog.size > MAX_LINES) soundLog.removeAt(soundLog.size - 1)
        if (!paused) shownLines = ArrayList(soundLog)
    }

    @SubscribeEvent
    fun onMouseInput(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!OerConfig.devMode || event.button != 0 || !event.buttonState) return
        if (event.mouseX < Minecraft.getInstance().window.guiScaledWidth - PANEL_WIDTH) return
        paused = !paused
        if (!paused) shownLines = ArrayList(soundLog)
    }

    private fun renderSoundLog(graphics: GuiGraphicsExtractor) {
        if (!OerConfig.devMode) return
        val font = Minecraft.getInstance().font
        val height = graphics.guiHeight()
        val left = graphics.guiWidth() - PANEL_WIDTH
        graphics.fill(left, 0, graphics.guiWidth(), height, -0x111112)
        val lineHeight = font.lineHeight + 1
        val fitting = height / lineHeight
        for ((row, line) in shownLines.take(fitting).withIndex()) {
            graphics.text(font, line, left, height - (row + 1) * lineHeight - 1, -0x1000000, false)
        }
    }
}
