package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import net.minecraft.client.Minecraft

/**
 * Runs a task (or starts a thread) after a number of client ticks in a world. Leaving the world
 * drops it.
 *
 * Ported from OpenExtras common.util.DelayedTask.
 */
class DelayedTask private constructor(
    private val runnable: Runnable?,
    private val thread: Thread?,
    private var ticksRemaining: Int,
) {
    constructor(runnable: Runnable, ticksRemaining: Int) : this(runnable, null, ticksRemaining)

    constructor(thread: Thread, ticksRemaining: Int) : this(null, thread, ticksRemaining)

    init {
        EventBus.register(this)
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START) return
        val mc = Minecraft.getInstance()
        if (mc.player == null || mc.level == null) {
            EventBus.unregister(this)
            return
        }
        if (ticksRemaining < 1) {
            runnable?.run()
            thread?.start()
            EventBus.unregister(this)
        }
        ticksRemaining--
    }
}
