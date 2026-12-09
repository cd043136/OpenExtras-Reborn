package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.command.OeCommand
import dev.cd.openextras_reborn.command.completion
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.awt.Point
import java.util.ArrayDeque
import java.util.TreeSet

/**
 * Boulder: the boxes (planks) on the 6×7 board are read and a search finds pushes that open a
 * way from the entrance to the far row. Each push is numbered over its box; the next box is
 * filled green and its button red. Pressing another button starts over a second later.
 *
 * The grid is indexed [row][column]: row 0 is the far side (the goal), rows 1 to 6 the board,
 * row 7 the entrance. Cells: 1 a box, 0 free, -1 off the board.
 *
 * Ported from OpenExtras features.dungeons.BoulderSolver (with its /boxsolve command).
 */
class BoulderSolver : PuzzleSolver() {
    /** One push: the box's cell and the way it goes (1 to 4: forward, back, left, right). */
    private class Move(val boxPos: Point, val direction: Int)

    private class State(
        val grid: Array<IntArray>,
        val playerPos: Point,
        val moves: ArrayDeque<Move> = ArrayDeque(),
        val cost: Int = 0,
    )

    private var grid = newGrid()
    private var searchQueue = ArrayDeque<State>()

    /** Solved states by cost; as a TreeSet by cost, a state costing the same as one in it is dropped. */
    private var openSet = TreeSet<State>(compareBy { it.cost })
    private var seenStates = HashSet<Long>()
    private var roomCorner: BlockPos? = null
    private var boardOrigin: BlockPos? = null
    private var nextClickPos: BlockPos? = null
    private var roomFacing: Direction? = null

    @Volatile
    private var solution: State? = null
    private var searchTimeoutMs = 5000
    private var statesExplored = 0
    private var needsSolve = true

    @Volatile
    private var searching = false

    override val name = "Boulder"
    override val roomKey = "-60,-564"

    /** `solved` here means the boxes were found; it is cleared again to read the board anew. */
    override fun onSolverTick() {
        if (solved || !isInPuzzleRoom()) return
        startTimer()
        if (roomCorner == null) {
            findRoom()
            return
        }
        readBoard()
        if (searching) return
        searching = true
        Thread {
            try {
                if (!runSearch()) {
                    when (searchTimeoutMs) {
                        5000 -> mc.execute { ChatUtils.sendInfo("Unable to solve current box puzzle orientation within given 5 seconds. Run §d/boxsolve override §ato give the algorithm more time to solve.") }
                        20000 -> mc.execute { ChatUtils.sendInfo("Unable to solve current box puzzle orientation within given 20 seconds. This likely means the box room is glitched, or unsolvable.") }
                    }
                }
            } finally {
                searching = false
            }
        }.apply { isDaemon = true }.start()
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        val solution = solution ?: return
        val player = mc.player ?: return
        val origin = boardOrigin ?: return
        val facing = roomFacing ?: return
        if (player.distanceToSqr(Vec3.atLowerCornerOf(origin)) > 1600.0) return
        val moves = solution.moves.toList()
        moves.forEachIndexed { i, move ->
            val pos = boxBlock(origin, facing, move.boxPos)
            RenderUtils.drawWorldText(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5, (i + 1).toString())
        }
        val next = moves.firstOrNull() ?: return
        val box = boxBlock(origin, facing, next.boxPos)
        RenderUtils.drawFilledBlockWithOutline(box, Color(Color.green.rgb and 0xC0FFFFFF.toInt(), true))
        val click = nextClickPos ?: clickPos(next, box, facing).also { nextClickPos = it }
        RenderUtils.drawFilledBlock(click, Color(Color.red.rgb and 0xC0FFFFFF.toInt(), true))
    }

    /** The shown button moves on to the next push; any other button on the floor starts over. */
    @SubscribeEvent
    fun onPlayerInteractBoulder(event: PlayerInteractEvent) {
        val target = nextClickPos ?: return
        val pos = event.pos ?: return
        val solution = solution ?: return
        if (mc.level?.getBlockState(pos)?.block != Blocks.STONE_BUTTON || pos.y != 65) return
        if (pos == target) {
            solution.moves.poll()
            needsSolve = false
            nextClickPos = null
            return
        }
        DelayedTask({
            needsSolve = true
            solved = false
        }, 20)
    }

