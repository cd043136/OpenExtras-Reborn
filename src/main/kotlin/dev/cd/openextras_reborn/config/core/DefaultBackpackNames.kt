package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default backpack names. Ported from OpenExtras config.core.DefaultBackpackNames. */
internal class DefaultBackpackNames : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("1", "&bBackpack One"))
        add(KeyValueEntry("2", "&cExample Name"))
    }
}
