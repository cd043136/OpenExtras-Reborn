package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.Silverfish
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.awt.Color

/**
 * Ice Path: the silverfish (the one under a TNT item) is pushed along a known route; where it
 * stands tells how far along it is. The current leg is drawn green and the legs after it red.
 *
 * Ported from OpenExtras features.dungeons.IcePathSolver.
 */
class IcePathSolver : PuzzleSolver() {
    private var roomYaw = 0f
    private var silverfish: Silverfish? = null
    private var silverfishStartPos: BlockPos? = null
    private var pathOrigin = Vec3.ZERO
    private var chest: ChestBlockEntity? = null

    /** The leg of the route the silverfish is on, or -1 if unknown. */
    private var variant = -1

    override val name = "Ice Path"
    override val roomKey = "-60,-276"

    override fun onSolverTick() {
        val level = mc.level ?: return
        val player = mc.player ?: return
        if (!isInPuzzleRoom()) return
        startTimer()
        if (silverfish == null) {
            val nearby = level.getEntitiesOfClass(
                Silverfish::class.java,
                AABB(player.x - 10.0, player.y - 6.0, player.z - 10.0, player.x + 10.0, player.y + 6.0, player.z + 10.0),
            )
            if (nearby.size != 1) return
            val found = nearby[0]
            val items = level.getEntitiesOfClass(
                ItemEntity::class.java,
                AABB(found.x - 1.0, found.y, found.z - 1.0, found.x + 1.0, found.y + 5.0, found.z + 1.0),
            )
            if (items.isEmpty()) return
            if (items[0].item.`is`(Items.TNT)) {
                silverfish = found
                pathOrigin = Vec3(found.x, found.y + 0.2, found.z)
                silverfishStartPos = position(found)
                roomYaw = facingToYaw(found.direction)
                return
            }
            // Without the TNT it goes on to look for the chest, as in OpenExtras.
        }
        val chest = chest ?: run {
            val chests = loadedBlockEntities().filterIsInstance<ChestBlockEntity>()
                .filter { it.blockPos.y == 67 && it.blockPos.distSqr(position(player)) <= 1000.0 }
            if (chests.size == 1) {
                chest = chests[0]
                ChatUtils.addMessage(OpenExtrasReborn.CHAT_PREFIX + "Chest and Silverfish detected.")
            }
            return
        }
        if (chest.getOpenNess(1.0f) != 0.0f) {
            variant = -1
            return
        }
        val fish = silverfish ?: return
        val start = silverfishStartPos ?: return
        val hash = (chest.blockPos.distSqr(position(fish)) * start.distSqr(position(fish))).toInt()
        variant = VARIANT_BY_POSITION_HASH.getOrDefault(hash, variant)
    }

    override fun onChestOpened(chest: ChestBlockEntity) {
        if (chest === this.chest) markSolved()
    }

    override fun onRenderWorld(event: RenderWorldLastEvent) {
        if (variant == -1) return
        PATH_SEGMENTS.forEachIndexed { index, (from, to) ->
            if (index < variant) return@forEachIndexed
            val start = from.yRot(roomYaw).add(pathOrigin)
            val end = to.yRot(roomYaw).add(pathOrigin)
            RenderUtils.drawLine(start, end, if (index == variant) Color.green else Color.red)
        }
    }

    override fun onWorldJoin() {
        reset()
    }

    override fun reset() {
        silverfishStartPos = null
        silverfish = null
        chest = null
        variant = -1
    }

    /** 1.8.9's entity position: the block half a block above its feet. */
    private fun position(entity: Entity) = BlockPos.containing(entity.x, entity.y + 0.5, entity.z)

    private fun facingToYaw(facing: Direction) = when (facing) {
        Direction.SOUTH -> -1.5707964f
        Direction.NORTH -> 1.5707964f
        Direction.WEST -> 3.1415927f
        else -> 0.0f
    }

    private companion object {
        /** The leg of the route, by chest distance² × start distance² of the silverfish's position. */
        val VARIANT_BY_POSITION_HASH = mapOf(
            0 to 0, 5920 to 1, 6953 to 2, 61625 to 3, 15129 to 4,
            11072 to 5, 12997 to 6, 22265 to 7, 45008 to 8, 12017 to 9,
        )

        /** The route's legs from the silverfish's start, as laid out for a silverfish facing east. */
        val PATH_SEGMENTS = listOf(
            Vec3(0.0, 0.0, 0.0) to Vec3(0.0, 0.0, -4.0),
            Vec3(0.0, 0.0, -4.0) to Vec3(-1.0, 0.0, -4.0),
            Vec3(-1.0, 0.0, -4.0) to Vec3(-1.0, 0.0, -12.0),
            Vec3(-1.0, 0.0, -12.0) to Vec3(15.0, 0.0, -12.0),
            Vec3(15.0, 0.0, -12.0) to Vec3(15.0, 0.0, -11.0),
            Vec3(15.0, 0.0, -11.0) to Vec3(14.0, 0.0, -11.0),
            Vec3(14.0, 0.0, -11.0) to Vec3(14.0, 0.0, -13.0),
            Vec3(14.0, 0.0, -13.0) to Vec3(5.0, 0.0, -13.0),
            Vec3(5.0, 0.0, -13.0) to Vec3(5.0, 0.0, -6.0),
            Vec3(16.0, 0.0, -6.0) to Vec3(5.0, 0.0, -6.0),
        )
    }
}
