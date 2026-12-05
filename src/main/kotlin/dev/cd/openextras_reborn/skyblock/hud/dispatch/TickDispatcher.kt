package dev.cd.openextras_reborn.skyblock.hud.dispatch

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft

/**
 * Calls the [TickListener]s every 5 client ticks and the [SlowTickListener]s every 20, while a
 * player exists. Ticks are only counted while in a world.
 *
 * Ported from OpenExtras skyblock.hud.dispatch.TickDispatcher.
 */
object TickDispatcher {
    private var tickCounter = 0
    private val listeners: MutableSet<TickListener> = HashSet()

    fun register(listener: TickListener) {
        listeners.add(listener)
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START || Minecraft.getInstance().player == null) return
        if (tickCounter % 5 == 0) {
            for (listener in listeners) {
                try {
                    if (listener !is SlowTickListener || tickCounter % 20 == 0) listener.onTick()
                } catch (e: Exception) {
                    if (OerConfig.showErrorMessage) {
                        ChatUtils.sendError(
                            "An error was caught while attempting to process tick events. Please send the log file in support. You can disable this message by turning off §a\"Show Error Messages\"§c, but some features may not work as intended.",
                        )
                        OpenExtrasReborn.LOGGER.error("Catching", e)
                        OpenExtrasReborn.LOGGER.error("Last Tick Elem: " + listener.javaClass)
                    }
                }
            }
        }
        tickCounter++
    }
}
