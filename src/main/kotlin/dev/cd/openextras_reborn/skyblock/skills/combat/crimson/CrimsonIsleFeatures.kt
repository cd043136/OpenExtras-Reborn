package dev.cd.openextras_reborn.skyblock.skills.combat.crimson

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.block.Blocks
import kotlin.math.roundToLong

/**
 * The Crimson Isle: the daily Matriarch (heavy pearls) reminder, the Blazing Volcano geyser box
 * (its particles hidden), and Thunder in a Bottle charges.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.CrimsonIsleFeatures.
 */
object CrimsonIsleFeatures : ChatListener {
    /** A SkyBlock day boundary: the Matriarch resets every 24 hours from here. */
    private const val DAY_EPOCH = 1653696000000L
    private const val DAY = 86400000L

    /** Heavy pearls collected last time (from the profile). */
    @JvmField var matriarchAttempts = 3
    var nextMatriarchReset = Long.MAX_VALUE
        private set
    var matriarchDoneToday = true
        private set
    private var checkOnJoin = true
    private var previousLastMatriarch = OerConfig.lastMatriarch
    private var inMatriarchArea = false

    /** Item UUID → charge text, for the Thunder Bottle display. */
    val thunderBottles = HashMap<String, String>()
    private var geyserPos: BlockPos? = null
    private var lastGeyserTime = -1L

    fun init() {
        ChatDispatcher.register(this)
        ThunderBottleHud()
    }

    private fun prefixed(text: String, button: String, command: String): Component =
        Component.literal(OpenExtrasReborn.CHAT_PREFIX + text)
            .append(Component.literal(button).withStyle { it.withClickEvent(ClickEvent.RunCommand(command)) })

    /** On the first join: reminds about today's quest, or about the pearls missed last time. */
    fun updateMatriarchReset() {
        checkOnJoin = false
        val dayStart = refreshMatriarchDay()
        if (OerConfig.lastMatriarch < dayStart) {
            matriarchDoneToday = false
            if (OerConfig.matriarchReminder) {
                ChatUtils.addMessage(
                    prefixed("Have you done your daily matriarch (heavy pearls) quest? (This reminder can be disabled)", " §b§l[YES]", "oe confirmMatriarch"),
                )
            }
        } else if (matriarchAttempts < 3 && OerConfig.matriarchReminder) {
            ChatUtils.sendInfo("It appears that you did NOT collect ALL 3 heavy pearls last time.")
        }
    }

    /** Sets [nextMatriarchReset] from the clock and returns when the current day started. */
    private fun refreshMatriarchDay(): Long {
        val now = System.currentTimeMillis()
        val dayStart = now - (now - DAY_EPOCH) % DAY
        nextMatriarchReset = dayStart + DAY
        return dayStart
    }

    /** Before the join check has run: works out the reset time and today's state, without the reminders. */
    fun ensureMatriarchDayKnown() {
        if (nextMatriarchReset != Long.MAX_VALUE) return
        matriarchDoneToday = OerConfig.lastMatriarch >= refreshMatriarchDay()
    }

    /** Leaving the Belly of the Beast for the Matriarch's area marks the quest done. */
    fun checkMatriarchArea() {
        if (!OerConfig.matriarchReminder) return
        if (LocationTracker.subLocation.contains("Belly of the Beast")) {
            inMatriarchArea = true
        } else {
            if (LocationTracker.subLocation.contains("Matriarch") && inMatriarchArea) markMatriarchDone()
            inMatriarchArea = false
        }
    }

    fun markMatriarchDone() {
        if (!OerConfig.matriarchReminder || matriarchDoneToday) return
        previousLastMatriarch = OerConfig.lastMatriarch
        matriarchDoneToday = true
        OerConfig.lastMatriarch = System.currentTimeMillis()
        ConfigManager.save()
        ChatUtils.addMessage(prefixed("Daily heavy pearls quest marked as complete.", " §c§l[UNDO]", "oe undoMatriarch"))
    }

    fun unmarkMatriarchDone() {
        if (!OerConfig.matriarchReminder || !matriarchDoneToday) return
        OerConfig.lastMatriarch = previousLastMatriarch
        matriarchDoneToday = false
        ConfigManager.save()
        ChatUtils.addMessage(prefixed("§cDaily heavy pearls quest marked as incomplete.", " §a§l[COMPLETE]", "oe confirmMatriarch"))
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        if (cleanText == "☠ You were digested by The Matriarch.") unmarkMatriarchDone()
        if (cleanText == "Welcome to Hypixel SkyBlock!" && checkOnJoin) DelayedTask(::updateMatriarchReset, 3)
    }

