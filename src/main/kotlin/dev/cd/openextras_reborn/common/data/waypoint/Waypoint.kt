package dev.cd.openextras_reborn.common.data.waypoint

/**
 * A named block position to mark. (OpenExtras called the name `getName`; Kotlin enums already have
 * a `name`.)
 *
 * Ported from OpenExtras common.data.waypoint.Waypoint.
 */
interface Waypoint {
    val waypointName: String
    val x: Int
    val y: Int
    val z: Int
}
