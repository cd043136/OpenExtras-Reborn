package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.MapItem
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import java.awt.Color
import java.util.TreeMap
import java.util.regex.Pattern
import kotlin.math.floor

/**
 * Tic Tac Toe: the board is read from the item frames' maps, and the best move for O (by
 * minimax) is outlined green.
 *
 * Ported from OpenExtras features.dungeons.TicTacToeSolver.
 */
class TicTacToeSolver : PuzzleSolver() {
    /** The board by row and column: 'X', 'O', or 0 for empty. Cells are only ever filled in. */
    private var board = Array(3) { CharArray(3) }
    private var boardBox: AABB? = null
    private var bestMovePos: BlockPos? = null

    override val name = "Tic Tac Toe"
    override val roomKey = "-96,-168"

    override fun onSolverTick() {
        if (!isInPuzzleRoom()) return
        try {
            readBoard()
        } catch (e: Exception) {
            if (OerConfig.showErrorMessage) {
                ChatUtils.sendError("An error was caught while attempting to calculate Tic Tac Toe Moves. Please send the log file in support. You can disable this message by turning off §a\"Show Error Messages\"§c, but some features may not work as intended.")
            }
            OpenExtrasReborn.LOGGER.error(e.cause.toString())
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type.toInt() == 2) return
        val matcher = SOLVED_PATTERN.matcher(Utils.stripFormatting(TextCompat.formattedText(event.message)))
        if (matcher.find() && matcher.group("player") == mc.player?.name?.string) markSolved()
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        boardBox?.let { RenderUtils.drawBoxOutline(it, Color.GREEN) }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        board = Array(3) { CharArray(3) }
        boardBox = null
        bestMovePos = null
    }

    /**
     * With an odd number of marks on the board (O's turn), reads every map and outlines the best
     * move; otherwise nothing is outlined. A frame's column is how many iron blocks are to its side.
     */
    private fun readBoard() {
        val level = mc.level ?: return
        val player = mc.player ?: return
        val frames = level.getEntitiesOfClass(
            ItemFrame::class.java,
            AABB(player.x - 10.0, player.y - 6.0, player.z - 10.0, player.x + 10.0, player.y + 6.0, player.z + 10.0),
        ).filter { mapColors(it) != null }
        if (frames.size == 9 || frames.size % 2 != 1) {
            boardBox = null
            return
        }
        startTimer()
        var facing: Direction? = null
        for (frame in frames) {
            val colors = mapColors(frame) ?: continue
            facing = frame.direction
            val pos = BlockPos.containing(frame.x, floor(frame.y), frame.z)
            var column = 0
            for (i in 0..2) {
                val behind = pos.relative(facing.opposite).relative(facing.clockWise, i + 1)
                if (level.getBlockState(behind).block != Blocks.IRON_BLOCK) {
                    bestMovePos = behind.relative(facing).relative(facing.counterClockWise)
                    column = i
                    break
                }
            }
            val row = when (frame.y) {
                72.5 -> 0
                71.5 -> 1
                70.5 -> 2
                else -> continue
            }
            when (colors[8256].toInt() and 255) {
                114 -> board[row][column] = 'X'
                33 -> board[row][column] = 'O'
            }
        }
        val move = findBestMove() - 1
        if (move == -100) return
        val base = bestMovePos ?: return
        val side = facing!!.counterClockWise
        val x = if (facing.axis == Direction.Axis.Z) base.x + side.stepX * (move % 3).toDouble() else base.x.toDouble()
        val y = (72 - move / 3).toDouble()
        val z = if (facing.axis == Direction.Axis.X) base.z + side.stepZ * (move % 3).toDouble() else base.z.toDouble()
        boardBox = AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0)
    }

    private fun mapColors(frame: ItemFrame): ByteArray? {
        val id = frame.item.get(DataComponents.MAP_ID) ?: return null
        return MapItem.getSavedData(id, mc.level ?: return null)?.colors
    }

    /** The cell (1 to 9) whose O scores best, the last of equals; -99 with no empty cell. */
    private fun findBestMove(): Int {
        val moves = TreeMap<Int, Int>()
        forEachEmpty { row, column ->
            board[row][column] = 'O'
            val score = minimax(false, 0)
            board[row][column] = 0.toChar()
            moves[score] = row * 3 + column + 1
        }
        return if (moves.isEmpty()) -99 else moves.lastEntry().value
    }

    private fun minimax(oToMove: Boolean, depth: Int): Int {
        val score = evaluateBoard()
        if (score == 10 || score == -10) return score
        if (!hasEmptyCell()) return 0
        var best = if (oToMove) -1000 else 1000
        forEachEmpty { row, column ->
            board[row][column] = if (oToMove) 'O' else 'X'
            best = if (oToMove) maxOf(best, minimax(false, depth + 1)) else minOf(best, minimax(true, depth + 1))
            board[row][column] = 0.toChar()
        }
        return if (oToMove) best - depth else best + depth
    }

    private inline fun forEachEmpty(action: (Int, Int) -> Unit) {
        for (row in 0..2) for (column in 0..2) if (board[row][column] == 0.toChar()) action(row, column)
    }

    private fun hasEmptyCell() = board.any { row -> row.any { it == 0.toChar() } }

    /**
     * 10 for three O's in a line, -10 for three X's, else 0. As in OpenExtras, a main diagonal of
     * three equal cells (even empty ones) ends the check before the other diagonal.
     */
    private fun evaluateBoard(): Int {
        for (i in 0..2) {
            lineScore(board[i][0], board[i][1], board[i][2])?.let { return it }
        }
        for (i in 0..2) {
            lineScore(board[0][i], board[1][i], board[2][i])?.let { return it }
        }
        if (board[0][0] == board[1][1] && board[0][0] == board[2][2]) return lineScore(board[0][0], board[1][1], board[2][2]) ?: 0
        return lineScore(board[0][2], board[1][1], board[2][0]) ?: 0
    }

    private fun lineScore(a: Char, b: Char, c: Char): Int? = when {
        a != b || a != c -> null
        a == 'X' -> -10
        a == 'O' -> 10
        else -> null
    }

    private companion object {
        val SOLVED_PATTERN: Pattern = Pattern.compile("^PUZZLE SOLVED! (?<player>\\w+) tied Tic Tac Toe! Good job!")
    }
}
