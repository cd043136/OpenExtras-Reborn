package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import net.minecraft.core.BlockPos
import net.minecraft.tags.ItemTags
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import java.awt.Color
import java.awt.Point
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * The Floor 7 arrow puzzle (the 5×5 wall of item frames): the path of arrows from the lime wool
 * to the red wool, and over each arrow how many more clicks it needs.
 *
 * The grid is indexed [row][column], with a border of empty cells. Cell values: 0 to 7 the
 * rotation an arrow should end at, 8 empty, 9 the start, 10 the end.
 *
 * Ported from OpenExtras features.dungeons.ArrowPuzzleSolver.
 */
class ArrowPuzzleSolver : PuzzleSolver() {
    private var grid = newGrid()
    private var searchQueue = ArrayDeque<Point>()
    private var pathQueue = ArrayDeque<Point>()
    private var solvedCells = newFlags()
    private var queuedCells = newFlags()
    private var visitedCells = newFlags()

    /** Each arrow's frame position and its clicks still needed (its rotation until solved). */
    val clicksNeeded: MutableMap<BlockPos, Int> = ConcurrentHashMap()

    /** True once the path is worked out. */
    @Volatile
    var initialized = false
        private set

    /** True once a grid with both its start and end was read. */
    private var gridRead = false

    @Volatile
    private var searching = false

    override val name = "Arrow Puzzle"
    override val roomKey = "f7"

    override fun onSolverTick() {
        if (initialized || !MiscFeatures.currentFloor.contains("7")) return
        if (!gridRead) {
            try {
                readGrid()
            } catch (_: Exception) {
                if (OerConfig.showErrorMessage) ChatUtils.sendError("An error was caught while solving Arrow Puzzle")
            }
            return
        }
        // The search can loop on a grid it cannot solve, so it runs off the client thread, one at a time.
        if (searching) return
        searching = true
        Thread {
            try {
                runSearch()
            } catch (_: Exception) {
                if (OerConfig.showErrorMessage) mc.execute { ChatUtils.sendError("An error was caught while solving Arrow Puzzle") }
            } finally {
                searching = false
            }
        }.apply { isDaemon = true }.start()
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (clicksNeeded.isEmpty() || !initialized) return
        for ((pos, clicks) in clicksNeeded) {
            RenderUtils.drawWorldTextWithShadow(pos.x + 0.3, pos.y + 0.7, pos.z + 0.5, (clicks % 8).toString(), Color.green)
        }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        initialized = false
        gridRead = false
        grid = newGrid()
        searchQueue = ArrayDeque()
        solvedCells = newFlags()
        queuedCells = newFlags()
        visitedCells = newFlags()
        pathQueue = ArrayDeque()
        clicksNeeded.clear()
    }

    /** Within 10 blocks of the wall: the arrows, the start (lime wool) and the end (red wool). */
    private fun readGrid() {
        for (row in grid) row.fill(EMPTY)
        val level = mc.level ?: return
        val player = mc.player ?: return
        if (WALL_CENTER.distSqr(BlockPos.containing(player.x, player.y + 0.5, player.z)) >= 100.0) return
        val frames = level.getEntitiesOfClass(ItemFrame::class.java, WALL_BOX) {
            it.item.`is`(Items.ARROW) || it.item.`is`(ItemTags.WOOL)
        }
        if (frames.size <= 5) return
        var foundStart = false
        var foundEnd = false
        for (frame in frames) {
            val pos = frame.pos
            val row = 125 - pos.y
            val column = pos.z - 74
            val item = frame.item
            when {
                item.`is`(Items.ARROW) -> {
                    grid[row][column] = 0
                    clicksNeeded[pos] = frame.rotation
                }
                item.`is`(Items.WOOL.red()) -> {
                    visitedCells[row][column] = true
                    foundEnd = true
                    grid[row][column] = END
                }
                item.`is`(Items.WOOL.lime()) -> {
                    queuedCells[row][column] = true
                    searchQueue.add(Point(row, column))
                    grid[row][column] = START
                    foundStart = true
                }
            }
        }
        if (foundStart && foundEnd) gridRead = true
    }

    /**
     * Walks out from the start, pointing each arrow along the path; arrows at a junction wait
     * until a neighbour is reached from the end. Then each arrow's clicks are the turns from
     * its rotation to the one it should have.
     */
    private fun runSearch() {
        while (true) {
            val next = searchQueue.poll()
            if (next != null) {
                if (solvedCells[next.x][next.y]) continue
                solvedCells[next.x][next.y] = true
                visitCell(next.x, next.y)
                continue
            }
            val waiting = pathQueue.poll() ?: break
            pointAtVisitedNeighbour(waiting.x, waiting.y)
        }
        initialized = true
        for (row in 1 until 6) {
            for (column in 1 until 6) {
                val target = grid[row][column]
                if (target >= EMPTY) continue
                clicksNeeded.computeIfPresent(BlockPos(-2, 125 - row, column + 74)) { _, rotation -> (target + 8 - rotation) % 8 }
            }
        }
    }

    /** Neighbours that are not empty, in a HashSet as in OpenExtras (its order picks between equals). */
    private fun neighbours(x: Int, y: Int): Set<Point> {
        val result = HashSet<Point>()
        if (grid[x][y + 1] != EMPTY) result.add(Point(x, y + 1))
        if (grid[x + 1][y] != EMPTY) result.add(Point(x + 1, y))
        if (grid[x][y - 1] != EMPTY) result.add(Point(x, y - 1))
        if (grid[x - 1][y] != EMPTY) result.add(Point(x - 1, y))
        return result
    }

    private fun visitCell(x: Int, y: Int) {
        if (grid[x][y] == EMPTY) return
        val neighbours = neighbours(x, y)
        // A corridor cell reached from one side points to the other, which is searched next.
        if (neighbours.size == 2 && neighbours.any { queuedCells[it.x][it.y] }) {
            for (n in neighbours) {
                if (queuedCells[n.x][n.y]) continue
                grid[x][y] = rotationTowards(n.x - x, n.y - y)
                queuedCells[x][y] = true
                if (grid[n.x][n.y] < EMPTY) searchQueue.add(Point(n.x, n.y))
            }
            return
        }
        for (n in neighbours) {
            if (neighbours.size > 1 && visitedCells[n.x][n.y]) {
                grid[x][y] = rotationTowards(n.x - x, n.y - y)
                visitedCells[x][y] = true
            }
        }
        searchQueue.addAll(neighbours)
        if (neighbours.size == 3) pathQueue.add(Point(x, y))
    }

    /** Points the cell at a visited neighbour, or puts it back in line. */
    private fun pointAtVisitedNeighbour(x: Int, y: Int) {
        for (n in neighbours(x, y)) {
            if (!visitedCells[n.x][n.y]) continue
            grid[x][y] = rotationTowards(n.x - x, n.y - y)
            visitedCells[x][y] = true
            return
        }
        pathQueue.add(Point(x, y))
    }

    /** The item frame rotation of an arrow pointing one cell over (rows go down, columns along). */
    private fun rotationTowards(dRow: Int, dColumn: Int) = when {
        dColumn == -1 -> 1
        dColumn == 1 -> 5
        dRow == 1 -> 3
        else -> 7
    }

    private companion object {
        const val EMPTY = 8
        const val START = 9
        const val END = 10
        val WALL_CENTER = BlockPos(-3, 121, 77)
        val WALL_BOX = AABB(-5.0, 115.0, 71.0, -1.0, 127.0, 81.0)

        fun newGrid() = Array(7) { IntArray(7) }
        fun newFlags() = Array(7) { BooleanArray(7) }
    }
}
