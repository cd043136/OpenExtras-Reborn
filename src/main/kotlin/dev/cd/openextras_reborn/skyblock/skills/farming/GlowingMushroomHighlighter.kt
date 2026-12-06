package dev.cd.openextras_reborn.skyblock.skills.farming

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import java.awt.Color

/**
 * Glowing mushrooms on the Farming Islands (the mushrooms giving off mob spell particles)
 * boxed until they are broken.
 *
 * Ported from OpenExtras skyblock.skills.farming.GlowingMushroomHighlighter.
 */
object GlowingMushroomHighlighter {
    val glowingMushrooms = HashSet<BlockPos>()

    fun init() {
        FarmingCounterHud()
    }

    @SubscribeEvent
    fun onSpawnParticle(event: SpawnParticleEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.highlightGlowingMushrooms) return
        if (LocationTracker.currentIsland != SkyblockIsland.FARMING_ISLANDS || event.type != ParticleTypes.ENTITY_EFFECT) return
        val level = Minecraft.getInstance().level ?: return
        val pos = BlockPos.containing(event.x, event.y, event.z)
        for (i in -1..1) {
            val candidate = pos.below(i)
            val state = level.getBlockState(candidate)
            if (state.`is`(Blocks.BROWN_MUSHROOM) || state.`is`(Blocks.RED_MUSHROOM)) {
                glowingMushrooms.add(candidate)
                break
            }
        }
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        if (!OerConfig.highlightGlowingMushrooms) return
        val color = Color(OerConfig.mushroomOutlineColor, true)
        for (pos in glowingMushrooms) {
            try {
                val box = AABB(
                    pos.x + 0.25 - 0.0013, pos.y - 0.003, pos.z + 0.25 - 0.003,
                    pos.x + 1.003 - 0.25, pos.y + 0.503, pos.z - 0.25 + 1.003,
                )
                RenderUtils.drawFilledBox(box, color)
            } catch (_: Exception) {
            }
        }
    }

    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!OerConfig.highlightGlowingMushrooms || !LocationTracker.onSkyblock) return
        if (LocationTracker.currentIsland == SkyblockIsland.FARMING_ISLANDS && event.newState.isAir) glowingMushrooms.remove(event.pos)
    }
}

/**
 * The held farming tool's counter, with a large icon of its crop.
 *
 * Ported from OpenExtras skyblock.skills.farming.FarmingCounterHud.
 */
internal class FarmingCounterHud : HudElement("Farming Utilities", 0.689f, 0.544f), SlowTickListener {
    private var cropIcon: ItemStack? = null
    private var width = 80

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 50
    override fun getWidth() = width
    override fun isEnabled() = OerConfig.showFarmingCounter
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.GARDEN || island == SkyblockIsland.PRIVATE_ISLAND

    override fun render() {
        currentRow = 0
        val counter = CachedData.farmingCounter ?: return
        drawRow(16777215, "§2§lFarming Counter:", "")
        drawRow(16777215, "§6§lTotal:", "§6§l" + counter.minedCropsText)
        val pose = HudManager.graphics.pose()
        pose.pushMatrix()
        pose.translate(20.0f, 20.0f)
        pose.scale(3.0f, 3.0f)
        cropIcon?.let { renderItemStack(it) }
        pose.popMatrix()
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16777215, "§2§lFarming Counter:", "")
        drawRow(16777215, "§6§lTotal:", "§6§l0")
    }

    override fun onTick() {
        val counter = CachedData.farmingCounter ?: return
        cropIcon = counter.cropIcon
        width = mc.font.width("§6§lTotal: §6§l" + counter.minedCropsText)
    }
}
