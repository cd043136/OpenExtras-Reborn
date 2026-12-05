package dev.cd.openextras_reborn.event

import net.minecraft.client.gui.screens.Screen

/**
 * The open screen is about to change (posted before [dev.cd.openextras_reborn.event.game.GuiOpenEvent]).
 * Ported from OpenExtras event.GuiOpenChangeEvent.
 */
class GuiOpenChangeEvent(@JvmField var oldScreen: Screen?, @JvmField var newScreen: Screen?) : Event()
