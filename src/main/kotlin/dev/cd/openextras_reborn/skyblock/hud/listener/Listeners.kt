package dev.cd.openextras_reborn.skyblock.hud.listener

import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent

/**
 * Gets every chat line, through ChatDispatcher. [cleanText] has no formatting codes;
 * [containsColon] says whether it has a colon (player messages do).
 *
 * Ported from OpenExtras skyblock.hud.listener.ChatListener.
 */
interface ChatListener {
    fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean)
}

/** A [ChatListener] that gets the action bar lines instead of chat. */
interface ActionBarListener : ChatListener

/** Called every 5 client ticks while in a world, through TickDispatcher. */
interface TickListener {
    fun onTick()
}

/** A [TickListener] called every 20 ticks instead. */
interface SlowTickListener : TickListener
