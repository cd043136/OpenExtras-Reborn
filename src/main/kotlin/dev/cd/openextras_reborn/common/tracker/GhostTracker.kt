package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject

/**
 * Dwarven Mines ghost kills and drops, saved to `GhostLoot.txt`. Kills save every fifth kill.
 *
 * Ported from OpenExtras common.tracker.GhostTracker.
 */
object GhostTracker : AbstractTracker() {
    override val name = "GhostLoot.txt"

    var kills = 0
        private set
    var sorrows = 0
        private set
    var voltas = 0
        private set
    var plasmas = 0
        private set
    var bagsOfCash = 0
        private set

    fun addKill() {
        kills++
        if (kills % 5 == 0) save()
    }

    /** [drop]: 0 sorrow, 1 volta, 2 plasma, anything else a bag of cash. */
    fun addDrop(drop: Int) {
        when (drop) {
            0 -> sorrows++
            1 -> voltas++
            2 -> plasmas++
            else -> bagsOfCash++
        }
        save()
    }

    override fun toJson() = JsonObject().apply {
        addProperty("kills", kills)
        addProperty("sorrows", sorrows)
        addProperty("voltas", voltas)
        addProperty("plasmas", plasmas)
        addProperty("bagsOfCash", bagsOfCash)
    }

    override fun fromJson(json: JsonObject) {
        kills = getInt(json, "kills")
        sorrows = getInt(json, "sorrows")
        voltas = getInt(json, "voltas")
        plasmas = getInt(json, "plasmas")
        bagsOfCash = getInt(json, "bagsOfCash")
    }
}
