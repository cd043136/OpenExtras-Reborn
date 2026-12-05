package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default command aliases. Ported from OpenExtras config.core.DefaultCustomCommands. */
internal class DefaultCustomCommands : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("rp", "reparty"))
        add(KeyValueEntry("catacombs", "cata"))
        add(KeyValueEntry("pt", "party transfer"))
        // TODO(port): OpenExtras pointed this alias at its old chat command, which it no longer has.
        add(KeyValueEntry("sc", "oechat"))
    }
}
