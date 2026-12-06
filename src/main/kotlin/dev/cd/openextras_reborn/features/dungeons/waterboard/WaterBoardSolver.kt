package dev.cd.openextras_reborn.features.dungeons.waterboard

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.dungeons.PuzzleSolver
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LeverBlock
import net.minecraft.world.level.block.entity.ChestBlockEntity
import java.awt.Color

/**
 * Water Board: the room's layout (told by the blocks in its centre) gives which levers open
 * which wool gate; the levers to flip for the gates still standing are outlined in the gate's
 * colour. Optionally, where the water would flow now is shown.
 *
 * Ported from OpenExtras features.dungeons.waterboard.WaterBoardSolver (with its tiles, gate
 * colours and solutions).
 */
class WaterBoardSolver : PuzzleSolver() {
    private enum class GateColor(val color: Color, val woolColor: Block) {
        RED(Color(1.0f, 0.0f, 0.0f, 1.0f), Blocks.WOOL.red()),
        LIME(Color(0.0f, 1.0f, 0.0f, 1.0f), Blocks.WOOL.lime()),
        BLUE(Color(0.0f, 0.2f, 0.8f, 1.0f), Blocks.WOOL.blue()),
        ORANGE(Color(1.0f, 0.54f, 0.0f, 1.0f), Blocks.WOOL.orange()),
        PURPLE(Color(0.5f, 0.0f, 0.5f, 1.0f), Blocks.WOOL.purple()),
    }

    /**
     * One cell of the board's 19×19 cross-section, by column and row (row 0 at the top). Its
     * flow targets are the cells water in it runs into, or null if none.
     */
    private sealed class Tile(val pos: BlockPos, val column: Int, val row: Int) {
        abstract fun flowTargets(grid: Array<Array<Tile?>>): Array<Tile?>?
    }

    private class SolidTile(pos: BlockPos, column: Int, row: Int) : Tile(pos, column, row) {
        override fun flowTargets(grid: Array<Array<Tile?>>): Array<Tile?>? = null
    }

    /** Air with air or water below, and falling water: the water goes straight down. */
    private class FallingTile(pos: BlockPos, column: Int, row: Int) : Tile(pos, column, row) {
        override fun flowTargets(grid: Array<Array<Tile?>>): Array<Tile?>? = if (row >= 18) null else arrayOf(grid[column][row + 1])
    }

    /**
     * Air or water on a block: the water spreads sideways, up to 7 blocks, to the nearest drop
     * (both ways if equally near) or to a wall.
     */
    private class SpreadingTile(pos: BlockPos, column: Int, row: Int) : Tile(pos, column, row) {
        override fun flowTargets(grid: Array<Array<Tile?>>): Array<Tile?> {
            val line = Array(grid[0].size) { grid[it][row] }
            var fallDistance = 0
            var rightWall = 0
            var spreadRight = false
            var fallsRight = false
            var wallRight = false
            for (c in column until grid.size) {
                val tile = line[c]
                if (tile is SolidTile) {
                    wallRight = true
                    rightWall = c - column - 1
                    spreadRight = true
                    break
                }
                if (c - column > 7) {
                    rightWall = c - column
                    spreadRight = true
                    break
                }
                if (tile is FallingTile || tile is AirTile) {
                    fallDistance = c - column
                    fallsRight = true
                    break
                }
            }
            // With a wall or a far drop to the right, the left side is searched to its end.
            val searchLeftFully = wallRight || fallDistance > 5
            var leftWall = 0
            var spreadLeft = false
            var fallsLeft = false
            for (c in column downTo 0) {
                val distance = column - c
                if (!searchLeftFully && distance > fallDistance && fallsRight) break
                val tile = line[c]
                if (tile is SolidTile) {
                    leftWall = distance - 1
                    spreadLeft = true
                    break
                }
                if (distance > 7) {
                    leftWall = distance
                    spreadLeft = true
                    break
                }
                if (tile is FallingTile || tile is AirTile) {
                    if (distance < fallDistance) fallsRight = false
                    // As in OpenExtras, the left drop's distance also sets how far a right drop reaches.
                    fallDistance = distance
                    if (distance <= 5) spreadRight = false
                    fallsLeft = true
                    break
                }
            }
            val targets = ArrayList<Tile?>()
            if (fallsRight) targets.addAll(line.asList().subList(column, fallDistance + column + 1))
            if (fallsLeft) for (i in 0 downTo -fallDistance) targets.add(line[i + column])
            if (spreadRight) targets.addAll(line.asList().subList(column, rightWall + column + 1))
            if (spreadLeft) for (i in 0 downTo -leftWall) targets.add(line[i + column])
            return targets.toTypedArray()
        }
    }

    /** Air under something solid: like falling water, straight down. */
    private class AirTile(pos: BlockPos, column: Int, row: Int) : Tile(pos, column, row) {
        override fun flowTargets(grid: Array<Array<Tile?>>): Array<Tile?>? = if (row >= 18) null else arrayOf(grid[column][row + 1])
    }

    private var sourceTile: Tile? = null
    private var requiredGates: Set<GateColor> = LinkedHashSet()
    private var roomFacing: Direction? = null

