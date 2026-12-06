package dev.cd.openextras_reborn

import com.google.common.util.concurrent.ThreadFactoryBuilder
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dev.cd.openextras_reborn.common.render.OeRenderTypes
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.FabricBridge
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import dev.cd.openextras_reborn.screens.menus.wardrobe.WardrobeMenuHandler
import dev.cd.openextras_reborn.service.NeuPetRepo
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.command.OeCommands
import dev.cd.openextras_reborn.common.data.KeyBindings
import dev.cd.openextras_reborn.common.tracker.DragonTracker
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.service.HypixelApi
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.Logger
import org.slf4j.LoggerFactory

object OpenExtrasReborn : ClientModInitializer {
    const val MOD_ID = "openextras-reborn"

    /** Put in front of the mod's chat messages. Ported from the OpenExtras mod class's chat prefix. */
    const val CHAT_PREFIX = "§3[OE] §a"

    val LOGGER: Logger = LoggerFactory.getLogger("OpenExtras Reborn")

    val GSON: Gson = GsonBuilder().setPrettyPrinting().create()

    /** The settings and data files: `config/openextras-reborn/`. */
    val dataDir: Path by lazy { FabricLoader.getInstance().configDir.resolve(MOD_ID) }

    private val EXECUTOR: Executor = ThreadPoolExecutor(
        4, 4, 60L, TimeUnit.SECONDS, LinkedBlockingQueue(),
        ThreadFactoryBuilder().setNameFormat("OpenExtras Reborn").build(),
    )

    /** Runs [task] on the mod's 4-thread pool (file saving, web requests). */
    fun runAsync(task: Runnable) {
        EXECUTOR.execute(task)
    }

    /** The logged-in account's undashed UUID and its name as Hypixel's lookup gives it. */
    var sessionUuid: String = ""
        private set
    var username: String = ""

    private fun runSafelyNamed(task: Runnable, name: String?) {
        try {
            task.run()
        } catch (e: Exception) {
            LOGGER.info("An exception was caught while initializing configs." + e + (name ?: ""))
        }
    }

    override fun onInitializeClient() {
        ConfigManager.load()
        // Screens need the client's font, so the settings and cosmetics screens are made once the client
        // has started.
        ClientLifecycleEvents.CLIENT_STARTED.register { ConfigManager.openSettingsScreen() }
        // TODO(port-link): the TechnoPig layer (Phase 3).
        runAsync { HypixelApi.validateDeveloperKey(PersistentValues.apiKey) }
        KeyBindings.register()
        Thread(::startSession).start()
        OeSounds.init()
        OeRenderTypes.init()
        FabricBridge.init()
        EventBus.register(LocationTracker)
        EventBus.register(TickDispatcher)
        EventBus.register(ChatDispatcher)
        HudManager.init()
        NeuPetRepo.load()
        OeCommands.init()
        EventBus.register(WardrobeMenuHandler)
        EventBus.register(PetsMenuHandler)
        // TODO(port-link): register the features (OpenExtras registerAll), then
        //  DungeonScoreCalculator.reloadSplits() (Phase 3).
        runAsync {
            HypixelApi.fetchUserLanguage(sessionUuid)
            if (OerConfig.matriarchReminder) HypixelApi.updateMatriarchPearls(sessionUuid)
            HypixelApi.fetchItemsResource()
        }
    }

    /** Looks the player up, makes the profiles folder and loads the data files and prices. */
    private fun startSession() {
        try {
            sessionUuid = HypixelApi.playerUuid
            username = HypixelApi.fetchUsername(sessionUuid)
            Files.createDirectories(dataDir.resolve("profiles"))
            runAsync {
                runSafelyNamed(DragonTracker::loadFile, "Drag Loot Counter")
                runSafelyNamed(DataFileManager::loadAll, "Persistent Values")
                runSafelyNamed(DungeonLootTracker::loadFile, "Dungeon Loot")
                runSafelyNamed(ConfigManager::downloadPriceData, "Auction Data")
            }
        } catch (e: Exception) {
            LOGGER.info("Exception caught during pre-init: " + e.javaClass)
        }
    }
}