    /**
     * Blazing Volcano geysers: a cloud particle over lava marks one; smoke, cloud and lava
     * particles near it are hidden (those within √7 keep it alive).
     */
    @SubscribeEvent
    fun onSpawnParticle(event: SpawnParticleEvent) {
        if (!OerConfig.showGeyserBox || !LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (!LocationTracker.subLocation.contains("Blazing Volcano")) return
        val type = event.type
        if (type != ParticleTypes.CLOUD && type != ParticleTypes.SMOKE && type != ParticleTypes.LAVA) return
        val geyser = geyserPos
        if (geyser == null) {
            if (type != ParticleTypes.CLOUD) return
            val level = Minecraft.getInstance().level ?: return
            val x = (event.x * 2.0).roundToLong() / 2.0
            val z = (event.z * 2.0).roundToLong() / 2.0
            val y = event.y.toInt()
            for (i in 0..1) {
                val pos = BlockPos.containing(x, (y - i).toDouble(), z)
                if (level.getBlockState(pos).`is`(Blocks.LAVA)) {
                    geyserPos = pos.above()
                    lastGeyserTime = System.currentTimeMillis()
                    event.isCanceled = true
                    break
                }
            }
        } else {
            val distance = BlockPos.containing(event.x, event.y, event.z).distSqr(geyser)
            if (distance < 7.0) {
                lastGeyserTime = System.currentTimeMillis()
                event.isCanceled = true
            } else if (distance < 25.0) {
                event.isCanceled = true
            }
        }
    }

    /** The geyser box, until 5 seconds without its particles or leaving the volcano's island. */
    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val geyser = geyserPos ?: return
        if (!OerConfig.showGeyserBox) return
        when {
            !LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE -> geyserPos = null
            !LocationTracker.subLocation.contains("Blazing Volcano") -> {}
            System.currentTimeMillis() - lastGeyserTime > 5000L -> geyserPos = null
            else -> RenderUtils.drawFilledBlock(geyser, OerConfig.geyserOutlineColor)
        }
    }

    private fun isSkull(stack: ItemStack) = !stack.isEmpty && (stack.item as? BlockItem)?.block is AbstractSkullBlock

    /** A slot changing from [old] to [stack]: charged and charging bottles are tracked by UUID. */
    fun updateThunderBottle(old: ItemStack, stack: ItemStack) {
        if (stack.isEmpty) {
            if (isSkull(old) && Utils.getSkyblockId(old).contains("THUNDER_IN_A_BOTTLE")) {
                val uuid = Utils.getItemUuid(old)
                if (uuid.isNotEmpty()) thunderBottles.remove(uuid)
            }
            return
        }
        if (!isSkull(stack)) return
        val uuid = Utils.getItemUuid(stack)
        if (uuid.isEmpty()) return
        val text = when (Utils.getSkyblockId(stack)) {
            "THUNDER_IN_A_BOTTLE" -> {
                // The empty bottle it replaced is gone.
                if (isSkull(old) && Utils.getSkyblockId(old) == "THUNDER_IN_A_BOTTLE_EMPTY") {
                    val oldUuid = Utils.getItemUuid(old)
                    if (oldUuid.isNotEmpty()) thunderBottles.remove(oldUuid)
                }
                "§aCharged!"
            }
            "THUNDER_IN_A_BOTTLE_EMPTY" -> {
                val charge = Utils.getExtraAttributes(stack)?.getIntOr("thunder_charge", 0) ?: 0
                "§6" + HudRenderable.NUMBER_FORMAT.format(charge.toLong()) + " §f/ §a50,000"
            }
            else -> ""
        }
        if (text.isNotEmpty()) thunderBottles[uuid] = text
    }
}

/**
 * Thunder Bottle: each tracked bottle's charge.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.ThunderBottleHud.
 */
class ThunderBottleHud : HudElement("Thunder Bottle", 0.85f, 0.2f) {
    override fun getHeight() = 40
    override fun getWidth() = 120
    override fun isEnabled() = OerConfig.displayThunderBottles

    override fun render() {
        currentRow = 0
        CrimsonIsleFeatures.thunderBottles.values.forEach { drawRow(13447408, "Bottle ${currentRow + 1}:", it) }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(13447408, "Bottle 1:", "§aCharged!")
        drawRow(13447408, "Bottle 2:", "§60 §f/ §a50,000")
    }
}
