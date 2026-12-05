package dev.cd.openextras_reborn

import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.event.FabricBridge
import net.fabricmc.api.ClientModInitializer

object OpenExtrasReborn : ClientModInitializer {
    const val MOD_ID = "openextras-reborn"

    override fun onInitializeClient() {
        OeSounds.init()
        FabricBridge.init()
    }
}
