package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.EntitiesDestroyedEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Blaze
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.AABB
import java.util.TreeMap
import kotlin.math.abs

/**
 * Higher Or Lower: the blazes by health. The room (or, without one, where its chest is) tells the
 * order: from the highest health down, or from the lowest up. The blaze to shoot is tinted, and
 * the one after it too; with the order unknown, both ends are.
 *
 * Ported from OpenExtras features.dungeons.BlazeSolver.
 */
class BlazeSolver : PuzzleSolver() {
    /** The blazes by the health on their name tags. */
    var blazesByHp = TreeMap<Int, Entity>()
        private set

    /** The highest-health blaze, tinted red. */
    var highestHpBlaze: Entity? = null
        private set

    /** The lowest-health blaze, tinted green. */
    var lowestHpBlaze: Entity? = null
        private set

    /** The blaze after the one to shoot, in Next Blaze Color. */
    var nextBlaze: Entity? = null
        private set

    /** 0 while unknown, 1 from the highest health down, 2 from the lowest up. */
    var sortOrder = 0
        private set
    private var orderUnknown = true
    private var blazeTickCounter = 0

    override val name = "Higher Or Lower"
    override val roomKey = "-60,-204 -96,-204"

    override fun isInPuzzleRoom() = DungeonFeatures.currentRoomKey.let {
        it.isEmpty() || it == LOWER_BLAZE_ROOM_KEY || it == UPPER_BLAZE_ROOM_KEY
    }

    /** Every other tick: each blaze's health, from the armor stands above it. */
    @SubscribeEvent
    fun onClientTickBlaze(event: TickEvent.ClientTickEvent) {
        val level = mc.level ?: return
        if (mc.player == null || event.phase != TickEvent.Phase.START || !MiscFeatures.inDungeon) return
        if (++blazeTickCounter % 2 != 0 || !isInPuzzleRoom()) return
        val found = TreeMap<Int, Entity>()
        for (entity in level.entitiesForRendering()) {
            if (entity !is Blaze) continue
            val stands = level.getEntitiesOfClass(
                ArmorStand::class.java,
                AABB(entity.x - 1.0, entity.y, entity.z - 1.0, entity.x + 1.0, entity.y + 5.0, entity.z + 1.0),
            )
            // A blaze without its name tag yet waits for the next scan.
            if (stands.isEmpty()) return
            try {
                for (stand in stands) {
                    val hp = blazeHp(stand) ?: continue
                    if (!found.containsKey(hp)) found[hp] = entity
                }
            } catch (_: Exception) {
            }
        }
        if (orderUnknown && found.isNotEmpty()) {
            detectOrder()
            blazesByHp = found
            if (blazesByHp.isNotEmpty()) updateTargets()
        }
        if (found.size < blazesByHp.size) blazesByHp = found
        if (blazesByHp.isNotEmpty()) updateTargets()
    }

    /** A blaze's name tag going away: that blaze is dead. */
    @SubscribeEvent
    fun onEntitiesDestroyed(event: EntitiesDestroyedEvent) {
        if (!MiscFeatures.inDungeon || solved || blazesByHp.isEmpty()) return
        val level = mc.level ?: return
        val player = mc.player ?: return
        for (id in event.entityIds) {
            val stand = level.getEntity(id) as? ArmorStand ?: continue
            if (Math.pow(stand.x - player.x, 2.0) + Math.pow(stand.z - player.z, 2.0) > 400.0) continue
            val hp = blazeHp(stand) ?: continue
            blazesByHp.remove(hp)
            if (blazesByHp.isEmpty()) {
                markSolved()
                DungeonScoreCalculator.pendingPuzzleRoom = true
                DungeonScoreCalculator.onPuzzleCompleted()
                if (OerConfig.blazeFinishedMessage) ChatUtils.queueCommand("/pc Blaze Puzzle Finished!")
                return
            }
            updateTargets()
            return
        }
    }

    /** "[Lv15] Blaze 1,234/5,678❤": the health after the slash, or null for other name tags. */
    private fun blazeHp(stand: ArmorStand): Int? {
        if (!stand.hasCustomName()) return null
        val name = Utils.stripFormatting(stand.customName?.legacyText ?: "")
        if (!name.contains("[Lv") || !name.contains("Blaze")) return null
        return name.split("/")[1].replace(Regex("[^\\d.]"), "").toInt()
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        blazesByHp.clear()
        orderUnknown = true
        sortOrder = 0
    }

    private fun updateTargets() {
        when (sortOrder) {
            0 -> {
                highestHpBlaze = blazesByHp.lastEntry().value
                lowestHpBlaze = blazesByHp.firstEntry().value
            }
            1 -> {
                highestHpBlaze = blazesByHp.lastEntry().value
                nextBlaze = blazesByHp.lowerEntry(blazesByHp.lastKey())?.value
            }
            2 -> {
                lowestHpBlaze = blazesByHp.firstEntry().value
                nextBlaze = blazesByHp.higherEntry(blazesByHp.firstKey())?.value
            }
        }
    }

    /**
     * The order from the room, or from the chest near the blazes: one hanging over air above
     * the blazes means the highest first, one standing on a block the lowest first.
     */
    private fun detectOrder() {
        ChatUtils.addMessage(OpenExtrasReborn.CHAT_PREFIX + "Attempting to check chest location")
        try {
            if (blazesByHp.isEmpty()) return
            when (DungeonFeatures.currentRoomKey) {
                LOWER_BLAZE_ROOM_KEY -> {
                    setOrder(1, "§bSorting from §cHighest to Lowest")
                    return
                }
                UPPER_BLAZE_ROOM_KEY -> {
                    setOrder(2, "§bSorting from §aLowest to Highest")
                    return
                }
            }
            val blazes = blazesByHp.values
            val centerX = blazes.sumOf { it.x } / blazes.size
            val centerY = blazes.sumOf { it.y } / blazes.size
            val centerZ = blazes.sumOf { it.z } / blazes.size
            val level = mc.level ?: return
            for (blockEntity in loadedBlockEntities()) {
                if (blockEntity !is ChestBlockEntity || blockEntity.getOpenNess(1.0f) != 0.0f) continue
                val chestPos = blockEntity.blockPos
                if (abs(chestPos.x - centerX) >= 3.0 || abs(chestPos.z - centerZ) >= 3.0) continue
                val below = chestPos.below()
                if (level.getBlockState(below).isAir) {
                    if (below.y > centerY) setOrder(1, "§bChest Found. Sorting from §cHighest to Lowest")
                } else {
                    setOrder(2, "§bChest Found. Sorting from §aLowest to Highest")
                }
            }
            if (sortOrder != 0) return
            orderUnknown = false
            startTimer()
            ChatUtils.addMessage("§bUnable to locate Chest. Displaying both §cHighest §band §aLowest")
            nextBlaze = null
        } catch (_: Exception) {
        }
    }

    private fun setOrder(order: Int, message: String) {
        sortOrder = order
        orderUnknown = false
        startTimer()
        ChatUtils.addMessage(message)
        if (order == 1) lowestHpBlaze = null else highestHpBlaze = null
    }

    private companion object {
        const val LOWER_BLAZE_ROOM_KEY = "-60,-204"
        const val UPPER_BLAZE_ROOM_KEY = "-96,-204"
    }
}
