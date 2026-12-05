package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level

/**
 * Forge's `PlayerInteractEvent` on the client: the player is about to right click the air or a
 * block, or start breaking a block. Cancelling stops the interaction.
 */
@Cancelable
class PlayerInteractEvent(
    @JvmField val entityPlayer: Player,
    @JvmField val action: Action,
    @JvmField val world: Level,
    @JvmField val pos: BlockPos?,
    @JvmField val face: Direction?,
) : Event() {
    enum class Action { RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK, LEFT_CLICK_BLOCK }
}
