package dev.cd.openextras_reborn.common.data

/**
 * Slayer bosses and their display names. OpenExtras named the field `name`, which hid the enum's
 * own; here it is [slayerName].
 *
 * Ported from OpenExtras common.data.SlayerType.
 */
enum class SlayerType(@JvmField var slayerName: String) {
    SVEN("Sven"),
    TARANTULA("Tarantula"),
    REVENANT("Revenant"),
    ENDERMAN("Enderman"),
    BLAZE("Blaze"),
    VAMPIRE("Vampire"),
}
