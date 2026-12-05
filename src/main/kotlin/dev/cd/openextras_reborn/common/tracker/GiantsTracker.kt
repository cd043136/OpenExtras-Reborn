package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.util.ItemCountChange

/**
 * Dungeon giant kills and their drops, plus blood-room time per run, saved to `FragLoot.txt`.
 * Values are written as strings.
 *
 * Ported from OpenExtras common.tracker.GiantsTracker.
 */
object GiantsTracker : AbstractTracker() {
    override val name = "FragLoot.txt"

    var necronGiants = 0
        private set
    var goldorGiants = 0
        private set
    var stormGiants = 0
        private set
    var maxorGiants = 0
        private set
    var diamantesHandles = 0
        private set
    var lasrEyes = 0
        private set
    var lassoes = 0
        private set
    var jollyPinkRocks = 0
        private set
    var timeSpent = 0
        private set
    var runs = 0
        private set

    /** [giant]: 0 Necron's, 1 Storm's, 2 Maxor's, 3 Goldor's. */
    fun addGiantKill(giant: Int) {
        when (giant) {
            0 -> necronGiants++
            1 -> stormGiants++
            2 -> maxorGiants++
            3 -> goldorGiants++
        }
        save()
    }

    fun onDrop(change: ItemCountChange) {
        val itemName = change.itemName
        when {
            "Jolly Pink Rock" in itemName -> jollyPinkRocks++
            "Diamante's Handle" in itemName -> diamantesHandles++
            "L.A.S.R" in itemName -> lasrEyes++
            "Lasso" in itemName -> lassoes++
            else -> return
        }
        save()
    }

    fun addRun(bloodOpenSeconds: Int) {
        timeSpent += bloodOpenSeconds
        runs++
    }

    override fun toJson() = JsonObject().apply {
        addProperty("necronGiants", necronGiants.toString())
        addProperty("stormGiants", stormGiants.toString())
        addProperty("maxorGiants", maxorGiants.toString())
        addProperty("goldorGiants", goldorGiants.toString())
        addProperty("diamante", diamantesHandles.toString())
        addProperty("lasrs", lasrEyes.toString())
        addProperty("lassoes", lassoes.toString())
        addProperty("rocks", jollyPinkRocks.toString())
        addProperty("timeSpent", timeSpent.toString())
        addProperty("runs", runs.toString())
    }

    override fun fromJson(json: JsonObject) {
        necronGiants = getInt(json, "necronGiants")
        stormGiants = getInt(json, "stormGiants")
        maxorGiants = getInt(json, "maxorGiants")
        goldorGiants = getInt(json, "goldorGiants")
        // OpenExtras saves this as "diamante" but loads "diamantes", so the count starts at 0 each
        // launch; kept as it is.
        diamantesHandles = getInt(json, "diamantes")
        lasrEyes = getInt(json, "lasrs")
        lassoes = getInt(json, "lassoes")
        jollyPinkRocks = getInt(json, "rocks")
        timeSpent = getInt(json, "timeSpent")
        runs = getInt(json, "runs")
    }
}
