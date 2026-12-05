package dev.cd.openextras_reborn.config.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.tracker.AbstractTracker
import dev.cd.openextras_reborn.common.tracker.DianaTracker
import dev.cd.openextras_reborn.common.tracker.DungeonSplitsTracker
import dev.cd.openextras_reborn.common.tracker.GhostTracker
import dev.cd.openextras_reborn.common.tracker.GiantsTracker
import dev.cd.openextras_reborn.common.tracker.GolemTracker
import dev.cd.openextras_reborn.common.tracker.HoppityTracker
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.tracker.SeaCreatureTracker
import dev.cd.openextras_reborn.common.tracker.TarantulaTracker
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
    private val IO_LOCK = ReentrantLock()

    // TODO(port-link): SlayerTracker (SlayerLoot.txt) between
    // MiningTracker and SeaCreatureTracker, WaypointStore
    // (Waypoints.txt) after DungeonSplitsTracker as
    // common.tracker is ported.
    val dataFiles: List<AbstractTracker> = listOf(
        DianaTracker,
        GiantsTracker,
        MiningTracker,
        SeaCreatureTracker,
        GolemTracker,
        GhostTracker,
        TarantulaTracker,
        DungeonSplitsTracker,
        TrophyFishTracker,
        HoppityTracker,
    )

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

    fun save(tracker: AbstractTracker) = withLock { writeFile(tracker) }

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
