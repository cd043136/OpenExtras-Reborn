package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.Vec3
import java.awt.Color

/**
 * Ice Fill: each of the three layers' layout is told by its stone blocks, and the path that
 * covers it is drawn green.
 *
 * Ported from OpenExtras features.dungeons.IceFillSolver.
 */
class IceFillSolver : PuzzleSolver() {
    /** A path: runs of [moves] blocks, alternating across and forward (forward first if [reversed]). */
    private class Pattern(val reversed: Boolean, vararg val moves: Int)

    private var roomFacing: Direction? = null
    private var chestPos: BlockPos? = null
    private var layer1Key = NO_KEY
    private var layer2Key = NO_KEY
    private var layer3Key = NO_KEY
    private var iceTickCounter = 0

    override val name = "Ice Fill"
    override val roomKey = "-132,-492"

    /** Every half second: the room's chest (iron bars two blocks in front), then the layouts. */
    @SubscribeEvent
    fun onClientTickIce(event: TickEvent.ClientTickEvent) {
        if (mc.level == null || event.phase != TickEvent.Phase.START) return
        if (++iceTickCounter % 10 != 0) return
        val player = mc.player ?: return
        val playerPos = BlockPos.containing(player.x, player.y + 0.5, player.z)
        for (blockEntity in loadedBlockEntities()) {
            if (blockEntity !is ChestBlockEntity) continue
            val pos = blockEntity.blockPos
            if (pos.y != 75 || pos.distSqr(playerPos) > 1000.0) continue
            if (isPuzzleChest(pos)) detectLayout()
        }
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (chestPos == null || roomFacing == null) return
        LAYER1_PATTERNS[layer1Key]?.let { renderPattern(it, 1) }
        LAYER2_PATTERNS[layer2Key]?.let { renderPattern(it, 2) }
        LAYER3_PATTERNS[layer3Key]?.let { renderPattern(it, 3) }
    }

    override fun onChestOpened(chest: ChestBlockEntity) {
        if (chest.blockPos == chestPos) markSolved()
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        chestPos = null
        roomFacing = null
        layer1Key = NO_KEY
        layer2Key = NO_KEY
        layer3Key = NO_KEY
    }

    private fun renderPattern(pattern: Pattern, layer: Int) {
        val chest = chestPos ?: return
        val facing = roomFacing ?: return
        val start = when (layer) {
            1 -> chest.relative(facing, 22).below(5)
            2 -> chest.relative(facing, 17).below(4)
            else -> chest.relative(facing, 10).below(3)
        }
        val origin = Vec3(start.x + 0.5, start.y + 0.05, start.z + 0.5)
        val yaw = facingToYaw(facing)
        var point = Vec3.ZERO
        pattern.moves.forEachIndexed { i, move ->
            val previous = point
            val forward = (i % 2 == 0) == pattern.reversed
            point = if (forward) point.add(0.0, 0.0, -move.toDouble()) else point.add(move.toDouble(), 0.0, 0.0)
            RenderUtils.drawLine(previous.yRot(yaw).add(origin), point.yRot(yaw).add(origin), Color.green)
        }
    }

    private fun facingToYaw(facing: Direction) = when (facing) {
        Direction.SOUTH -> 0.0f
        Direction.NORTH -> -3.1415927f
        Direction.WEST -> -1.5707964f
        else -> 1.5707964f
    }

    /**
     * Each layer's key is mostly its stone count; equal counts are told apart by where a stone
     * is. Done once, when the room is found.
     */
    private fun detectLayout() {
        val chest = chestPos ?: return
        val facing = roomFacing ?: return
        if (layer1Key != NO_KEY) return
        startTimer()
        val right = facing.clockWise
        val left = facing.counterClockWise
        val back = facing.opposite

        val layer1 = chest.relative(facing, 22).below(5)
        val stones1 = countStones(layer1.relative(left), layer1.relative(right).relative(back, 2))
        layer1Key = if (stones1 == 2) (if (isStone(layer1.relative(right))) -2 else 2) else stones1

        val layer2 = chest.relative(facing, 17).below(4)
        val box2 = BlockPos.betweenClosed(layer2.relative(left, 2), layer2.relative(right, 2).relative(back, 4))
        val stones2 = box2.count { isStone(it) }
        layer2Key = when (stones2) {
            2 -> {
                // The stone 15 ahead: a stone beside it (east, west, north, south first) to the right is 1, else -1.
                val marker = chest.relative(facing, 15).below(4)
                val side = if (isStone(marker)) NEIGHBOUR_ORDER.firstOrNull { isStone(marker.relative(it)) } else null
                when (side) {
                    null -> 2
                    right -> 1
                    else -> -1
                }
            }
            // With a stone 14 ahead, only two stones side by side make it 3; otherwise the key is
            // left as it was, as in OpenExtras.
            4 -> if (!isStone(chest.relative(facing, 14).below(4))) 4
                else if (box2.any { pos -> isStone(pos) && NEIGHBOUR_ORDER.any { isStone(pos.relative(it)) } }) 3
                else layer2Key
            else -> stones2
        }

        val layer3 = chest.relative(facing, 10).below(3)
        val stones3 = countStones(layer3.relative(left, 3), layer3.relative(right, 3).relative(back, 6))
        layer3Key = if (stones3 == 6) (if (isStone(chest.relative(facing, 9).below(3))) 5 else 6) else stones3
    }

