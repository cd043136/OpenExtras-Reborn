package dev.cd.openextras_reborn.config.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.tracker.AbstractTracker
import dev.cd.openextras_reborn.common.tracker.TrophyFishTracker
import java.io.PrintWriter
import java.nio.file.Files
import java.util.concurrent.locks.ReentrantLock

/**
 * The trackers' data files in `config/openextras-reborn/`: loads them at start, saves them on the
 * mod's thread pool (skipped while another save is running) and starts or ends their sessions.
 *
 * Not ported: OpenExtras's first-start move of files from its oldest versions, and its unused
 * enum-counter files.
 *
 * Ported from OpenExtras config.core.DataFileManager.
 */
object DataFileManager {
    val FILES_BY_CLASS: MutableMap<Class<*>, AbstractTracker> = HashMap()
    private val IO_LOCK = ReentrantLock()

    val trophyFish = TrophyFishTracker("TrophyFish.txt")

    // TODO(port-link): the other trackers (MythosLoot, FragLoot, MiningLoot, SlayerLoot, FishingLoot,
    // GolemLoot, GhostLoot, SpiderLoot, SplitTimings, Waypoints before TrophyFish; ChocolateFactory
    // after it) join this list, in that order, as common.tracker is ported.
    val dataFiles: List<AbstractTracker> = listOf(trophyFish)

    fun loadAll() {
        dataFiles.forEach(::loadFile)
        saveAll()
    }

    fun saveAll() = withLock { dataFiles.forEach(::writeFile) }

    fun startSessions() = withLock {
        dataFiles.forEach { it.startSession() }
        dataFiles.forEach(::writeFile)
    }

    fun stopSessions() = withLock {
        dataFiles.forEach { it.endSession() }
        dataFiles.forEach(::writeFile)
    }

    fun save(type: Class<*>) {
        val tracker = FILES_BY_CLASS[type] ?: return
        withLock { writeFile(tracker) }
    }

    private fun withLock(task: () -> Unit) = OpenExtrasReborn.runAsync {
        if (IO_LOCK.tryLock()) {
            try {
                task()
            } finally {
                IO_LOCK.unlock()
            }
        }
    }

    private fun loadFile(tracker: AbstractTracker) {
        try {
            val file = OpenExtrasReborn.dataDir.resolve(tracker.name)
            if (!Files.exists(file)) {
                Files.createDirectories(file.parent)
                Files.createFile(file)
                tracker.fromJson(JsonObject())
                return
            }
            val text = Files.readAllLines(file).joinToString("") { it.trim() }
            tracker.fromJson(JsonParser.parseString(text).asJsonObject)
        } catch (_: Exception) {
            OpenExtrasReborn.LOGGER.info("Error caught in: " + tracker.name)
            tracker.fromJson(JsonObject())
        }
    }

    private fun writeFile(tracker: AbstractTracker) {
        try {
            val file = OpenExtrasReborn.dataDir.resolve(tracker.name)
            Files.createDirectories(file.parent)
            PrintWriter(file.toFile(), "UTF-8").use { it.println(OpenExtrasReborn.GSON.toJson(tracker.totalJson)) }
        } catch (_: Exception) {
        }
    }
}
