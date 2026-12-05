package dev.cd.openextras_reborn.common.util

import net.minecraft.client.Minecraft

/**
 * What OpenExtras read from 1.8.9's BossStatus: the boss bar's name, which stays after the bar
 * goes away until it is cleared, and whether a bar is shown now (statusBarTime > 0).
 */
object BossBar {
    private var lastName = ""

    /** The first shown boss bar's name with its `§` codes, or the last one seen. */
    var name: String
        get() {
            Minecraft.getInstance().gui.hud.bossOverlay.events.values.firstOrNull()?.let { lastName = TextCompat.formattedText(it.name) }
            return lastName
        }
        set(value) {
            lastName = value
        }

    val shown: Boolean
        get() = Minecraft.getInstance().gui.hud.bossOverlay.events.isNotEmpty()
}
