package dev.cd.openextras_reborn.event.hooks

import com.mojang.blaze3d.platform.InputConstants
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorChatComponent
import dev.cd.openextras_reborn.service.CachedData
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.BlockPos
import net.minecraft.tags.FluidTags
import net.minecraft.tags.TagKey
import net.minecraft.network.chat.Style
import net.minecraft.util.ARGB
import net.minecraft.util.FormattedCharSequence
import net.minecraft.util.Mth
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.FluidState
import java.awt.Color
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The bodies of the mixins that change how the game behaves for a feature (rather than posting
 * an event).
 *
 * Ported from OpenExtras's game.MixinEntityFishHook, MixinItem, MixinItemArmor, MixinKeyBinding,
 * MixinGuiChat and network.MixinPlayerControllerMP.
 */
object FeatureHooks {
    private val mc: Minecraft get() = Minecraft.getInstance()

    /** Fix Lava Bobbers: on SkyBlock the bobber floats on lava instead of water. */
    @JvmStatic
    fun fishingHookFluidIs(state: FluidState, tag: TagKey<Fluid>): Boolean =
        state.`is`(if (LocationTracker.onSkyblock && OerConfig.fixLavaBobbers) FluidTags.LAVA else tag)

    /** The Pickonimbus's used-up fraction (its durability out of 5000), or null to leave the item alone. */
    @JvmStatic
    fun pickonimbusWear(stack: ItemStack): Double? {
        if (!OerConfig.showPickonimbusDurability || Utils.getSkyblockId(stack) != "PICKONIMBUS") return null
        val durability = Utils.getExtraAttributes(stack)?.getInt("pickonimbus_durability")?.orElse(null) ?: return null
        return 1.0 - durability / 5000.0
    }

    /** 1.8.9's durability bar width for a used-up fraction. */
    @JvmStatic
    fun durabilityBarWidth(wear: Double): Int = (13.0 - wear * 13.0).roundToInt()

    /** 1.8.9's durability bar colour: green to red. */
    @JvmStatic
    fun durabilityBarColor(wear: Double): Int {
        val green = (255.0 - wear * 255.0).roundToInt()
        return ARGB.color(255, 255 - green, green, 0)
    }

    private val LEATHER_ARMOR = setOf(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS)

    /**
     * Custom Dyed Armor: the colour set for this piece (by its SkyBlock uuid), or null. A colour
     * of -1 cycles the hues every 2 seconds (negated, as OpenExtras drew it).
     */
    @JvmStatic
    fun customArmorColor(stack: ItemStack): Int? {
        if (!OerConfig.showCustomDyedArmor || OerConfig.customArmor.isEmpty() || stack.item !in LEATHER_ARMOR) return null
        val uuid = Utils.getItemUuid(stack)
        if (uuid.isEmpty()) return null
        // The last matching entry wins, as in OpenExtras.
        val entry = OerConfig.customArmor.lastOrNull { it.key == uuid } ?: return null
        val color = Integer.parseInt(entry.value, 16)
        if (color == -1) {
            val now = System.currentTimeMillis()
            return ARGB.opaque(-Color.HSBtoRGB((now % 2000L) / 2000.0f, 1.0f, 1.0f))
        }
        return ARGB.opaque(color)
    }

    /**
     * Lock Movement Keys: in a dungeon, pressing forward is ignored while standing on ice and
     * forward isn't already held. Returns true to drop the key press.
     */
    @JvmStatic
    fun shouldBlockKey(key: InputConstants.Key, state: Boolean): Boolean {
        if (!OerConfig.lockMovementKeys || !MiscFeatures.inDungeon || !state) return false
        val player = mc.player ?: return false
        val level = mc.level ?: return false
        val forward = mc.options.keyUp
        if (!forward.matches(key) || forward.isDown) return false
        return level.getBlockState(BlockPos.containing(player.x, player.y, player.z).below()).block == Blocks.ICE
    }

