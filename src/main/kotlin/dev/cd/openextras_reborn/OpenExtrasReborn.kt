package dev.cd.openextras_reborn

import com.google.common.util.concurrent.ThreadFactoryBuilder
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dev.cd.openextras_reborn.command.OeCommands
import dev.cd.openextras_reborn.common.data.KeyBindings
import dev.cd.openextras_reborn.common.render.OeRenderTypes
import dev.cd.openextras_reborn.common.tracker.DragonTracker
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.FabricBridge
import dev.cd.openextras_reborn.command.DamageCalculator
import dev.cd.openextras_reborn.features.ContainerFeatures
import dev.cd.openextras_reborn.features.DevTools
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.MiscFeatures2
import dev.cd.openextras_reborn.features.PetXpTracker
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.features.dungeons.F7BossFeatures
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import dev.cd.openextras_reborn.screens.menus.wardrobe.WardrobeMenuHandler
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.service.NeuPetRepo
import dev.cd.openextras_reborn.skyblock.cosmetics.TechnoPigLayer
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.misc.BingoHelper
import dev.cd.openextras_reborn.skyblock.misc.CakeAndOrbTracker
import dev.cd.openextras_reborn.skyblock.misc.GeneralFeatures
import dev.cd.openextras_reborn.skyblock.misc.ItemCounterTooltip
import dev.cd.openextras_reborn.skyblock.misc.MayorTracker
import dev.cd.openextras_reborn.skyblock.misc.MuseumHelper
import dev.cd.openextras_reborn.skyblock.misc.PartyFeatures
import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter
import dev.cd.openextras_reborn.skyblock.misc.SpookMessageFilter
import dev.cd.openextras_reborn.skyblock.misc.waypoints.WaypointRenderer
import dev.cd.openextras_reborn.skyblock.skills.MinionXpOverlay
import dev.cd.openextras_reborn.skyblock.skills.SkillGainTracker
import dev.cd.openextras_reborn.skyblock.skills.combat.DianaHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.EndFeatures
import dev.cd.openextras_reborn.skyblock.skills.combat.RiftEffigyTimer
import dev.cd.openextras_reborn.skyblock.skills.combat.SlayerDropFeatures
import dev.cd.openextras_reborn.skyblock.skills.combat.SpiderHud
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.BlazeSlayerHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonIsleFeatures
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonMinibossTracker
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.DojoHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.KuudraFeatures
import dev.cd.openextras_reborn.skyblock.skills.experiments.ExperimentationHelper
import dev.cd.openextras_reborn.skyblock.skills.farming.ChocolateFactoryHelper
import dev.cd.openextras_reborn.skyblock.skills.farming.GardenFeatures
import dev.cd.openextras_reborn.skyblock.skills.farming.GlowingMushroomHighlighter
import dev.cd.openextras_reborn.skyblock.skills.fishing.FishingFeatures
import dev.cd.openextras_reborn.skyblock.skills.mining.MiningExtras
import dev.cd.openextras_reborn.skyblock.skills.mining.MiningFeatures
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.model.EntityModel
import net.minecraft.client.renderer.entity.PigRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.PigRenderState
import net.minecraft.world.entity.EntityTypes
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
        ThreadFactoryBuilder().setNameFormat("OpenExtras Reborn").setDaemon(true).build(),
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
        // Screens and the split name widths need the client's font, so they are made once the client
        // has started.
        ClientLifecycleEvents.CLIENT_STARTED.register {
            ConfigManager.openSettingsScreen()
            DungeonScoreCalculator.reloadSplits()
        }
        ClientLifecycleEvents.CLIENT_STOPPING.register { ConfigManager.saveOnShutdown() }
        LivingEntityRenderLayerRegistrationCallback.EVENT.register { entityType, renderer, helper, _ ->
            // PigModel's state type is the generic living one, so Fabric's bound needs the cast.
            @Suppress("UNCHECKED_CAST")
            if (entityType == EntityTypes.PIG && renderer is PigRenderer) {
                helper.register(TechnoPigLayer(renderer) as RenderLayer<PigRenderState, EntityModel<PigRenderState>>)
            }
        }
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
        registerFeatures()
        runAsync {
            HypixelApi.fetchUserLanguage(sessionUuid)
            if (OerConfig.matriarchReminder) HypixelApi.updateMatriarchPearls(sessionUuid)
            HypixelApi.fetchItemsResource()
        }
    }

    /** The features, in OpenExtras's order. */
    private fun registerFeatures() {
        EventBus.register(WaypointFeatures)
        WaypointFeatures.init()
        EventBus.register(MiscFeatures2)
        EventBus.register(MiscFeatures)
        EventBus.register(ContainerFeatures)
        EventBus.register(DamageCalculator)
        DamageCalculator.init()
        if (OerConfig.devMode) DevTools.load()
        PetXpTracker.init()
        EventBus.register(SkillGainTracker)
        EventBus.register(MinionXpOverlay)
        DianaHelper.init()
        EventBus.register(DianaHelper)
        SlayerDropFeatures.init()
        EventBus.register(SlayerDropFeatures)
        MayorTracker.init()
        EventBus.register(MayorTracker)
        MuseumHelper.init()
        EventBus.register(MuseumHelper)
        MiningFeatures.init()
        EventBus.register(MiningFeatures)
        EndFeatures.init()
        EventBus.register(EndFeatures)
        EventBus.register(PartyFeatures)
        BingoHelper.init()
        EventBus.register(BingoHelper)
        DojoHelper.init()
        EventBus.register(DojoHelper)
        EventBus.register(DungeonScoreCalculator)
        SlotHighlighter.init()
        EventBus.register(SlotHighlighter)
        SpiderHud()
        GeneralFeatures.init()
        EventBus.register(GeneralFeatures)
        EventBus.register(SpookMessageFilter)
        EventBus.register(WaypointRenderer)
        BlazeSlayerHelper.init()
        EventBus.register(BlazeSlayerHelper)
        KuudraFeatures.init()
        EventBus.register(KuudraFeatures)
        CrimsonMinibossTracker.init()
        EventBus.register(CrimsonMinibossTracker)
        EventBus.register(ItemCounterTooltip)
        DungeonFeatures.init()
        EventBus.register(DungeonFeatures)
        F7BossFeatures.init()
        EventBus.register(F7BossFeatures)
        FishingFeatures.init()
        EventBus.register(FishingFeatures)
        EventBus.register(ExperimentationHelper)
        MiningExtras.init()
        EventBus.register(MiningExtras)
        CrimsonIsleFeatures.init()
        EventBus.register(CrimsonIsleFeatures)
        GlowingMushroomHighlighter.init()
        EventBus.register(GlowingMushroomHighlighter)
        CakeAndOrbTracker.init()
        EventBus.register(CakeAndOrbTracker)
        RiftEffigyTimer.init()
        EventBus.register(RiftEffigyTimer)
        ChocolateFactoryHelper.init()
        GardenFeatures.init()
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
