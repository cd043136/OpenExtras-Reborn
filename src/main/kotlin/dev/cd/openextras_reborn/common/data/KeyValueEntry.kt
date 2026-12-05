package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.data.waypoint.Waypoint
import java.util.Objects

/**
 * A key/value pair with an on/off switch, the entry type of OpenExtras's editable lists.
 * Written as `key@-value` ([serialize]) or `key@-value@:-enabled` ([toString]); [parse] reads both.
 *
 * Ported from OpenExtras common.data.KeyValueEntry.
 */
class KeyValueEntry(
    var key: String,
    var value: String?,
    var isEnabled: Boolean,
) {
    constructor(key: Int, value: Int) : this(key.toString(), value.toString())
    constructor(key: String, value: String?) : this(key, value, true)
    constructor(key: String, enabled: Boolean) : this(key, null, enabled)
    /** `name@-x,y,z`, with `§` written as `&`. */
    constructor(waypoint: Waypoint) :
        this(waypoint.waypointName.replace("§", "&"), "${waypoint.x},${waypoint.y},${waypoint.z}", true)

    fun replaceInBoth(text: String, replacement: String) {
        key = key.replace(text, replacement)
        value = value?.replace(text, replacement)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is KeyValueEntry) return false
        return key == other.key && value == other.value
    }

    override fun hashCode(): Int = Objects.hash(key, value)

    fun serialize(): String = "$key@-$value"

    override fun toString(): String = "$key@-$value@:-$isEnabled"

    companion object {
        fun parse(text: String): KeyValueEntry? {
            if (!text.contains("@-")) return null
            val parts = text.split("@-", limit = 2)
            var value = parts[1]
            var enabled = true
            if (value.contains("@:-")) {
                val rest = value.split("@:-", limit = 2)
                value = rest[0]
                enabled = rest[1].toBoolean()
            }
            return KeyValueEntry(parts[0], value, enabled)
        }
    }
}
