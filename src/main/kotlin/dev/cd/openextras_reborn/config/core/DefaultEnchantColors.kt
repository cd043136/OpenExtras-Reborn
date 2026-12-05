package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry

/** Default enchantment colours. Ported from OpenExtras config.core.DefaultEnchantColors. */
internal class DefaultEnchantColors : ArrayList<KeyValueEntry>() {
    init {
        add(KeyValueEntry("\\D+ (VI|6)", "&6"))
        add(KeyValueEntry("\\D+ (VII|7)", "&c"))
    }
}
