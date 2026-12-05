package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default ender chest page names. Ported from OpenExtras config.core.DefaultEchestPageNames. */
internal class DefaultEchestPageNames : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("1", "&bExample"))
        add(KeyValueEntry("2", "&cExample"))
    }
}
