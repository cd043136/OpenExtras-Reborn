package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player

/** Forge's `AttackEntityEvent` on the client: the player attacks [target]; cancelling stops it. */
@Cancelable
class AttackEntityEvent(@JvmField val entityPlayer: Player, @JvmField val target: Entity) : Event()
