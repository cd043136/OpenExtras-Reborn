package dev.cd.openextras_reborn.skyblock.misc.waypoints

import com.google.common.base.MoreObjects
import com.google.gson.JsonArray
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.core.BlockPos
import java.util.Objects

/**
 * A user waypoint: a block position with an optional name. Saved as `[x,y,z]` or `[x,y,z,"name"]`.
 *
 * Ported from OpenExtras skyblock.misc.waypoints.Waypoint.
 */
class Waypoint(x: Int, y: Int, z: Int, var name: String) : BlockPos(x, y, z) {
    var color = DEFAULT_COLOR
        private set
    var seeThrough = false
        private set

    fun withColor(color: Int) = apply { this.color = color }

    fun withSeeThrough(seeThrough: Boolean) = apply { this.seeThrough = seeThrough }

    val coordsString: String
        get() = "$x $y $z"

    fun toJson() = JsonArray().apply {
        add(x)
        add(y)
        add(z)
        if (name.isNotEmpty()) add(name)
    }

    override fun toString(): String =
        MoreObjects.toStringHelper(this).add("name", name).add("x", x).add("y", y).add("z", z).toString()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass || !super.equals(other)) return false
        other as Waypoint
        return name == other.name && coordsString == other.coordsString
    }

    override fun hashCode(): Int = 31 * super.hashCode() + Objects.hashCode(name)

    companion object {
        private val DEFAULT_COLOR = OerConfig.waypointsColor

        /** "x,y,z" or "x y z"; null if it does not parse. */
        fun parse(coords: String, name: String): Waypoint? = try {
            val parts = if ("," in coords) coords.split(",", limit = 3) else coords.split(" ", limit = 3)
            Waypoint(parts[0].toInt(), parts[1].toInt(), parts[2].toInt(), name)
        } catch (_: Exception) {
            null
        }
    }
}
