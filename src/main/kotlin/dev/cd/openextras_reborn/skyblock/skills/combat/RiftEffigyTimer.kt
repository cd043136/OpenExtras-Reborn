package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import java.awt.Color
import java.util.regex.Pattern

/**
 * The Rift: Blood Effigy respawn timers (read from the "Respawn … (or click!)" tags), the
 * Tubulator and Upside Down parkour blocks, Ichor skulls and Bloodfiend steak stands.
 *
 * Ported from OpenExtras skyblock.skills.combat.RiftEffigyTimer.
 */
object RiftEffigyTimer : TickListener {
    private val TUBULATOR_BLOCKS = arrayOf(
        BlockPos(-304, 2, -107), BlockPos(-306, 4, -103), BlockPos(-308, 6, -105), BlockPos(-304, 8, -109),
        BlockPos(-300, 10, -111), BlockPos(-304, 12, -107), BlockPos(-308, 14, -103), BlockPos(-306, 16, -107),
        BlockPos(-302, 18, -111), BlockPos(-300, 20, -107), BlockPos(-304, 22, -111), BlockPos(-306, 24, -109),
        BlockPos(-302, 26, -111), BlockPos(-300, 28, -107), BlockPos(-304, 30, -103), BlockPos(-306, 32, -105),
        BlockPos(-302, 34, -107), BlockPos(-300, 36, -109), BlockPos(-302, 38, -105), BlockPos(-304, 40, -107),
        BlockPos(-306, 42, -111), BlockPos(-302, 44, -107), BlockPos(-300, 46, -103), BlockPos(-304, 48, -107),
        BlockPos(-308, 50, -105), BlockPos(-304, 52, -109), BlockPos(-306, 54, -111),
    )
    private val UPSIDE_DOWN_BLOCKS = arrayOf(
        BlockPos(-125, 39, -109), BlockPos(-129, 39, -109), BlockPos(-133, 40, -109), BlockPos(-137, 39, -105),
        BlockPos(-133, 40, -101), BlockPos(-137, 41, -97), BlockPos(-141, 42, -101), BlockPos(-145, 40, -105),
        BlockPos(-145, 40, -109), BlockPos(-141, 39, -113), BlockPos(-137, 40, -117), BlockPos(-133, 40, -121),
        BlockPos(-137, 41, -125), BlockPos(-141, 41, -121), BlockPos(-145, 42, -117), BlockPos(-149, 43, -113),
        BlockPos(-153, 42, -109), BlockPos(-157, 41, -105), BlockPos(-153, 40, -101), BlockPos(-157, 40, -97),
        BlockPos(-161, 39, -93), BlockPos(-165, 40, -97), BlockPos(-165, 41, -101), BlockPos(-165, 42, -105),
        BlockPos(-165, 43, -109), BlockPos(-161, 42, -113), BlockPos(-157, 39, -117), BlockPos(-161, 40, -121),
        BlockPos(-165, 41, -125), BlockPos(-169, 41, -121), BlockPos(-169, 42, -117), BlockPos(-173, 43, -113),
        BlockPos(-173, 43, -109), BlockPos(-177, 40, -105), BlockPos(-173, 41, -101), BlockPos(-173, 41, -97),
        BlockPos(-177, 39, -93), BlockPos(-181, 40, -97), BlockPos(-185, 41, -101), BlockPos(-181, 42, -105),
        BlockPos(-185, 41, -109), BlockPos(-181, 40, -113), BlockPos(-185, 41, -117), BlockPos(-189, 42, -121),
        BlockPos(-189, 43, -117), BlockPos(-189, 43, -113), BlockPos(-193, 41, -109), BlockPos(-193, 42, -105),
        BlockPos(-189, 43, -101), BlockPos(-193, 42, -97), BlockPos(-197, 39, -93), BlockPos(-201, 40, -97),
        BlockPos(-205, 41, -101), BlockPos(-209, 42, -105), BlockPos(-205, 43, -109), BlockPos(-201, 43, -109),
        BlockPos(-197, 43, -113), BlockPos(-201, 40, -117), BlockPos(-205, 41, -117), BlockPos(-205, 42, -121),
        BlockPos(-209, 43, -121), BlockPos(-213, 41, -117), BlockPos(-213, 41, -113), BlockPos(-217, 42, -109),
        BlockPos(-221, 43, -105),
    )

    /** Effigy position → when it respawns (-1 if unknown), in OpenExtras's numbering order. */
    private val EFFIGY_RESPAWN_TIMES = linkedMapOf(
        BlockPos(150, 73, 95) to -1L, BlockPos(193, 87, 119) to -1L, BlockPos(235, 104, 147) to -1L,
        BlockPos(293, 90, 134) to -1L, BlockPos(262, 93, 94) to -1L, BlockPos(240, 123, 118) to -1L,
    )
    private val RESPAWN_PATTERN: Pattern = Pattern.compile("Respawn (?<time>[\\dms]+) \\(or click!\\)")
    private val HIGHLIGHT_COLOR = Color(255, 0, 255, 100)
    private const val ICHOR_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzAzNDA5MjNhNmRlNDgyNWExNzY4MTNkMTMzNTAzZWZmMTg2ZGIwODk2ZTMyYjY3MDQ5MjhjMmEyYmY2ODQyMiJ9fX0="

    private var effigyStands: Set<ArmorStand> = HashSet()
    private val timerStands = HashSet<ArmorStand>()

    fun init() {
        RiftEffigyHud()
        TickDispatcher.register(this)
    }

