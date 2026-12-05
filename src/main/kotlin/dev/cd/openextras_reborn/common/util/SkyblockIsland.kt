package dev.cd.openextras_reborn.common.util

/** SkyBlock islands by their tab-list area name. Ported from OpenExtras common.util.SkyblockIsland. */
enum class SkyblockIsland(@JvmField val locationName: String) : NamedEnum {
    THE_HUB("Hub"),
    DUNGEON_HUB("Dungeon Hub"),
    PRIVATE_ISLAND("Private Island"),
    THE_END("The End"),
    DWARVEN_MINES("Dwarven Mines"),
    CRYSTAL_HOLLOWS("Crystal Hollows"),
    FARMING_ISLANDS("The Farming Islands"),
    THE_PARK("The Park"),
    CRIMSON_ISLE("Crimson Isle"),
    GOLD_MINE("Gold Mine"),
    DEEP_CAVERNS("Deep Caverns"),
    JERRY_ISLAND("Winter Island"),
    SPIDERS_DEN("Spider's Den"),
    GARDEN("Garden"),
    THE_RIFT("The Rift"),
    MINESHAFT("Mineshaft"),
    UNKNOWN(""),
    ;

    override fun getDisplayName(): String = locationName

    companion object {
        @JvmField
        val LOCATION_NAMES: List<String> = entries.map { it.locationName }

        @JvmStatic
        fun fromName(text: String?): SkyblockIsland? = entries.firstOrNull { it.locationName == text }

        @JvmStatic
        fun fromNameFuzzy(text: String): SkyblockIsland? = NamedEnum.findClosestMatch(entries.toTypedArray(), text)
    }
}
