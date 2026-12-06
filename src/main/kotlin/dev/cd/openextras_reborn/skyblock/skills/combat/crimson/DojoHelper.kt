package dev.cd.openextras_reborn.skyblock.skills.combat.crimson

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.block.Blocks

/**
 * Dojo Test of Mastery: a countdown (6.4 seconds) over each lime wool block as it appears.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.DojoHelper.
 */
object DojoHelper : ChatListener {
    private val woolChangeTimes = HashMap<BlockPos, Long>()
    private var inMastery = false

    fun init() {
        ChatDispatcher.register(this)
    }

    private fun active() = LocationTracker.currentIsland == SkyblockIsland.CRIMSON_ISLE &&
        LocationTracker.subLocation.contains("Dojo Arena") && OerConfig.dojoHelper && inMastery

    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!LocationTracker.onSkyblock || !active()) return
        val player = Minecraft.getInstance().player ?: return
        val playerPos = BlockPos.containing(player.x, player.y + 0.5, player.z)
        if (event.pos.distSqr(playerPos) > 600.0) return
        if (event.newState.isAir) {
            if (event.oldState.`is`(BlockTags.WOOL)) woolChangeTimes.remove(event.pos)
            return
        }
        if (!event.oldState.`is`(BlockTags.WOOL) && event.newState.`is`(Blocks.WOOL.lime())) {
            woolChangeTimes[event.pos] = System.currentTimeMillis()
        }
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        if (mc.player == null || mc.level == null || !active()) return
        val now = System.currentTimeMillis()
        for ((pos, time) in woolChangeTimes) {
            val left = 6400L - (now - time)
            val color = if (left < 250L) "§c" else "§b"
            RenderUtils.drawWorldText(pos.x + 0.5, pos.y + 2.7, pos.z + 0.5, color + maxOf(left, 0L) / 1000.0 + "s", 3.5f)
        }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        when {
            cleanText.contains("Test of Mastery") -> inMastery = true
            cleanText.contains("CHALLENGE COMPLETED") || cleanText.contains("CHALLENGE FAILED") -> {
                woolChangeTimes.clear()
                inMastery = false
            }
            cleanText.contains("Test of") -> inMastery = false
        }
    }
}