    private fun countStones(from: BlockPos, to: BlockPos) = BlockPos.betweenClosed(from, to).count { isStone(it) }

    private fun isStone(pos: BlockPos) = mc.level?.getBlockState(pos)?.block in STONE

    /** The puzzle's chest: iron bars two blocks in front with air above, and stone below it. */
    private fun isPuzzleChest(pos: BlockPos): Boolean {
        val level = mc.level ?: return false
        val state = level.getBlockState(pos)
        if (!state.hasProperty(ChestBlock.FACING)) return false
        val facing = state.getValue(ChestBlock.FACING)
        val bars = pos.relative(facing, 2)
        if (level.getBlockState(bars).block != Blocks.IRON_BARS || !level.getBlockState(bars.above()).isAir) return false
        if (!isStone(pos.below())) return false
        chestPos = pos
        roomFacing = facing
        return true
    }

    private companion object {
        const val NO_KEY = -10
        val NEIGHBOUR_ORDER = arrayOf(Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH)

        /** 1.8.9's stone block, in all its looks. */
        val STONE: Set<Block> = setOf(
            Blocks.STONE, Blocks.GRANITE, Blocks.POLISHED_GRANITE, Blocks.DIORITE,
            Blocks.POLISHED_DIORITE, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE,
        )

        val LAYER1_PATTERNS = mapOf(
            -2 to Pattern(false, 1, 1, -2, 1, 1, 1),
            2 to Pattern(false, -1, 1, 2, 1, -1, 1),
            4 to Pattern(true, 1, -1, 1, 1, 1),
        )
        val LAYER2_PATTERNS = mapOf(
            -1 to Pattern(true, 1, 1, -1, 1, 4, -1, -1, -2, -3, -1, 4, 2, 1),
            1 to Pattern(true, 1, -1, -1, -1, 4, 1, -1, 2, -3, 1, 4, -2, 1),
            2 to Pattern(false, -2, 1, 1, 1, -1, 2, 1, -1, 1, -1, 1, -2, 1, 4, -2, 1),
            3 to Pattern(false, -2, 4, 1, -2, 2, -2, 1, 4, -2, 1),
            4 to Pattern(false, -2, 3, 1, -1, 1, -1, 1, -1, 1, 4, -1, -1, -1, 2),
            6 to Pattern(false, -1, 1, -1, 1, 1, 1, 1, -1, 1, -2, 1, 4, -2, 1),
        )
        val LAYER3_PATTERNS = mapOf(
            4 to Pattern(true, 3, -1, -3, -1, 1, -1, 1, 1, 1, -1, 3, 1, -2, 1, 1, 3, -2, -1, -3, 2, 1, -1, 1, 1, 4, -3, 1),
            5 to Pattern(false, 1, 1, 1, -1, 1, 5, -1, 1, -1, -2, 1, -1, -2, -1, -1, -2, -2, 1, 1, 1, -1, 1, 2, 1, -2, 2, 1, -1, 2, 2),
            6 to Pattern(false, -3, 6, 1, -5, 3, -1, 2, 1, -1, 1, 1, 4, -1, -3, -3, 1, 2, 1, -1, 2),
            8 to Pattern(true, 1, -1, -1, -2, 1, 1, 1, -1, 4, 1, -2, 1, 1, 1, -3, 1, 2, 1, -4, 1, 6, -3, 1),
            10 to Pattern(false, -1, 2, -1, -2, -1, 6, 1, -2, 1, 1, 2, -1, 1, -2, -1, -2, 2, 5, -1, 1, -2, 1),
        )
    }
}
