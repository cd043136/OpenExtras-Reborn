package dev.cd.openextras_reborn.config.core

/**
 * Values the mod keeps between sessions besides the settings: the Hypixel developer key and the
 * player's taming level and Beastmaster Crest bonus (pet XP multipliers).
 *
 * TODO(port): only the values the service package uses so far. ConfigManager (Phase 2) loads and
 * saves them, and brings the rest (dates, slayer prices, mining waypoints).
 *
 * Ported from OpenExtras config.core.PersistentValues.
 */
object PersistentValues {
    /** The Hypixel API developer key; sent only once [keysLoaded] (the key was checked). */
    var apiKey: String? = ""
    var keysLoaded = false

    var tamingLevel = 0
    var tamingMultiplier = 1.0 + tamingLevel / 100.0
    var crestBonus = 0.0
}
