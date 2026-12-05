package dev.cd.openextras_reborn.event

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState

/** A block in the client level is about to change. Ported from OpenExtras event.BlockChangeEvent. */
class BlockChangeEvent(
    @JvmField var pos: BlockPos,
    @JvmField var oldState: BlockState,
    @JvmField var newState: BlockState,
    @JvmField var flags: Int,
) : Event()