    /** 1.8.9's `Entity.getPosition()`: the block half a block above the feet. */
    private fun legacyBlockPos(stand: ArmorStand) = BlockPos.containing(stand.x, stand.y + 0.5, stand.z)

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_RIFT) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (mc.level == null) return
        if (OerConfig.tubulatorHighlight && player.y > 0.0 && player.y < 57.0 && player.x <= -298.0 && player.x >= -308.0 &&
            player.z >= -111.0 && player.z <= -101.0
        ) {
            for (pos in TUBULATOR_BLOCKS) RenderUtils.drawFilledBlock(pos, HIGHLIGHT_COLOR)
        }
        if (OerConfig.upsideDownHighlight && player.y > 35.0 && player.y < 47.0 && player.x >= -222.0 && player.x <= -120.0 &&
            player.z >= -125.0 && player.z <= -91.0
        ) {
            for (pos in UPSIDE_DOWN_BLOCKS) {
                RenderUtils.drawFilledBox(
                    AABB(pos.x - 1.0013, pos.y - 1.003, pos.z - 0.003, pos.x + 1.003, pos.y + 0.003, pos.z + 2.003),
                    HIGHLIGHT_COLOR,
                )
            }
        }
        if (OerConfig.highlightIchorSkulls != 0) {
            for (stand in effigyStands) {
                if (stand.isRemoved) continue
                if (OerConfig.highlightIchorSkulls == 1) {
                    RenderUtils.drawFilledBox(
                        AABB(stand.x - 0.4, stand.y + 1.0, stand.z - 0.4, stand.x + 0.4, stand.y + 1.8, stand.z + 0.4),
                        Color(OerConfig.ichorOutlineColor, true),
                    )
                } else {
                    RenderUtils.drawBeaconBeam(legacyBlockPos(stand), OerConfig.ichorOutlineColor, event.partialTicks)
                }
            }
        }
        if (OerConfig.stakeSteakHighlight) {
            for (stand in timerStands) {
                if (stand.isRemoved) continue
                RenderUtils.drawFilledBox(AABB(stand.x - 0.4, stand.y - 2.0, stand.z - 0.4, stand.x + 0.4, stand.y, stand.z + 0.4), HIGHLIGHT_COLOR)
            }
        }
    }

    fun reset() {
        EFFIGY_RESPAWN_TIMES.replaceAll { _, _ -> -1L }
        effigyStands = HashSet()
        timerStands.clear()
        RiftEffigyHud.effigyTimes.fill("Unknown")
    }

    @SubscribeEvent
    fun onArmorStandRename(event: ArmorStandRenameEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_RIFT) return
        if (OerConfig.riftEffigyTimer) {
            val matcher = RESPAWN_PATTERN.matcher(Utils.stripFormatting(event.newName))
            if (matcher.find()) {
                val seconds = Utils.parseMinutesSecondsText(matcher.group("time"))
                val standPos = legacyBlockPos(event.armorStand)
                EFFIGY_RESPAWN_TIMES.keys.firstOrNull { it.distSqr(standPos) < 6.25 }?.let {
                    EFFIGY_RESPAWN_TIMES[it] = System.currentTimeMillis() + seconds * 1000L
                }
            }
        }
        // A Bloodfiend's tag gains "҉" while it can be staked.
        if (OerConfig.stakeSteakHighlight && event.oldName.contains("Bloodfiend")) {
            if (event.newName.endsWith("҉") && !event.oldName.endsWith("҉")) {
                timerStands.add(event.armorStand)
            } else if (event.oldName.endsWith("҉") && !event.newName.endsWith("҉")) {
                timerStands.remove(event.armorStand)
            }
        }
    }

    /** Effigy timers: red under 4 minutes; Ichor skulls are the stands within 12 blocks wearing its head. */
    override fun onTick() {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_RIFT) return
        if (OerConfig.riftEffigyTimer) {
            val now = System.currentTimeMillis()
            EFFIGY_RESPAWN_TIMES.values.forEachIndexed { i, respawn ->
                val seconds = (respawn - now) / 1000L
                RiftEffigyHud.effigyTimes[i] = when {
                    respawn == -1L -> "Unknown"
                    seconds < 0L -> "Expired!"
                    else -> (if (seconds < 240L) "§c" else "§a") + Utils.formatNumber(seconds)
                }
            }
        }
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val level = mc.level ?: return
        if (OerConfig.highlightIchorSkulls == 0) return
        effigyStands = level.getEntitiesOfClass(
            ArmorStand::class.java,
            AABB(player.x - 12.0, player.y - 6.0, player.z - 12.0, player.x + 12.0, player.y + 6.0, player.z + 12.0),
        ).filterTo(HashSet()) { stand ->
            EquipmentSlot.entries.any {
                val stack = stand.getItemBySlot(it)
                stack.`is`(Items.PLAYER_HEAD) && Utils.getSkullTexture(stack)?.contains(ICHOR_TEXTURE) == true
            }
        }
    }
}

/**
 * Rift Effigy Display: time until each of the six Blood Effigies respawns.
 *
 * Ported from OpenExtras skyblock.skills.combat.RiftEffigyHud.
 */
class RiftEffigyHud : HudElement("Rift Effigy Display", 0.0f, 0.4f) {
    override fun getHeight() = 60
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.riftEffigyTimer
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.THE_RIFT

    override fun render() {
        currentRow = 0
        effigyTimes.forEachIndexed { i, time -> drawRow(16722716, "Effigy #${i + 1}:", time) }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16722716, "Effigy #1", "19m20s")
        drawRow(16722716, "Effigy #2", "Unknown")
        drawRow(16722716, "Effigy #3", "Expired!")
        drawRow(16722716, "Effigy #4", "1m20s")
        drawRow(16722716, "Effigy #5", "6m00s")
        drawRow(16722716, "Effigy #6", "0m01s")
    }

    companion object {
        val effigyTimes = Array(6) { "Unknown" }
    }
}
