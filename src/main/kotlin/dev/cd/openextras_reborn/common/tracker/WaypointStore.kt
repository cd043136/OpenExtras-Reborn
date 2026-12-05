package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.skyblock.misc.waypoints.WaypointGroup
import java.util.Base64
import java.util.TreeSet

/**
 * The waypoint folders, saved to `Waypoints.txt` as `{"data": [folder, …]}`, and their Base64
 * import and export (the same JSON, Base64-encoded).
 *
 * Ported from OpenExtras common.tracker.WaypointStore.
 */
object WaypointStore : AbstractTracker() {
    override val name = "Waypoints.txt"

    val WAYPOINT_GROUPS: MutableSet<WaypointGroup> = TreeSet()

    // TODO(port): OpenExtras's Swing "Import / Export Waypoints" window (a text box with Import,
    // Import from Clipboard and Export ALL, plus an "Ingame Confirmation" box) is ported with
    // config/gui/waypoints; it calls importWaypoints and exportAllBase64.

    /** Shared folders from a Base64 `{"data": [...]}`; anything that fails is ignored. */
    fun importFromBase64(text: String) {
        try {
            val json = JsonParser.parseString(decodeBase64(text)).asJsonObject
            for (group in json.getAsJsonArray("data")) loadGroup(group.asJsonObject, true)
        } catch (_: Exception) {
        }
    }

    /**
     * Adds a saved or shared folder. A shared ([remote]) folder that already exists is dropped; a
     * saved remote one updates the existing folder's active state; a local folder whose name and
     * location are taken gets "LOCAL: " in front of its name (and is still dropped if that is taken
     * too). Any "esp" key makes the folder see-through.
     */
    fun loadGroup(json: JsonObject, remote: Boolean) {
        val active = json.has("active") && json.get("active").asBoolean
        val group = WaypointGroup(
            json.get("package").asString,
            json.get("location").asString,
            active,
            (json.has("remote") && json.get("remote").asBoolean) || remote,
            json,
        )
        if (json.has("color")) group.withColor(json.get("color").asInt)
        if (json.has("esp")) group.withSeeThrough(true)
        if (remote) {
            WAYPOINT_GROUPS.firstOrNull { it == group }?.let { group.active = it.active }
            WAYPOINT_GROUPS.add(group)
            return
        }
        if (group.remote) {
            if (group !in WAYPOINT_GROUPS) {
                WAYPOINT_GROUPS.add(group)
                return
            }
            WAYPOINT_GROUPS.forEach { if (it == group) it.active = group.active }
            return
        }
        if (group in WAYPOINT_GROUPS) group.name = "LOCAL: " + group.name
        WAYPOINT_GROUPS.add(group)
    }

    /**
     * Imports one folder or a `{"data": [...]}` of folders from Base64, active. Folders whose name
     * and location are taken are skipped, with an error in chat if [confirm] is set. Returns
     * whether anything was read.
     */
    fun importWaypoints(text: String, confirm: Boolean): Boolean {
        try {
            val json = JsonParser.parseString(decodeBase64(text)).asJsonObject
            if (json.has("data")) {
                for (element in json.getAsJsonArray("data")) {
                    val folder = element.asJsonObject
                    if (folder.has("package") && folder.has("location") && folder.has("points")) importFolder(folder, confirm)
                }
                return true
            }
            if (json.has("package") && json.has("location") && json.has("points")) {
                importFolder(json, confirm)
                return true
            }
            ChatUtils.sendError("Error. Data missing necessary fields.")
        } catch (_: JsonSyntaxException) {
            ChatUtils.sendError("Error while trying to parse JSON object.")
        }
        return false
    }

    private fun importFolder(json: JsonObject, confirm: Boolean) {
        val group = WaypointGroup(json.get("package").asString, json.get("location").asString, true, false, json)
        if (json.has("color")) group.withColor(json.get("color").asInt)
        if (json.has("esp") && json.get("esp").asBoolean) group.withSeeThrough(true)
        if (group in WAYPOINT_GROUPS) {
            if (confirm) {
                ChatUtils.sendError(
                    "Unable to import \"" + group.name + "\" for \"" + group.location +
                        "\", as a folder with that name and location already exists!",
                )
            }
            return
        }
        WAYPOINT_GROUPS.add(group)
    }

    /** Every folder that was not shared with you, as Base64 `{"data": [...]}`. */
    fun exportAllBase64(): String {
        val data = JsonArray()
        WAYPOINT_GROUPS.filterNot { it.remote }.forEach { data.add(it.toJson()) }
        val json = JsonObject().apply { add("data", data) }
        return Base64.getEncoder().encodeToString(json.toString().toByteArray(Charsets.UTF_8))
    }

    /** Like commons-codec's decoder, skips anything that is not Base64. */
    private fun decodeBase64(text: String): String = String(Base64.getMimeDecoder().decode(text), Charsets.UTF_8)

    override fun toJson() = JsonObject().apply {
        add("data", JsonArray().apply { WAYPOINT_GROUPS.forEach { add(it.toJson()) } })
    }

    override fun fromJson(json: JsonObject) {
        if (!json.has("data")) return
        for (group in json.getAsJsonArray("data")) loadGroup(group.asJsonObject, false)
    }
}