    override fun onChestOpened(chest: ChestBlockEntity) {
        if (chest.blockPos == roomCorner) markSolved()
    }

    /** Only says how long it took; [solved] keeps its own meaning here. */
    override fun markSolved() {
        if (startTime == -1L) return
        val took = System.currentTimeMillis() - startTime
        startTime = -1L
        if (OerConfig.dungeonPuzzleTimer) {
            ChatUtils.sendInfo("§b$name §btook " + String.format("%,.2f", took / 1000.0) + " seconds to solve.")
        }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        restart(5000)
        roomCorner = null
    }

    /** Forgets the board and the solution, to search again with [timeoutMs]. */
    private fun restart(timeoutMs: Int) {
        for (row in grid) row.fill(-1)
        searchQueue.clear()
        openSet.clear()
        statesExplored = 0
        seenStates.clear()
        solution = null
        nextClickPos = null
        needsSolve = true
        searchTimeoutMs = timeoutMs
    }

    private fun readBoard() {
        val corner = roomCorner ?: return
        val facing = roomFacing ?: return
        val level = mc.level ?: return
        val origin = corner.relative(facing, 5).relative(facing.clockWise, 9).below()
        boardOrigin = origin
        var anyBox = false
        for (row in 0 until 6) {
            for (column in 0 until 7) {
                val pos = origin.relative(facing.counterClockWise, column * 3).relative(facing, row * 3)
                if (level.getBlockState(pos).`is`(BlockTags.PLANKS)) {
                    grid[row + 1][column] = 1
                    anyBox = true
                } else {
                    grid[row + 1][column] = 0
                }
            }
        }
        if (!solved && anyBox) {
            solved = true
            ChatUtils.sendInfo("Located Box Positions")
        }
    }

    /**
     * The room's chest: on the floor (y 66) with stained clay beside it (the room faces away
     * from that), and a log with iron bars over it two blocks ahead and three up.
     */
    private fun findRoom() {
        val level = mc.level ?: return
        val player = mc.player ?: return
        val playerPos = BlockPos.containing(player.x, player.y + 0.5, player.z)
        for (blockEntity in loadedBlockEntities()) {
            if (blockEntity !is ChestBlockEntity) continue
            val pos = blockEntity.blockPos
            if (pos.y != 66 || pos.distSqr(playerPos) > 900.0) continue
            val facing = CLAY_SIDES.firstOrNull { (side, _) -> isStainedClay(pos.relative(side)) }?.second ?: continue
            val above = pos.relative(facing, 2).above(3)
            if (level.getBlockState(above).block !in LOGS || level.getBlockState(above.above()).block != Blocks.IRON_BARS) continue
            roomCorner = pos
            roomFacing = facing
            break
        }
    }

    private fun isStainedClay(pos: BlockPos): Boolean {
        val state = mc.level?.getBlockState(pos) ?: return false
        return state.`is`(BlockTags.TERRACOTTA) && !state.`is`(Blocks.TERRACOTTA)
    }

    /**
     * Best-first over box pushes from the entrance: a state where the far row can be walked to
     * is a solution. Stops after 6 solutions or the time limit; the cheapest is kept.
     */
    private fun runSearch(): Boolean {
        if (!needsSolve) return true
        nextClickPos = null
        openSet = TreeSet(compareBy { it.cost })
        statesExplored = 0
        searchQueue = ArrayDeque()
        seenStates = HashSet()
        searchQueue.add(State(grid, Point(7, 0)))
        val start = System.currentTimeMillis()
        while (searchQueue.isNotEmpty()) {
            if (System.currentTimeMillis() - start > searchTimeoutMs) {
                if (statesExplored == 0) return false
                break
            }
            if (statesExplored > 5) break
            val state = searchQueue.poll() ?: continue
            if (!seenStates.add(hashGrid(state.grid))) continue
            if (state.playerPos.x == 0) {
                openSet.add(state)
                statesExplored++
                continue
            }
            grid = state.grid
            // Every cell the player can walk to; reaching the far row is a solution.
            val reachable = HashSet<Point>()
            val queue = ArrayDeque<Point>()
            queue.add(state.playerPos)
            while (queue.isNotEmpty()) {
                val point = queue.poll()
                if (!reachable.add(point)) continue
                for (cell in neighbours(point)) {
                    if (cell.x == 0) {
                        openSet.add(state)
                        statesExplored++
                        queue.clear()
                        break
                    }
                    if (grid[cell.x][cell.y] != 1) queue.add(cell)
                }
            }
            for (point in reachable) expand(point, grid, state)
        }
        if (statesExplored == 0) return false
        solution = openSet.pollFirst() ?: return false
        return true
    }