    /** The room's layout, 1 to 4, or 0 while unknown. */
    private var variant = 0
    private var roomCenterX = 0
    private var roomCenterZ = 0
    private var chestX = 0
    private var chestZ = 0
    private var grid = newGrid()
    private var highlightPositions: Set<BlockPos> = HashSet()
    private var needsRescan = true
    private var waterTickCounter = 0

    override val name = "Water Board"
    override val roomKey = "-60,-60"

    @SubscribeEvent
    fun onClientTickWater(event: TickEvent.ClientTickEvent) {
        if (mc.level == null || solved || event.phase != TickEvent.Phase.START) return
        if (++waterTickCounter % 10 != 0 || !isInPuzzleRoom()) return
        if (variant == 0) {
            detectRoom()
            return
        }
        if (OerConfig.showWaterPath) simulate()
        detectRequiredGates()
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (variant == 0 || solved) return
        if (requiredGates.isNotEmpty()) renderLeverHints()
        val facing = roomFacing ?: return
        if (!OerConfig.showWaterPath) return
        for (pos in highlightPositions) RenderUtils.drawBlockFace(pos, Color(OerConfig.waterPathColor, true), facing)
    }

    /** Once the gates are open, opening the chest by the board solves it. */
    override fun onChestOpened(chest: ChestBlockEntity) {
        if (needsRescan || requiredGates.isNotEmpty()) return
        val pos = chest.blockPos
        if (pos.y == 56 && pos.distToLowCornerSqr(roomCenterX.toDouble(), 78.0, roomCenterZ.toDouble()) == 509.0) markSolved()
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        variant = 0
        roomFacing = null
        solved = false
        needsRescan = true
    }

    /**
     * The lever at y 60 within 13 blocks, the room facing away from the water beside it; the
     * board's top is 21 blocks back and 22 up from there. The blocks at the room's centre tell
     * the layout.
     */
    private fun detectRoom() {
        val level = mc.level ?: return
        val player = mc.player ?: return
        roomFacing = null
        requiredGates = LinkedHashSet()
        var lever: BlockPos? = null
        var x = (player.x - 13.0).toInt()
        while (x <= player.x + 13.0) {
            var z = (player.z - 13.0).toInt()
            while (z <= player.z + 13.0) {
                val pos = BlockPos(x, 60, z)
                if (level.getBlockState(pos).block == Blocks.LEVER) {
                    // As in OpenExtras, the last lever found and the last water beside any lever win.
                    for (facing in Direction.entries) {
                        if (level.getBlockState(pos.relative(facing)).block == Blocks.WATER) roomFacing = facing
                        lever = pos
                    }
                    break
                }
                z++
            }
            x++
        }
        val facing = roomFacing ?: return
        val top = (lever ?: return).relative(facing.opposite, 21).above(22)
        val topBlock = level.getBlockState(top).block
        if (topBlock != Blocks.WATER && topBlock != Blocks.LAPIS_BLOCK) return
        val center = top.relative(facing.opposite)
        grid = newGrid()
        sourceTile = FallingTile(top.below(3), 9, -1)
        buildGrid()
        val chest = top.relative(facing, 4)
        chestX = chest.x
        chestZ = chest.z
        roomCenterX = center.x
        roomCenterZ = center.z
        val found = BlockPos.betweenClosed(BlockPos(center.x + 1, 78, center.z + 1), BlockPos(center.x - 1, 77, center.z - 1))
            .map { boardBlock(level.getBlockState(it).block) }.toSet()
        val gold = Blocks.GOLD_BLOCK in found
        val clay = Blocks.TERRACOTTA in found
        val emerald = Blocks.EMERALD_BLOCK in found
        val quartz = Blocks.QUARTZ_BLOCK in found
        val diamond = Blocks.DIAMOND_BLOCK in found
        when {
            gold && clay -> variant = 1
            emerald && quartz -> variant = 2
            quartz && diamond -> variant = 3
            gold && quartz -> variant = 4
        }
        startTimer()
        OpenExtrasReborn.LOGGER.info("Water Room: Detected Type")
    }

    /** The board's cross-section, column by column from the right, each from the top down. */
    private fun buildGrid() {
        val level = mc.level ?: return
        val facing = roomFacing ?: return
        val source = sourceTile ?: return
        val corner = source.pos.below().relative(facing.clockWise, 9)
        val left = facing.counterClockWise
        fun isOpen(pos: BlockPos) = level.getBlockState(pos).let { it.isAir || it.block == Blocks.WATER }
        for (column in 0 until 19) {
            for (row in 0 until 19) {
                val pos = corner.below(row).relative(left, column)
                grid[column][row] = when {
                    !isOpen(pos) -> SolidTile(pos, column, row)
                    !isOpen(pos.below()) -> SpreadingTile(pos, column, row)
                    !isOpen(pos.above()) -> AirTile(pos, column, row)
                    else -> FallingTile(pos, column, row)
                }
            }
        }
    }

