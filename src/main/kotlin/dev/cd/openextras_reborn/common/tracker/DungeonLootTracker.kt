package dev.cd.openextras_reborn.common.tracker

import dev.cd.openextras_reborn.OpenExtrasReborn
import java.io.PrintWriter
import java.nio.file.Files

/**
 * Dungeon chest loot and costs per floor (`F1`..`F7`, and `F8` for Master Mode), saved to
 * `DungeonLoot.txt` as the map's `toString()` on one line, e.g. `{F1={Boss Kills=3, …}, …}`.
 *
 * Ported from OpenExtras common.tracker.DungeonLootTracker.
 */
object DungeonLootTracker {
    private const val FILE_NAME = "DungeonLoot.txt"

    private const val DEFAULTS = "{" +
        "F1={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F2={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F3={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F4={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F5={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F6={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F7={Boss Kills=0, Coins Spent=0, Time Spent=0}, " +
        "F8={M1 Kills=0, M2 Kills=0, M3 Kills=0, M4 Kills=0, M5 Kills=0, M6 Kills=0, M7 Kills=0, " +
        "First Master Star=0, Second Master Star=0, Third Master Star=0, Fourth Master Star=0, " +
        "Fifth Master Star=0, Master Skull - Tier 1=0, Master Skull - Tier 2=0, Master Skull - Tier 3=0, " +
        "Master Skull - Tier 4=0, Master Skull - Tier 5=0, Rerolls=0, Coins Spent=0, Time Spent=0}" +
        "}"

    /** The saved counts per floor. Floors read from the file keep hash order; display goes by [defaultLoot]. */
    var lootByFloor = HashMap<String, MutableMap<String, Long>>()
        private set

    /** Every floor's entries, in display order, all 0. */
    val defaultLoot = HashMap<String, MutableMap<String, Long>>()

    /** Adds [amount] to [key] on [floor]; unknown floors or keys are ignored. */
    fun addLoot(floor: String, key: String, amount: Int) {
        val loot = lootByFloor[floor] ?: return
        if (!loot.containsKey(key)) return
        loot[key] = loot.getValue(key) + amount
        saveFile()
    }

    /**
     * Sets every count to 0. A file that is empty or has a different number of floors is replaced
     * by the defaults, missing floors and entries are added.
     */
    fun normalize() {
        loadDefaults()
        if (lootByFloor.isNotEmpty() && lootByFloor.size == defaultLoot.size) {
            for (loot in lootByFloor.values) loot.replaceAll { _, _ -> 0L }
        } else {
            lootByFloor = HashMap(defaultLoot.mapValues { LinkedHashMap(it.value) })
            saveFile()
        }
        mergeDefaults()
    }

    fun saveFile() {
        try {
            PrintWriter(OpenExtrasReborn.dataDir.resolve(FILE_NAME).toFile(), "UTF-8").use { it.println(lootByFloor) }
        } catch (_: Exception) {
        }
    }

    /**
     * Reads the file on top of the current counts. A missing file is created; an empty or unreadable
     * one, or a count past the int range, resets every count to 0 ([normalize]).
     */
    fun loadFile() {
        try {
            val file = OpenExtrasReborn.dataDir.resolve(FILE_NAME)
            if (!Files.exists(file)) {
                Files.createDirectories(file.parent)
                Files.createFile(file)
            }
            val line = Files.newBufferedReader(file).use { it.readLine() }
            if (line == null) {
                normalize()
            } else {
                for ((floor, loot) in parse(line.substring(1, line.length - 1), ::HashMap)) lootByFloor[floor] = loot
            }
        } catch (_: Exception) {
            normalize()
        }
        mergeDefaults()
    }

    private fun loadDefaults() {
        defaultLoot.clear()
        defaultLoot.putAll(parse(DEFAULTS.substring(1, DEFAULTS.length - 1), ::LinkedHashMap))
    }

    /** Adds missing floors and entries (at 0) from the defaults, then saves. */
    private fun mergeDefaults() {
        loadDefaults()
        for ((floor, defaults) in defaultLoot) {
            val loot = lootByFloor[floor]
            if (loot == null) {
                lootByFloor[floor.trim()] = defaults
                continue
            }
            for (key in defaults.keys) loot.putIfAbsent(key, 0L)
        }
        saveFile()
    }

    /** Parses `F1={a=1, b=2}, F2={…}` (outer braces already removed). Counts must fit an int. */
    private fun parse(text: String, newMap: () -> MutableMap<String, Long>): List<Pair<String, MutableMap<String, Long>>> =
        text.split(FLOOR_SEPARATOR).map { part ->
            val (floor, entries) = part.split("=", limit = 2)
            val loot = newMap()
            for (entry in entries.replace(BRACES, "").split(",")) {
                val (key, value) = entry.split("=", limit = 2)
                loot[key.trim()] = value.toInt().toLong()
            }
            floor.trim() to loot
        }

    private val FLOOR_SEPARATOR = Regex("},.")
    private val BRACES = Regex("[{}]")
}
