package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext

/**
 * Forge's `RenderWorldLastEvent`: the level has been drawn. 1.8.9 handlers drew with GL calls
 * here; on 26.3 they submit through [context].
 */
class RenderWorldLastEvent(@JvmField val context: LevelRenderContext, @JvmField val partialTicks: Float) : Event()
