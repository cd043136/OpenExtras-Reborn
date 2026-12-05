package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default pet order list. Ported from OpenExtras config.core.EmptyDefaultList433. */
internal class EmptyDefaultList433 : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry(1, 3))
    }
}
