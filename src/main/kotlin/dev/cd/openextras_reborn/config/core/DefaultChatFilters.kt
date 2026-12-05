package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default chat filters. Ported from OpenExtras config.core.DefaultChatFilters. */
internal class DefaultChatFilters : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("Ability Cooldown", "s:This ability is on cooldown for", false))
        add(KeyValueEntry("Kill Combo", "r:\\+\\d+ Kill Combo", false))
        add(KeyValueEntry("Damage Dealt", "Your &enem&for&damage.", false))
        add(KeyValueEntry("Not enough mana", "NOT ENOUGH MANA", false))
        add(KeyValueEntry("Auto-Recomb Messages", "s:Your Auto-Recomb", false))
        add(KeyValueEntry("Healing Messages", "healed you for&health!", false))
        add(KeyValueEntry("Stash Messages", "You have&stashed away!!", false))
    }
}
