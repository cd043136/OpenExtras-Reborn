package dev.cd.openextras_reborn.event.container

import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.item.ItemStack

/**
 * The server sent the full contents of the open container. Empty slots are [ItemStack.EMPTY]
 * (1.8.9 used null).
 *
 * Ported from OpenExtras event.container.ContainerItemsEvent.
 */
class ContainerItemsEvent(
    var screen: Screen?,
    var items: List<ItemStack>,
    val windowId: Int,
) : Event()
