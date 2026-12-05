package dev.cd.openextras_reborn

import dev.cd.openextras_reborn.common.render.OeRenderTypes
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.FabricBridge
import net.fabricmc.api.ClientModInitializer

object OpenExtrasReborn : ClientModInitializer {
    const val MOD_ID = "openextras-reborn"

    /** Put in front of the mod's chat messages. Ported from the OpenExtras mod class's chat prefix. */
    const val CHAT_PREFIX = "§3[OE] §a"

    @JvmStatic
    fun getChatPrefix(): String = CHAT_PREFIX

    override fun onInitializeClient() {
        OeSounds.init()
        OeRenderTypes.init()
        FabricBridge.init()
        EventBus.register(LocationTracker)
    }
}
