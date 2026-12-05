package dev.cd.openextras_reborn.common.data.waypoint

/** Dwarven Mines areas (names may carry a colour code). Ported from OpenExtras common.data.waypoint.DwarvenMinesLocation. */
enum class DwarvenMinesLocation(
    override val waypointName: String,
    override val x: Int,
    override val y: Int,
    override val z: Int,
) : Waypoint {
    DWARVEN_VILLAGE("Dwarven Village", -37, 199, -122),
    MINERS_GUILD("Miner's Guild", -74, 220, -122),
    FETCHUR("Fetchur", 85, 223, -120),
    PALACE_BRIDGE("Palace Bridge", 129, 186, 8),
    ROYAL_PALACE("Royal Palace", 129, 194, 194),
    PUZZLER("§dPuzzler", 181, 195, 135),
    GRAND_LIBRARY("Grand Library", 183, 195, 181),
    BARRACKS_OF_HEROES("Barracks of Heroes", 93, 195, 181),
    ROYAL_MINES("Royal Mines", 178, 149, 71),
    CLIFFSIDE_VEINS("Cliffside Veins", 93, 146, 38),
    FORGE_BASIN("Forge Basin", 0, 169, -2),
    THE_FORGE("The Forge", 0, 148, -69),
    RAMPARTS_QUARRY("Rampart's Quarry", -106, 147, 2),
    FAR_RESERVE("Far Reserve", -160, 148, 17),
    UPPER_MINES("Upper Mines", -123, 170, -71),
    GOBLIN_BURROWS("Goblin Burrows", -138, 143, 141),
    GREAT_ICE_WALL("Great Ice Wall", 0, 127, 160),
    ARISTOCRAT_PASSAGE("Aristocrat Passage", 129, 150, 137),
    HANGING_COURT("Hanging Court", 91, 186, 129),
    DIVANS_GATEWAY("Divan's Gateway", 0, 127, 87),
    LAVA_SPRINGS("§cLava Springs", 57, 196, -15),
    THE_MIST("§8The Mist", 0, 75, 82),
    ;
}
