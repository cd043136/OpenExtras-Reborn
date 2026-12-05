package dev.cd.openextras_reborn.common.data.waypoint

/** The Crystal Nucleus and its four entrances. Ported from OpenExtras common.data.waypoint.CrystalNucleusWaypoint. */
enum class CrystalNucleusWaypoint(
    override val waypointName: String,
    override val x: Int,
    override val y: Int,
    override val z: Int,
) : Waypoint {
    CRYSTAL_NUCLEUS("Crystal Nucleus", 514, 104, 514),
    NUCLEUS_ENTRY_JUNGLE("Nucleus (Jungle Entry)", 474, 116, 474),
    NUCLEUS_ENTRY_GOBLIN("Nucleus (Goblin Entry)", 475, 116, 552),
    NUCLEUS_ENTRY_PRECURSOR("Nucleus (Precursor Entry)", 550, 115, 550),
    NUCLEUS_ENTRY_MITHRIL("Nucleus (Deposits Entry)", 551, 115, 474),
    ;
}
