package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Event
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket
import net.minecraft.world.inventory.MenuType

/**
 * The server opened a window. [guiId] and [slotCount] keep 1.8.9's values: every chest-like
 * menu (`generic_9xN`) is `minecraft:chest` with N × 9 slots, as Hypixel's 1.8 server sent it.
 *
 * Ported from OpenExtras event.container.OpenWindowEvent.
 */
class OpenWindowEvent(packet: ClientboundOpenScreenPacket) : Event() {
    @JvmField var title: Component = packet.title
    @JvmField val windowId: Int = packet.containerId
    @JvmField var guiId: String
    @JvmField val slotCount: Int

    init {
        val type = packet.type
        val rows = CHEST_ROWS[type]
        if (rows != null) {
            guiId = "minecraft:chest"
            slotCount = rows * 9
        } else {
            guiId = BuiltInRegistries.MENU.getKey(type)?.toString() ?: ""
            slotCount = when (type) {
                MenuType.GENERIC_3x3 -> 9
                MenuType.HOPPER -> 5
                else -> 0 // TODO(port): 1.8.9 slot counts of other window types, if a feature needs them
            }
        }
    }

    private companion object {
        val CHEST_ROWS: Map<MenuType<*>, Int> = mapOf(
            MenuType.GENERIC_9x1 to 1, MenuType.GENERIC_9x2 to 2, MenuType.GENERIC_9x3 to 3,
            MenuType.GENERIC_9x4 to 4, MenuType.GENERIC_9x5 to 5, MenuType.GENERIC_9x6 to 6,
        )
    }
}
