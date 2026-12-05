package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default chat notifications. Ported from OpenExtras config.core.DefaultChatNotifications. */
internal class DefaultChatNotifications : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("s:You uncovered a treasure chest!", "&aTreasure Chest!", false))
        add(KeyValueEntry("s:A Vanquisher is spawning nearby!", "Vanquisher!", false))
    }
}