    /** Where water from the source reaches in 40 steps, shown as the water path. */
    private fun simulate() {
        try {
            buildGrid()
            val reached = HashSet<Tile>()
            sourceTile?.let { reached.add(it) }
            repeat(40) {
                for (tile in ArrayList(reached)) {
                    tile.flowTargets(grid)?.forEach { if (it != null) reached.add(it) }
                }
            }
            highlightPositions = reached.mapTo(HashSet()) { it.pos }
        } catch (_: Exception) {
        }
    }

    /** The wool gates still standing: three or more wool of a colour between the chest and the board. */
    private fun detectRequiredGates() {
        val level = mc.level ?: return
        val facing = roomFacing ?: return
        val chest = BlockPos(chestX, 56, chestZ)
        val from = chest.relative(facing, 2).relative(facing.counterClockWise)
        val to = chest.relative(facing, 7).above().relative(facing.clockWise)
        val wool = BlockPos.betweenClosed(from, to).map { level.getBlockState(it).block }
        requiredGates = GateColor.entries.filterTo(LinkedHashSet()) { gate -> wool.count { it == gate.woolColor } >= 3 }
        needsRescan = needsRescan && requiredGates.isEmpty()
    }

    /**
     * For each board block with a lever beside it, the levers above it (one per gate still
     * standing) that need flipping are outlined in the gate's colour.
     */
    private fun renderLeverHints() {
        val level = mc.level ?: return
        val facing = roomFacing ?: return
        val start = BlockPos(chestX, 61, chestZ).relative(facing, 2)
        val end = start.relative(facing, 10)
        for (pos in BlockPos.betweenClosed(start.relative(facing.counterClockWise, 6), end.relative(facing.clockWise, 6))) {
            val block = boardBlock(level.getBlockState(pos).block)
            if (block !in BOARD_BLOCKS) continue
            val lever = findAdjacentLever(pos, facing) ?: continue
            val powered = level.getBlockState(lever).getValue(LeverBlock.POWERED)
            var hint = lever.below()
            for (gate in requiredGates.toList()) {
                hint = hint.above()
                val opens = block in SOLUTIONS.getValue(variant).getValue(gate)
                if (opens != powered) RenderUtils.drawBlockOutline(hint, gate.color)
            }
        }
    }

    private fun findAdjacentLever(pos: BlockPos, facing: Direction): BlockPos? {
        val level = mc.level ?: return null
        val right = pos.relative(facing.clockWise)
        if (level.getBlockState(right).block == Blocks.LEVER) return right
        val left = pos.relative(facing.counterClockWise)
        return if (level.getBlockState(left).block == Blocks.LEVER) left else null
    }

    private companion object {
        fun newGrid() = Array(19) { arrayOfNulls<Tile>(19) }

        /** 1.8.9's quartz block, in all its looks, counts as one. */
        fun boardBlock(block: Block): Block =
            if (block == Blocks.CHISELED_QUARTZ_BLOCK || block == Blocks.QUARTZ_PILLAR) Blocks.QUARTZ_BLOCK else block

        val BOARD_BLOCKS = setOf(
            Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.COAL_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.TERRACOTTA,
        )

        /** By layout and gate: the board blocks whose levers must be on to open that gate. */
        val SOLUTIONS: Map<Int, Map<GateColor, Set<Block>>> = mapOf(
            1 to mapOf(
                GateColor.PURPLE to setOf(Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.TERRACOTTA, Blocks.DIAMOND_BLOCK),
                GateColor.ORANGE to setOf(Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK, Blocks.COAL_BLOCK),
                GateColor.BLUE to setOf(Blocks.TERRACOTTA, Blocks.COAL_BLOCK),
                GateColor.LIME to setOf(Blocks.COAL_BLOCK),
                GateColor.RED to setOf(),
            ),
            2 to mapOf(
                GateColor.PURPLE to setOf(),
                GateColor.ORANGE to setOf(Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK, Blocks.TERRACOTTA),
                GateColor.BLUE to setOf(Blocks.QUARTZ_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK),
                GateColor.LIME to setOf(Blocks.EMERALD_BLOCK, Blocks.QUARTZ_BLOCK),
                GateColor.RED to setOf(Blocks.QUARTZ_BLOCK, Blocks.COAL_BLOCK, Blocks.EMERALD_BLOCK),
            ),
            3 to mapOf(
                GateColor.PURPLE to setOf(Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.DIAMOND_BLOCK),
                GateColor.ORANGE to setOf(Blocks.EMERALD_BLOCK),
                GateColor.BLUE to setOf(Blocks.QUARTZ_BLOCK, Blocks.DIAMOND_BLOCK),
                GateColor.LIME to setOf(),
                GateColor.RED to setOf(Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK),
            ),
            4 to mapOf(
                GateColor.PURPLE to setOf(Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK, Blocks.TERRACOTTA),
                GateColor.ORANGE to setOf(Blocks.GOLD_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.TERRACOTTA),
                GateColor.BLUE to setOf(Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.COAL_BLOCK, Blocks.EMERALD_BLOCK, Blocks.TERRACOTTA),
                GateColor.LIME to setOf(Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK),
                GateColor.RED to setOf(Blocks.GOLD_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.TERRACOTTA),
            ),
        )
    }
}
