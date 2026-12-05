package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default dungeon split messages. Ported from OpenExtras config.core.DefaultSplitMessages. */
internal class DefaultSplitMessages : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("&2Blood Open", "The BLOOD DOOR has been opened!"))
        add(KeyValueEntry("&bBlood Clear", "You have proven yourself. You may pass."))
        add(KeyValueEntry("&dBoss Entry", "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"))
        add(KeyValueEntry("&5Maxor Kill", "[BOSS] Storm: Pathetic Maxor, just like expected."))
        add(KeyValueEntry("&3Storm Kill", "[BOSS] Goldor: Who dares trespass into my domain?"))
        add(KeyValueEntry("&6Terminals", "The Core entrance is opening!"))
        add(KeyValueEntry("&6Goldor Kill", "[BOSS] Necron: You went further than any human before, congratulations."))
        add(KeyValueEntry("&cNecron Kill", "[BOSS] Necron: All this, for nothing..."))
        add(KeyValueEntry("&4Cleared", "EXTRA STATS"))
    }
}
