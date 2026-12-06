package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/** Forge's `ArrowNockEvent` on the client: the player starts drawing [bow]. */
class ArrowNockEvent(val entityPlayer: Player, val bow: ItemStack) : Event()

/** Forge's `ArrowLooseEvent` on the client: the player lets go of [bow] after [charge] ticks. */
class ArrowLooseEvent(val entityPlayer: Player, val bow: ItemStack, val charge: Int) : Event()
