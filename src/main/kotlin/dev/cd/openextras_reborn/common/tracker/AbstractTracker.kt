package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.config.core.DataFileManager
import java.util.Properties

/**
 * A tracker saved as a JSON data file. A session keeps the totals from before it aside
 * ([startSession]) and counts from zero; the file and [totalJson] show both added up, and
 * [endSession] folds them back together. Only keys present in both, with whole-number values,
 * survive the adding up.
 *
 * Ported from OpenExtras common.tracker.AbstractTracker.
 */
abstract class AbstractTracker {
    private var sessionActive = false
    private var savedTotals: JsonObject? = null

    init {
        @Suppress("LeakingThis")
        DataFileManager.FILES_BY_CLASS[javaClass] = this
    }

    abstract fun toJson(): JsonObject

    abstract fun fromJson(json: JsonObject)

    /** The data file's name. */
    abstract val name: String

    open fun reset() {
        fromJson(JsonObject())
        save()
    }

    val totalJson: JsonObject
        get() {
            val json = toJson()
            return if (!sessionActive) json else sumJson(json, savedTotals)
        }

    fun startSession() {
        if (!sessionActive) {
            savedTotals = totalJson
            sessionActive = true
        }
        reset()
    }

    fun endSession() {
        if (!sessionActive) return
        fromJson(totalJson)
        sessionActive = false
    }

    protected fun getLegacyProperty(properties: Properties, key: String): String =
        if (properties.containsKey(key)) properties.getProperty(key) else ""

    protected fun getInt(json: JsonObject, key: String): Int =
        if (json.has(key) && !json.get(key).isJsonNull) json.get(key).asInt else 0

    protected fun getLong(json: JsonObject, key: String): Long =
        if (json.has(key) && !json.get(key).isJsonNull) json.get(key).asLong else -1L

    protected fun getDouble(json: JsonObject, key: String): Double =
        if (json.has(key) && !json.get(key).isJsonNull) json.get(key).asDouble else -1.0

    protected fun save() {
        DataFileManager.saveAll()
    }

    private fun sumJson(json: JsonObject, savedTotals: JsonObject?): JsonObject {
        if (savedTotals == null) return json
        val sum = JsonObject()
        for ((key, value) in json.entrySet()) {
            try {
                sum.addProperty(key, value.asLong + savedTotals.get(key).asLong)
            } catch (_: Exception) {
            }
        }
        return sum
    }
}
