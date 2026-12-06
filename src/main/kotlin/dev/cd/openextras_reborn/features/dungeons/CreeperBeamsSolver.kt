package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.EntitiesDestroyedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.awt.Color

/**
 * Creeper Beams: pairs of sea lanterns (or prismarine) on opposite sides of the creeper, each
 * pair boxed in its own colour. Killing the creeper solves it.
 *
 * Ported from OpenExtras features.dungeons.CreeperBeamsSolver.
 */
class CreeperBeamsSolver : PuzzleSolver() {
    private class Beam(val start: BlockPos, val end: BlockPos, val color: Color)

    private var beams = LinkedHashSet<Beam>()
    private val usedLanterns = HashSet<BlockPos>()
    private var needsScan = true
    private var creeper: Creeper? = null
    private var nextColorIndex = 0
    private var creeperTickCounter = 0

    override val name = "Creeper Beams"
    override val roomKey = "-60,-528"

    /** Every 2 seconds, until beams are found: the visible creeper nearby and the lanterns around it. */
    @SubscribeEvent
    fun onClientTickCreeper(event: TickEvent.ClientTickEvent) {
        val level = mc.level ?: return
        if (event.phase != TickEvent.Phase.START) return
        if (++creeperTickCounter % 40 != 0 || !isInPuzzleRoom()) return
        val player = mc.player ?: return
        val creepers = level.getEntitiesOfClass(
            Creeper::class.java,
            AABB(player.x - 14.0, player.y - 8.0, player.z - 13.0, player.x + 14.0, player.y + 8.0, player.z + 13.0),
        )
        val found = creepers.firstOrNull() ?: return
        if (found.isInvisible || beams.isNotEmpty()) return
        creeper = found
        startTimer()
        val pairs = LinkedHashSet<Beam>()
        val target = Vec3(found.x, 77.0, found.z)
        val from = BlockPos.containing(found.x - 14.0, 69.0, found.z - 13.0)
        val to = BlockPos.containing(found.x + 14.0, 86.0, found.z + 13.0)
        for (mutable in BlockPos.betweenClosed(from, to)) {
            val pos = mutable.immutable()
            if (!isLantern(level.getBlockState(pos).block) || !hasAirNeighbour(pos)) continue
            val center = Vec3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
            val nearest = findNearestLantern(raycast(center, target)) ?: continue
            if (center.y <= 68.0 || nearest.y <= 68) continue
            if (!hasAirNeighbour(nearest) || pos in usedLanterns || nearest in usedLanterns) continue
            usedLanterns.add(pos)
            usedLanterns.add(nearest)
            pairs.add(Beam(pos, nearest, Color(BEAM_COLORS[nextColorIndex++ % BEAM_COLORS.size])))
            beams = LinkedHashSet(pairs)
            needsScan = needsScan && beams.isEmpty()
        }
    }

    @SubscribeEvent
    fun onEntitiesDestroyed(event: EntitiesDestroyedEvent) {
        if (!MiscFeatures.inDungeon || needsScan || solved) return
        val target = creeper ?: return
        val level = mc.level ?: return
        if (event.entityIds.any { level.getEntity(it) === target }) {
            markSolved()
            solved = true
            creeper = null
        }
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (beams.isEmpty() || solved) return
        for (beam in beams) {
            val c = beam.color
            // The outline has green and blue swapped, as in OpenExtras.
            val outline = Color(c.red, c.blue, c.green, 153)
            val fill = Color(c.red, c.green, c.blue, 153)
            val s = beam.start
            RenderUtils.drawBoxWithFill(AABB(s.x - 0.0013, s.y - 0.003, s.z - 0.003, s.x + 1.003, s.y + 1.003, s.z + 1.003), outline, fill)
            val e = beam.end
            RenderUtils.drawBoxWithFill(AABB(e.x - 0.003, e.y - 0.003, e.z - 0.003, e.x + 1.003, e.y + 1.003, e.z + 1.003), outline, fill)
        }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        beams = LinkedHashSet()
        usedLanterns.clear()
        needsScan = true
        creeper = null
        nextColorIndex = 0
        solved = false
    }

    private fun hasAirNeighbour(pos: BlockPos): Boolean {
        val level = mc.level ?: return false
        return BlockPos.betweenClosed(pos.offset(1, 1, 1), pos.offset(-1, -1, -1)).any { level.getBlockState(it).isAir }
    }

    /** The first non-air block on the line from [from] towards [to] and twenty times as far again. */
    private fun raycast(from: Vec3, to: Vec3): BlockPos? {
        val level = mc.level ?: return null
        val d = to.subtract(from)
        for (i in 10 until 200) {
            val pos = BlockPos.containing(from.x + d.x / 10.0 * i, from.y + d.y / 10.0 * i, from.z + d.z / 10.0 * i)
            if (!level.getBlockState(pos).isAir) return pos
        }
        return null
    }

    /** The sea lantern, else the prismarine, closest to [pos] within 2 blocks across and 3 up or down. */
    private fun findNearestLantern(pos: BlockPos?): BlockPos? {
        if (pos == null) return null
        val level = mc.level ?: return null
        var nearest: BlockPos? = null
        var nearestDistance = 99.0
        for (candidate in BlockPos.betweenClosed(pos.offset(-2, -3, -2), pos.offset(2, 3, 2))) {
            if (!isLantern(level.getBlockState(candidate).block)) continue
            val distance = candidate.distSqr(pos)
            if (distance < nearestDistance) {
                nearest = candidate.immutable()
                nearestDistance = distance
            }
        }
        return nearest
    }

    private fun isLantern(block: Block) = block == Blocks.SEA_LANTERN || block in PRISMARINE

    private companion object {
        val BEAM_COLORS = intArrayOf(5304121, 12914961, 1257169, 1146669, 15553722, 15695117, 16119127, 14082288, 7024571, 3800796)

        /** 1.8.9's prismarine was one block with three looks. */
        val PRISMARINE = setOf(Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE)
    }
}
