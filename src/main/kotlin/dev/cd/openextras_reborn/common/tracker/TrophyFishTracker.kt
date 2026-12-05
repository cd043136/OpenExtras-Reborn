package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Saves [TrophyFish] to `TrophyFish.txt`: counts (`NAME`: four counts) and caught tiers (`NAME_TIER`: four flags).
 * Missing keys leave the numbers as they are, so a reset keeps them, as in OpenExtras.
 *
 * Ported from OpenExtras common.tracker.TrophyFishTracker.
 */
object TrophyFishTracker : AbstractTracker() {
    override val name = "TrophyFish.txt"

    override fun toJson(): JsonObject {
        val json = JsonObject()
        for (fish in TrophyFish.entries) {
            json.add(fish.name, JsonArray().apply { fish.count.forEach { add(it) } })
            json.add(fish.name + "_TIER", JsonArray().apply { fish.caught.forEach { add(it) } })
        }
        return json
    }

    override fun fromJson(json: JsonObject) {
        for (fish in TrophyFish.entries) {
            if (json.has(fish.name) && json.get(fish.name).isJsonArray) {
                json.getAsJsonArray(fish.name).forEachIndexed { i, count -> fish.count[i] = count.asInt }
            }
            val tierKey = fish.name + "_TIER"
            if (json.has(tierKey) && json.get(tierKey).isJsonArray) {
                json.getAsJsonArray(tierKey).forEachIndexed { i, caught -> fish.caught[i] = caught.asBoolean }
            }
        }
        TrophyFish.sortList()
    }
}