    /** Queues each push the player can make from [point]. */
    private fun expand(point: Point, grid: Array<IntArray>, state: State) {
        for (box in neighbours(point)) {
            val pushed = grid.map { it.clone() }.toTypedArray()
            val move = tryPush(point, box, pushed) ?: continue
            if (hashGrid(pushed) in seenStates) continue
            searchQueue.add(State(pushed, move.boxPos, ArrayDeque(state.moves).apply { add(move) }, state.cost + 1))
        }
    }

    /** Pushes the box at [box] away from [from] into a free board cell, or null if it cannot go. */
    private fun tryPush(from: Point, box: Point, grid: Array<IntArray>): Move? {
        val x = box.x
        val y = box.y
        if (grid[x][y] != 1 || x == 0 || x == 7) return null
        val (toX, toY, direction) = when {
            x - from.x == -1 -> Triple(x - 1, y, 1)
            x - from.x == 1 -> Triple(x + 1, y, 2)
            y - from.y == -1 -> if (y == 0) return null else Triple(x, y - 1, 3)
            y - from.y == 1 -> if (y == 6) return null else Triple(x, y + 1, 4)
            else -> return null
        }
        if (grid[toX][toY] != 0) return null
        grid[toX][toY] = 1
        grid[x][y] = 0
        return Move(Point(x, y), direction)
    }

    /** The cells next to [point] inside the 8×7 grid, in a HashSet as in OpenExtras. */
    private fun neighbours(point: Point): Set<Point> {
        val x = point.x
        val y = point.y
        val result = HashSet<Point>()
        when (y) {
            0 -> result.add(Point(x, 1))
            6 -> result.add(Point(x, 5))
            in 1..5 -> {
                result.add(Point(x, y + 1))
                result.add(Point(x, y - 1))
            }
        }
        when (x) {
            0 -> result.add(Point(1, y))
            7 -> result.add(Point(6, y))
            in 1..6 -> {
                result.add(Point(x + 1, y))
                result.add(Point(x - 1, y))
            }
        }
        return result
    }

    private fun hashGrid(grid: Array<IntArray>): Long = grid.fold(0L) { hash, row -> 7L * hash + row.contentHashCode() }

    private fun boxBlock(origin: BlockPos, facing: Direction, cell: Point): BlockPos =
        origin.relative(facing.counterClockWise, cell.y * 3).relative(facing, (cell.x - 1) * 3)

    /** The button that pushes the box at [box] the way [move] goes. */
    private fun clickPos(move: Move, box: BlockPos, facing: Direction): BlockPos = when (move.direction) {
        1 -> box.relative(facing, 2)
        2 -> box.relative(facing.opposite, 2)
        3 -> box.relative(facing.counterClockWise, 2)
        else -> box.relative(facing.clockWise, 2)
    }

    /** `/boxsolve override` searches again for 20 seconds, `/boxsolve resolve` for 5. */
    val command = OeCommand(
        "boxsolve", "boxsolve [override/resolve]",
        completions = completion { literal("override", "resolve") },
    ) { args ->
        when (args.firstOrNull()) {
            "override" -> {
                solved = false
                restart(20000)
                ChatUtils.sendInfo("Attempting to solve box puzzle orientation in 20 seconds")
            }
            "resolve" -> {
                solved = false
                restart(5000)
                ChatUtils.sendInfo("Attempting to resolve box puzzle orientation")
            }
            else -> throw CommandUsageException()
        }
    }

    private companion object {
        /** The side with stained clay, and the way the room faces then. */
        val CLAY_SIDES = listOf(
            Direction.NORTH to Direction.SOUTH,
            Direction.EAST to Direction.WEST,
            Direction.SOUTH to Direction.NORTH,
            Direction.WEST to Direction.EAST,
        )

        /** 1.8.9's first log block, in all its looks. */
        val LOGS = setOf(
            Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG,
            Blocks.OAK_WOOD, Blocks.SPRUCE_WOOD, Blocks.BIRCH_WOOD, Blocks.JUNGLE_WOOD,
        )

        fun newGrid() = Array(8) { IntArray(7) { -1 } }
    }
}
