package dev.cd.openextras_reborn.common.tracker

import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.OpenExtrasReborn
import java.io.PrintWriter
import java.nio.file.Files
import java.util.Properties

/**
 * End dragon fights: kills by type, eyes placed, damage, drops and drops-since counters, saved as
 * `key=value` lines to `DragLoot.txt` (not one of the JSON data files).
 *
 * Ported from OpenExtras common.tracker.DragonTracker.
 */
object DragonTracker {
    private const val FILE_NAME = "DragLoot.txt"

    /** The last four dragons, newest first. */
    val recentDragons = ArrayList<String>()

    /** Dragons since a Superior, an Aspect of the Dragons and a pet: a number or "Never". */
    val dropsSince = arrayOf("Never", "Never", "Never")

    /** Index 0 counts Superior dragons seen, 1 Aspects of the Dragons, 2 pets. */
    var dragonTypeCounts = IntArray(3)
        private set
    var placementCounts = IntArray(7)
        private set
    var fragmentCounts = IntArray(7)
        private set
    var itemDropCounts = IntArray(4)
        private set
    var petCounts = IntArray(2)
        private set
    var totalDragons = 0
        private set
    var totalDamage = 0L
        private set
    var totalEyes = 0
        private set
    var totalPlacements = 0
        private set

    /** A Superior dragon resets the Superior drops-since counter. Empty names are skipped. */
    fun addRecentDragon(dragon: String) {
        if (dragon == "") return
        if ("Superior" in dragon) resetDropsSince(0)
        if (recentDragons.size >= 4) recentDragons.removeAt(3)
        recentDragons.add(0, dragon)
    }

    /**
     * Adds one to counter [index], starting a "Never" counter at 0; -1 adds one to every counter
     * that is not "Never".
     */
    fun incrementDropsSince(index: Int) {
        if (index != -1) {
            dropsSince[index] = if (dropsSince[index] == "Never") "0" else (dropsSince[index].toInt() + 1).toString()
            return
        }
        for (i in 0 until 3) {
            if (dropsSince[i] != "Never") dropsSince[i] = (dropsSince[i].toInt() + 1).toString()
        }
    }

    fun resetDropsSince(index: Int) {
        dropsSince[index] = "0"
        dragonTypeCounts[index]++
    }

    fun addDragonKill(dragonType: Int) {
        placementCounts[dragonType]++
        totalDragons++
        MiscFeatures.lastDragonDropTime = System.currentTimeMillis()
        saveFile()
    }

    fun addDamage(damage: Long) {
        totalDamage += damage
    }

    fun addEyes(eyes: Int) {
        totalEyes += eyes
    }

    fun addPlacement(placement: Int) {
        totalPlacements += placement
    }

    fun addItemDrop(item: Int) {
        itemDropCounts[item]++
    }

    fun addFragments(dragonType: Int, amount: Int) {
        fragmentCounts[dragonType] += amount
    }

    /** OpenExtras never priced dragon drops, so the estimated profit is always 0. */
    fun calculateProfit(): Long = 0L

    fun saveFile() {
        try {
            val file = OpenExtrasReborn.dataDir.resolve(FILE_NAME)
            Files.createDirectories(file.parent)
            PrintWriter(file.toFile(), "UTF-8").use { out ->
                // "TotalPlace" holds the eyes and "TotalEyes" the placements, as in OpenExtras.
                out.println("TotalDrags=$totalDragons")
                out.println("TotalPlace=$totalEyes")
                out.println("TotalDmg=$totalDamage")
                out.println("TotalRevenue=0")
                out.println("TotalEyes=$totalPlacements")
                out.println("TotalProfit=${calculateProfit()}")
                PLACEMENT_KEYS.forEachIndexed { i, key -> out.println("$key=${placementCounts[i]}") }
                for (i in 0 until 4) out.println("RecentDrags${i + 1}=${recentDragons.getOrElse(i) { "" }}")
                out.println("DragsSinceSup=${dropsSince[0]}")
                out.println("DragsSinceAOTD=${dropsSince[1]}")
                out.println("DragsSincePet=${dropsSince[2]}")
                out.println("AOTDS=${dragonTypeCounts[1]}")
                out.println("Pets=${dragonTypeCounts[2]}")
                ITEM_KEYS.forEachIndexed { i, key -> out.println("$key=${itemDropCounts[i]}") }
                FRAGMENT_KEYS.forEachIndexed { i, key -> out.println("$key=${fragmentCounts[i]}") }
                out.println("LegendaryPet=${petCounts[0]}")
                out.println("EpicPet=${petCounts[1]}")
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Reads the file on top of the current values (a missing file is created). Reading stops at the
     * first missing or broken value. The recent dragons are added again, oldest first.
     */
    fun loadFile() {
        val file = OpenExtrasReborn.dataDir.resolve(FILE_NAME)
        if (!Files.exists(file)) {
            saveFile()
            return
        }
        val properties = Properties()
        try {
            Files.newInputStream(file).use(properties::load)
        } catch (_: Exception) {
        }
        fun value(key: String): String = properties.getProperty(key) ?: throw NoSuchElementException(key)
        try {
            totalDragons = value("TotalDrags").toInt()
            totalEyes = value("TotalPlace").toInt()
            totalDamage = value("TotalDmg").toLong()
            value("TotalRevenue").toLong()
            totalPlacements = value("TotalEyes").toInt()
        } catch (_: Exception) {
            return
        }
        try {
            value("TotalProfit").toLong()
            PLACEMENT_KEYS.forEachIndexed { i, key -> placementCounts[i] = value(key).toInt() }
            for (i in 4 downTo 1) addRecentDragon(value("RecentDrags$i"))
            dropsSince[0] = value("DragsSinceSup")
            dropsSince[1] = value("DragsSinceAOTD")
            dropsSince[2] = value("DragsSincePet")
            dragonTypeCounts[1] = value("AOTDS").toInt()
            dragonTypeCounts[2] = value("Pets").toInt()
            ITEM_KEYS.forEachIndexed { i, key -> itemDropCounts[i] = value(key).toInt() }
            FRAGMENT_KEYS.forEachIndexed { i, key -> fragmentCounts[i] = value(key).toInt() }
            petCounts[0] = value("LegendaryPet").toInt()
            petCounts[1] = value("EpicPet").toInt()
        } catch (_: Exception) {
        }
    }

    /** Clears everything except the recent dragons and saves. */
    fun resetAll() {
        dropsSince.fill("Never")
        dragonTypeCounts = IntArray(3)
        placementCounts = IntArray(7)
        fragmentCounts = IntArray(7)
        itemDropCounts = IntArray(4)
        petCounts = IntArray(2)
        totalDamage = 0L
        totalDragons = 0
        totalEyes = 0
        totalPlacements = 0
        saveFile()
    }

    private val PLACEMENT_KEYS = listOf(
        "SuperiorDrags", "StrongDrags", "UnstableDrags", "WiseDrags", "YoungDrags", "ProtectorDrags", "OldDrags",
    )
    private val ITEM_KEYS = listOf("Helmets", "Chestplates", "Leggings", "Boots")
    private val FRAGMENT_KEYS = listOf(
        "SuperiorFrags", "StrongFrags", "UnstableFrags", "WiseFrags", "YoungFrags", "ProtectorFrags", "OldFrags",
    )
}
