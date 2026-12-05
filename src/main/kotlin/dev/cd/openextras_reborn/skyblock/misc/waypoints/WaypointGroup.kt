package dev.cd.openextras_reborn.skyblock.misc.waypoints

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import dev.cd.openextras_reborn.config.core.OerConfig
import java.util.Objects

/**
 * A waypoint folder: a named list of [Waypoint]s for one location. Two groups are the same folder
 * when name and location match. Folders sort by most waypoints first, then by creation order.
 *
 * Ported from OpenExtras skyblock.misc.waypoints.WaypointGroup.
 */
class WaypointGroup(
    var name: String,
    var location: String,
    val points: MutableList<Waypoint>,
    var active: Boolean,
    val remote: Boolean = false,
) : Comparable<WaypointGroup> {
    val index = nextIndex++
    var color = OerConfig.waypointsColor
        private set
    var seeThrough = false
        private set

    /** Reads the points of a saved or imported folder: `[x,y,z]` or `[x,y,z,"name"]` each. */
    constructor(name: String, location: String, active: Boolean, remote: Boolean, json: JsonObject) : this(
        name,
        location,
        json.getAsJsonArray("points").mapTo(ArrayList()) {
            val point = it.asJsonArray
            Waypoint(point[0].asInt, point[1].asInt, point[2].asInt, if (point.size() == 4) point[3].asString else "")
        },
        active,
        remote,
    )

    constructor(name: String, location: String, points: MutableList<Waypoint>, active: Boolean, color: Int, seeThrough: Boolean) :
        this(name, location, points, active) {
        this.color = color
        this.seeThrough = seeThrough
    }

    fun withColor(color: Int) = apply { this.color = color }

    fun withSeeThrough(seeThrough: Boolean) = apply { this.seeThrough = seeThrough }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        other as WaypointGroup
        return name == other.name && location == other.location
    }

    override fun hashCode(): Int = Objects.hash(name, location)

    override fun compareTo(other: WaypointGroup): Int = when {
        this == other -> 0
        points.size != other.points.size -> other.points.size - points.size
        else -> index - other.index
    }

    val pointLines: List<String>
        get() = toPointLines(points)

    fun toJson() = JsonObject().apply {
        addProperty("package", name)
        addProperty("location", location)
        addProperty("color", color)
        if (active) addProperty("active", true)
        if (remote) addProperty("remote", true)
        if (seeThrough) addProperty("esp", true)
        add("points", JsonArray().apply { points.forEach { add(it.toJson()) } })
    }

    override fun toString(): String =
        "WaypointPackage{packageName='$name', locationName='$location', remote=$remote, waypointLocations=$points, uid=$index}"

    companion object {
        private var nextIndex = 0

        /** "§6name §a: §bx y z", or "§bx y z" for unnamed points. */
        fun toPointLines(waypoints: List<Waypoint>): List<String> = waypoints.map {
            if (it.name.isNotEmpty()) "§6" + it.name + " §a: §b" + it.coordsString else "§b" + it.coordsString
        }
    }
}
