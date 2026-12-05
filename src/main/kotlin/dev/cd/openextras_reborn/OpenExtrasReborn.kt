package dev.cd.openextras_reborn

import com.google.common.util.concurrent.ThreadFactoryBuilder
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dev.cd.openextras_reborn.common.render.OeRenderTypes
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.FabricBridge
import dev.cd.openextras_reborn.service.NeuPetRepo
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import java.nio.file.Path
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import net.fabricmc.api.ClientModInitializer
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

    override fun onInitializeClient() {
        OeSounds.init()
        OeRenderTypes.init()
        FabricBridge.init()
        EventBus.register(LocationTracker)
        EventBus.register(TickDispatcher)
        EventBus.register(ChatDispatcher)
        HudManager.init()
        NeuPetRepo.load()
    }
}
