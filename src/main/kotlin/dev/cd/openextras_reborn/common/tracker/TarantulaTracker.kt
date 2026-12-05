package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject

/**
 * Arachne-area spider kills and drops, saved to `SpiderLoot.txt`.
 *
 * Ported from OpenExtras common.tracker.TarantulaTracker.
 */
object TarantulaTracker : AbstractTracker() {
    override val name = "SpiderLoot.txt"

    var kills = 0
        private set
    var legendaryPets = 0
        private set
    var epicPets = 0
        private set
    var souls = 0
        private set
    var string = 0
        private set

    fun addKill() {
        kills++
        save()
    }

    /** A Tarantula pet name with a "6" in it counts as legendary, any other as epic. */
    fun onDrop(itemName: String, amount: Int) {
        when {
            "Tarantula" in itemName -> if ("6" in itemName) legendaryPets++ else epicPets++
            "Soul Drop" in itemName -> souls += amount
            "Soul String" in itemName -> string += amount
            else -> return
        }
        save()
    }

    override fun toJson() = JsonObject().apply {
        addProperty("kills", kills)
        addProperty("legPets", legendaryPets)
        addProperty("epicPets", epicPets)
        addProperty("souls", souls)
        addProperty("string", string)
    }

    override fun fromJson(json: JsonObject) {
        kills = getInt(json, "kills")
        legendaryPets = getInt(json, "legPets")
        epicPets = getInt(json, "epicPets")
        souls = getInt(json, "souls")
        string = getInt(json, "string")
    }
}
