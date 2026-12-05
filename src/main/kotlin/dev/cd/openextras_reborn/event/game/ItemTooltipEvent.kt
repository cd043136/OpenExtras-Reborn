package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/**
 * Forge's `ItemTooltipEvent`. [toolTip] holds the lines the way 1.8.9 built them, as legacy
 * `§` strings: the name first (`§o` + name + `§r` for renamed items), then each lore line as
 * `§5§o` + line. If a handler changes the list, the tooltip shown is rebuilt from it.
 */
class ItemTooltipEvent(
    @JvmField val itemStack: ItemStack,
    @JvmField val entityPlayer: Player?,
    @JvmField val toolTip: MutableList<String>,
    @JvmField val showAdvancedItemTooltips: Boolean,
) : Event()
