package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.Vec3
import java.awt.Color
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Teleport Maze: pads already used are outlined red. Each teleport onto a fresh pad looks along
 * the player's facing for pads; the pads seen after every teleport narrow down to the final one,
 * which is filled green.
 *
 * Ported from OpenExtras features.dungeons.TeleportMazeSolver.
 */
class TeleportMazeSolver : PuzzleSolver() {
    private var finalPad: BlockPos? = null
    private val visitedPads = HashSet<BlockPos>()
    private var candidatePads = HashSet<BlockPos>()
    private var lastX = 0.0
    private var lastY = 0.0
    private var lastZ = 0.0
    private var mazeTickCounter = 0

    override val name = "Teleport Maze"
    override val roomKey = "-60,-456"

    @SubscribeEvent
    fun onClientTickMaze(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START || mc.level == null) return
        mazeTickCounter++
        trackTeleports()
        if (solved || mazeTickCounter % 4 != 0 || !isInPuzzleRoom()) return
        startTimer()
        findPuzzleChest()
        checkTeleport()
    }

    /**
     * A landing on a pad (y 69.5 after being higher) more than 2 blocks away, or more than half a
     * block on both axes, is a teleport. Far from the final pad, the maze is forgotten.
     */
    private fun trackTeleports() {
        val player = mc.player ?: return
        val pad = finalPad
        if (solved || visitedPads.isEmpty() || pad == null) return
        if (BlockPos.containing(player.x, player.y + 0.5, player.z).distSqr(pad) > 1600.0) {
            visitedPads.clear()
            candidatePads.clear()
            return
        }
        if (lastY > 69.5 && player.y == 69.5) {
            val dx = abs(player.x - lastX)
            val dz = abs(player.z - lastZ)
            if (dx > 2.0 || dz > 2.0 || (dz > 0.5 && dx > 0.5)) narrowCandidates(player)
        }
        lastX = player.x
        lastY = player.y
        lastZ = player.z
    }

    /** Keeps the candidate pads seen in the 40 blocks the player faces (all of them, the first time). */
    private fun narrowCandidates(player: Player) {
        if (candidatePads.size == 1) return
        var point = Vec3(player.x, 69.0, player.z)
        val yaw = player.yRot * Math.PI / 180.0
        val firstLook = candidatePads.isEmpty()
        val seen = HashSet<BlockPos>()
        val checked = HashSet<BlockPos>()
        repeat(80) {
            point = point.add(-(0.5 * sin(yaw)), 0.0, 0.5 * cos(yaw))
            val pos = BlockPos.containing(point)
            val center = findPadCenter(pos)
            if (center != null && checked.add(pos) && (firstLook || center in candidatePads)) seen.add(center)
        }
        candidatePads = seen
        if (candidatePads.size == 1) ChatUtils.addMessage(OpenExtrasReborn.CHAT_PREFIX + "Final Teleport Pad Found.")
    }

    private fun findPadCenter(pos: BlockPos): BlockPos? {
        val level = mc.level ?: return null
        return arrayOf(pos.offset(1, 0, 1), pos.offset(-1, 0, 1), pos.offset(-1, 0, -1), pos.offset(1, 0, -1))
            .firstOrNull { level.getBlockState(it).block == Blocks.END_PORTAL_FRAME }
    }

    /** The pad the player stands on is used. */
    private fun checkTeleport() {
        val level = mc.level ?: return
        val player = mc.player ?: return
        var pos = player.blockPosition()
        if ((pos.y != 69 && pos.y != 70) || pos in visitedPads) return
        val block = level.getBlockState(pos).block
        if (block == Blocks.END_PORTAL_FRAME) {
            visitPad(pos)
            return
        }
        if (block in STONE_SLABS) markPad(pos)
        pos = pos.below()
        if (level.getBlockState(pos).block != Blocks.END_PORTAL_FRAME) return
        visitPad(pos)
    }

    /** The first end portal frame around a pad's slab is that pad's centre. */
    private fun markPad(pos: BlockPos) {
        val level = mc.level ?: return
        for (candidate in BlockPos.betweenClosed(pos.offset(1, 0, 1), pos.offset(-1, 0, -1))) {
            if (level.getBlockState(candidate).block != Blocks.END_PORTAL_FRAME) continue
            visitPad(candidate.immutable())
            break
        }
    }

    /** The first pad used is where the final pad is looked for from. */
    private fun visitPad(pos: BlockPos) {
        if (visitedPads.isEmpty()) finalPad = pos
        visitedPads.add(pos)
    }

    /** Someone opening the chest near the final pad solves it. */
    private fun findPuzzleChest() {
        val pad = finalPad ?: return
        for (blockEntity in loadedBlockEntities()) {
            if (blockEntity !is ChestBlockEntity) continue
            val pos = blockEntity.blockPos
            if (pos.y != 70 || pos.distSqr(pad) > 80.0) continue
            if (blockEntity.getOpenNess(1.0f) != 0.0f) {
                visitedPads.clear()
                markSolved()
                solved = true
            }
        }
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (solved) return
        for (pad in visitedPads) RenderUtils.drawBlockOutline(pad, Color.red)
        if (candidatePads.size == 1) {
            RenderUtils.drawFilledBlock(candidatePads.first(), Color(Color.green.rgb and 0xC0FFFFFF.toInt(), true))
        }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        visitedPads.clear()
        finalPad = null
        candidatePads.clear()
    }

    private companion object {
        /** 1.8.9's stone slab block, in all its looks. */
        val STONE_SLABS = setOf(
            Blocks.SMOOTH_STONE_SLAB, Blocks.SANDSTONE_SLAB, Blocks.PETRIFIED_OAK_SLAB, Blocks.COBBLESTONE_SLAB,
            Blocks.BRICK_SLAB, Blocks.STONE_BRICK_SLAB, Blocks.NETHER_BRICK_SLAB, Blocks.QUARTZ_SLAB,
        )
    }
}
