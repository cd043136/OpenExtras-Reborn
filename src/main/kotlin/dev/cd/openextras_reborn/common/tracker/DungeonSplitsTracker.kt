package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import dev.cd.openextras_reborn.config.core.OerConfig

/**
 * Best dungeon split times for the custom split messages, saved to `SplitTimings.txt`:
 * `splitNames` (the split names they were recorded for), `Best:<split>` (the best time of each
 * split on its own) and `<split>` (the splits of the best whole run). When the configured split
 * names change, every time goes back to 0.
 *
 * Ported from OpenExtras common.tracker.DungeonSplitsTracker.
 */
object DungeonSplitsTracker : AbstractTracker() {
    override val name = "SplitTimings.txt"

    var bestSplits: MutableMap<String, Double> = HashMap()
        private set
    var bestRunSplits: MutableMap<String, Double> = HashMap()
        private set
    private var splitNames: MutableSet<String> = HashSet()
    var bestRunTime = 0.0

    private val configuredSplitNames: Set<String>
        get() = OerConfig.customSplitMessages.mapTo(HashSet()) { it.key }

    private fun resetTimes() {
        bestSplits.clear()
        bestRunSplits.clear()
        for (entry in OerConfig.customSplitMessages) {
            bestSplits[entry.key] = 0.0
            bestRunSplits[entry.key] = 0.0
        }
    }

    override fun toJson(): JsonObject {
        val json = JsonObject()
        val names = configuredSplitNames
        json.add("splitNames", JsonArray().apply { names.forEach(::add) })
        if (splitNames != names) {
            splitNames = names.toMutableSet()
            resetTimes()
        }
        for ((split, time) in bestSplits) json.addProperty("Best:$split", time)
        for ((split, time) in bestRunSplits) json.addProperty(split, time)
        return json
    }

    override fun fromJson(json: JsonObject) {
        bestRunTime = 0.0
        bestSplits = HashMap()
        bestRunSplits = HashMap()
        splitNames = HashSet()
        val savedNames = json.get("splitNames")
        if (savedNames == null || !savedNames.isJsonArray) return
        savedNames.asJsonArray.forEach { splitNames.add(it.asString) }

        val names = configuredSplitNames
        if (splitNames != names) {
            resetTimes()
            return
        }
        for (split in names) {
            json.get(split)?.takeIf { !it.isJsonNull && !it.isJsonArray }?.let {
                bestRunSplits[split] = it.asDouble
                bestRunTime += it.asDouble
            }
            json.get("Best:$split")?.takeIf { !it.isJsonNull && !it.isJsonArray }?.let {
                bestSplits[split] = it.asDouble
            }
        }
        if (bestSplits.isEmpty()) OerConfig.customSplitMessages.forEach { bestSplits[it.key] = 0.0 }
        if (bestRunSplits.isEmpty()) OerConfig.customSplitMessages.forEach { bestRunSplits[it.key] = 0.0 }
    }
}