    private val ORES: Set<Block> = setOf(
        Blocks.GOLD_ORE, Blocks.IRON_ORE, Blocks.COAL_ORE, Blocks.LAPIS_ORE,
        Blocks.DIAMOND_ORE, Blocks.REDSTONE_ORE, Blocks.EMERALD_ORE,
    )

    /** Counts ores the player breaks. */
    @JvmStatic
    fun onDestroyBlock(pos: BlockPos) {
        if (mc.level?.getBlockState(pos)?.block in ORES) CachedData.oresMined++
    }

    /**
     * A click in the chat screen. Left click outside the chat text runs the Maddox call (for 10
     * seconds after its message); right click on a chat line copies the whole message, or only
     * that line with Shift. Ctrl keeps the formatting as `&` codes.
     */
    @JvmStatic
    fun onChatClick(screen: ChatScreen, event: MouseButtonEvent) {
        if (event.button() == 0 && System.currentTimeMillis() - MiscFeatures.maddoxMessageTime < 10000L &&
            MiscFeatures.maddoxCommand.isNotEmpty() && OerConfig.maddoxDial
        ) {
            if (chatTextAt(event.x(), event.y()) == null) {
                if (OerConfig.maddoxCallTracking) MiscFeatures.lastChatOpenTime = System.currentTimeMillis()
                val command = MiscFeatures.maddoxCommand
                val connection = mc.player?.connection
                if (command.startsWith("/")) connection?.sendCommand(command.substring(1)) else connection?.sendChat(command)
            }
        }
        if (OerConfig.clickCopyChat && event.button() == 1 && mc.gui.screen() === screen) {
            val line = chatLineAt(event.x(), event.y()) ?: return
            var text = if (event.hasShiftDown()) legacyText(line.content())
                else TextCompat.formattedText(line.parent().content())
            text = if (event.hasControlDown()) text.replace("§", "&") else Utils.stripFormatting(text)
            Utils.copyToClipboard(text, "§aCopied to Clipboard!")
        }
    }

    /** The chat line under the mouse (anywhere across the chat's width), laid out as the open chat draws it. */
    private fun chatLineAt(mouseX: Double, mouseY: Double): GuiMessage.Line? {
        val chat = mc.gui.hud.chat
        val perPage = chat.linesPerPage
        val access = chat as AccessorChatComponent
        val options = mc.options
        val scale = options.chatScale().get()
        val x = mouseX / scale - 4.0
        val chatBottom = Mth.floor((mc.window.guiScaledHeight - 40) / scale)
        val y = mouseY / scale
        if (x < 0.0 || x > Mth.ceil(ChatComponent.getWidth(options.chatWidth().get()) / scale) || y >= chatBottom) return null
        val entryHeight = (9.0 * (options.chatLineSpacing().get() + 1.0)).toInt()
        val lineIndex = floor((chatBottom - y) / entryHeight).toInt()
        val lines = access.oerTrimmedMessages
        val scroll = access.oerChatScrollbarPos
        if (lineIndex >= minOf(lines.size - scroll, perPage)) return null
        return lines.getOrNull(lineIndex + scroll)
    }

    /** The chat line under the mouse if the mouse is over its text. */
    private fun chatTextAt(mouseX: Double, mouseY: Double): GuiMessage.Line? {
        val line = chatLineAt(mouseX, mouseY) ?: return null
        val x = mouseX / mc.options.chatScale().get() - 4.0
        return if (x <= mc.font.width(line.content())) line else null
    }

    /** A drawn chat line as a `§` string, with each part's codes ahead of it, as 1.8.9 gave it. */
    private fun legacyText(sequence: FormattedCharSequence): String {
        val sb = StringBuilder()
        var current: Style? = null
        sequence.accept { _, style, codePoint ->
            if (style != current) {
                if (current != null) sb.append("§r")
                sb.append(TextCompat.formattingCode(style))
                current = style
            }
            sb.appendCodePoint(codePoint)
            true
        }
        if (current != null) sb.append("§r")
        return sb.toString()
    }
}
