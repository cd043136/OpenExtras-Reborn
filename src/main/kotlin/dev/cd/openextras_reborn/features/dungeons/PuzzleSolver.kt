package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import net.minecraft.client.Minecraft
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.level.chunk.status.ChunkStatus

/**
 * A dungeon puzzle's solver. Enabled solvers are on the event bus: a solver tick every 5 ticks,
 * a world join (at most every 5 seconds), world rendering, and opening a chest in its room.
 * [markSolved] says how long the puzzle took, timed from [startTimer].
 *
 * Ported from OpenExtras features.dungeons.PuzzleSolver.
 */
abstract class PuzzleSolver {
    protected val mc: Minecraft = Minecraft.getInstance()
    var isActive = false
        private set
    protected var tickCounter = 0
    var solved = false
    protected var startTime = -1L
    private var lastWorldJoinTime = -1L

    abstract val name: String

    /** The sidebar's room key of the puzzle's room, or null if none. */
    protected abstract val roomKey: String?

    abstract fun reset()

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (mc.level == null || event.phase != TickEvent.Phase.START) return
        if (++tickCounter % 5 == 0) onSolverTick()
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        val now = System.currentTimeMillis()
        if (event.entity === mc.player && now - lastWorldJoinTime > 5000L) {
            onWorldJoin()
            lastWorldJoinTime = now
        }
    }

    @SubscribeEvent
    open fun onRenderWorldLast(event: RenderWorldLastEvent) {
        if (mc.level != null) onRenderWorld(event)
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || !isInPuzzleRoom()) return
        val pos = event.pos ?: return
        val chest = mc.level?.getBlockEntity(pos) as? ChestBlockEntity ?: return
        onChestOpened(chest)
    }

    protected open fun onSolverTick() {
    }

    protected open fun onWorldJoin() {
    }

    protected open fun onRenderWorld(event: RenderWorldLastEvent) {
    }

    protected open fun onChestOpened(chest: ChestBlockEntity) {
    }

    fun enable() {
        if (isActive) return
        solved = false
        isActive = true
        startTime = -1L
        reset()
        EventBus.register(this)
    }

    open fun disable() {
        if (!isActive) return
        isActive = false
        startTime = -1L
        EventBus.unregister(this)
    }

    /** In the puzzle's room, or anywhere while the sidebar shows no room. */
    protected open fun isInPuzzleRoom(): Boolean {
        val key = roomKey ?: return false
        return DungeonFeatures.currentRoomKey.isEmpty() || DungeonFeatures.currentRoomKey == key
    }

    protected fun startTimer() {
        if (startTime == -1L) startTime = System.currentTimeMillis()
    }

    protected open fun markSolved() {
        if (solved || startTime == -1L) return
        solved = true
        val took = System.currentTimeMillis() - startTime
        if (OerConfig.dungeonPuzzleTimer) {
            ChatUtils.sendInfo("§b$name §btook " + String.format("%,.2f", took / 1000.0) + " seconds to solve.")
        }
    }

    /**
     * The block entities of the chunks around the player (1.8.9 kept one list of every loaded
     * block entity).
     */
    protected fun loadedBlockEntities(): List<BlockEntity> {
        val level = mc.level ?: return emptyList()
        val player = mc.player ?: return emptyList()
        val radius = mc.options.renderDistance().get() + 1
        val centerX = player.blockPosition().x shr 4
        val centerZ = player.blockPosition().z shr 4
        val result = ArrayList<BlockEntity>()
        for (x in centerX - radius..centerX + radius) {
            for (z in centerZ - radius..centerZ + radius) {
                val chunk = level.chunkSource.getChunk(x, z, ChunkStatus.FULL, false) ?: continue
                result.addAll(chunk.blockEntities.values)
            }
        }
        return result
    }
}
