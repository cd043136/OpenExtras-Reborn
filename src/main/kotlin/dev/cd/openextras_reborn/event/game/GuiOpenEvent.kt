package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Cancelable
import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.gui.screens.Screen

/**
 * Forge's `GuiOpenEvent`: [gui] is about to be shown (null closes the screen). Handlers may swap
 * [gui] or cancel to keep the current screen.
 */
@Cancelable
class GuiOpenEvent(@JvmField var gui: Screen?) : Event()
