package dev.cd.openextras_reborn.event

import dev.cd.openextras_reborn.common.util.formattedText
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket

/**
 * Tab-list entries were added or renamed: each entry's display name as 1.8.9 formatted text, or
 * the player name when there is none.
 *
 * Ported from OpenExtras event.TabListUpdateEvent.
 */
class TabListUpdateEvent(packet: ClientboundPlayerInfoUpdatePacket) : Event() {
    @JvmField val entries: MutableList<String> = ArrayList()

    init {
        for (entry in packet.entries()) {
            val displayName = entry.displayName()
            if (displayName != null) {
                entries += displayName.formattedText
            } else {
                entries += entry.profile()?.name() ?: ""
            }
        }
    }
}
