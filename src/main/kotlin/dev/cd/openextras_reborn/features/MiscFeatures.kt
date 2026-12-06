package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.CompactToolCounter
import dev.cd.openextras_reborn.common.data.CropType
import dev.cd.openextras_reborn.common.data.FarmingToolCounter
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.SellMessageParser
import dev.cd.openextras_reborn.common.data.SkillXpTracker
import dev.cd.openextras_reborn.common.data.waypoint.TreasureHunterLocation
import dev.cd.openextras_reborn.common.tracker.DianaTracker
import dev.cd.openextras_reborn.common.tracker.DragonTracker
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.tracker.GhostTracker
import dev.cd.openextras_reborn.common.tracker.GiantsTracker
import dev.cd.openextras_reborn.common.tracker.GolemTracker
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.tracker.SlayerTracker
import dev.cd.openextras_reborn.common.tracker.TarantulaTracker
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.InventoryChangeTracker
import dev.cd.openextras_reborn.common.util.ItemValueUtils
import dev.cd.openextras_reborn.common.util.LegacyItems
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.formattedText
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.common.util.unformattedText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import dev.cd.openextras_reborn.event.game.AttackEntityEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.GuiOpenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.event.game.LivingDeathEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.features.dungeons.DungeonLootHud
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.service.CustomNameData
import dev.cd.openextras_reborn.service.MiningData
import dev.cd.openextras_reborn.service.PartyLookup
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.misc.CenturyCakeBuff
import dev.cd.openextras_reborn.skyblock.skills.combat.SlayerDropFeatures
import dev.cd.openextras_reborn.skyblock.skills.mining.MiningExtras
import java.awt.Color
import java.io.ByteArrayInputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import kotlin.math.abs
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.player.RemotePlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Giant
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

/**
 * The catch-all features: the sell value, item quality and enchant colours in tooltips, the tick
 * work (Compact counters, the Dark Auction and Sky Mall warnings, giant kills, Forge timers, the
 * Star Cult timer, picking the slayer and fishing counters, boss soon and inactive quest
 * warnings, the dungeon floor, the tab list's area and commissions, and loot from dragons,
 * slayers, golems and Arachne), the chat work (pets, the Puzzler, goblins, party checks, the
 * Treasure Hunter, drill fuel, dragon and loot messages), the Builder's Wand preview, zealot
 * kills, and keeping the state the rest of the mod reads.
 *
 * Ported from OpenExtras features.MiscFeatures.
 */
object MiscFeatures {
    val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

    private val PARTY_INVITE_PATTERN = Pattern.compile("§r§7(?<name>\\w+) §r§ehas invited you to join their party!")
    private val PARTY_INVITE_EXPIRED_PATTERN = Pattern.compile("The party invite from (?<name>\\w+) has expired.")
    private val PET_LEVEL_PATTERN = Pattern.compile("§[0-9a-f]\\[Lvl (?<level>\\d+)] §(?<tierColor>[a-f0-9])(?<petName>(\\w|\\s)+)")
    private val CATACOMBS_REQ_PATTERN = Pattern.compile("CATACOMBS:(?<req>\\d+)")
    private val PARTY_FINDER_JOIN_PATTERN = Pattern.compile("Party Finder > (?<player>\\w+) joined the dungeon group!")
    private const val DIVIDER = "-----------------------------"

    /** Dragon types and their index in [DragonTracker]'s counts. */
    private val DRAGON_TYPES = linkedMapOf("Superior" to 0, "Strong" to 1, "Unstable" to 2, "Wise" to 3, "Young" to 4, "Protector" to 5, "Old" to 6)

    /** Golem drops (in item names) and their index in [GolemTracker.addDrop]. */
    private val GOLEM_DROPS = linkedMapOf("Endstone Rose" to 0, "Enchanted End Stone" to 1, "5Golem" to 2, "6Golem" to 3, "Tier Boost Core" to 4, "Crystal Fragment" to 5)

    /** Auction house buttons that never get a sell value. */
    private val AUCTION_MENU_ITEMS = arrayOf(
        "6Weapons", "bArmor", "2Accessories", "cConsumables", "eBlocks", "dTools & Misc", "aSearch", "aGo Back",
        "aSort", "aItem Tier", "aBIN Filter", "aNext Page", "aPrevious Page", "6Auctions Browser", "aView Bids",
        "aCreate Auction", "aClose", "aAuction Stats", "aGo Back", "cCreate Auctions", "eClick an item in your inventory!",
        "fStarting bid:", "fDuration:", "aSwitch to",
    )

    /** Seconds a slayer, golem or Arachne kill's drops are counted after it. */
    private const val DROP_WINDOW_SECONDS = 5

    @JvmField var inDungeon = false

    /** "F1" to "F7", "M1" to "M7", "E" (entrance), or "" outside dungeons. */
    @JvmField var currentFloor = ""
    @JvmField var dungeonStats = IntArray(8)

    @JvmField var lastWolfToothDropTime = -1L
    @JvmField var lastRevenantFleshDropTime = -1L
    @JvmField var lastTarantulaWebDropTime = -1L
    @JvmField var lastSlayerDropTime = -1L
    @JvmField var lastDragonDropTime = -1L
    @JvmField var endstoneProtectorDownTime = -1L
    @JvmField var slayerQuestStartTime = -1L
    @JvmField var summoningEyePlacedTime = -1L
    private var arachneDownTime = -1L
    private var lastPlayerListWarningTime = -1L

    /** When the lowest BIN prices last downloaded; joining a world or a dungeon refreshes them after a while. */
    @JvmField var lastPriceDownloadTime = 0L

    /** Lowest BIN and bazaar prices by Skyblock id, once loaded. */
    @JvmField var itemPrices: MutableMap<String, Double>? = null

    /** UUIDs of the player's items on the auction house, for marking duplicates. */
    @JvmField var auctionItemUuids: MutableSet<String>? = null

    /** Endermen the player hit near a zealot tag, counted as zealot kills when they die. */
    @JvmField val attackedEntities: MutableSet<net.minecraft.world.entity.Entity> = HashSet()

    /** Blocks the Block Zapper removed (cleared on joining a world). */
    @JvmField val changedBlocks: MutableSet<BlockPos> = HashSet()
    private var lastBlockChangeClearTime = 0L

    /** Where the treasure hunter's clue points, until the treasure is found. */
    @JvmField var treasureLocation: TreasureHunterLocation? = null

    @JvmField var giantKillPending = false

    /** Zealots killed, for the Golem Loot display. */
    @JvmField var zealotKills = 0

    /** Whether the slayer boss has spawned (cleared when it is slain); Show Only For Own Boss then marks a fresh boss nearby. */
    @JvmField var enderEyeWarningShown = false

    /** The tab list's commission lines, for the Mining Utilities display. */
    @JvmField var commissionLines: List<String> = ArrayList()

    /** Time to the next Star Cult ("§aActive!" while one is on), or "". */
    @JvmField var starCultTimerText = ""

    /** Time until the Puzzler can be done again, or "". */
    @JvmField var puzzlerTimerText = ""

    /** The held drill's fuel, or "". */
    @JvmField var fuelDisplayText = ""

    @JvmField var partyCheckRequested = false
    @JvmField var partyCheckRunning = false
    @JvmField var awaitingPartyList = false
    @JvmField var partyListText: String? = null
    private var capturingPartyList = false
    private var partyListBuffer = ""

    /** The Maddox batphone's menu command from chat, and when it came (for the chat-click shortcut). */
    @JvmField var maddoxCommand = ""
    @JvmField var maddoxMessageTime = 0L

    /** When the chat was last opened (calling Maddox right after is blocked). */
    @JvmField var lastChatOpenTime = -1L

    private var tickCount = 0
    private val minuteFormat = SimpleDateFormat("m", Locale.US)
    private val secondFormat = SimpleDateFormat("s", Locale.US)

    /** Set on the first slow tick in a world; chat and tooltips are handled from then on. */
    private var ready = false
    private var dragonFightStarted = false
    private var slayerBossSoonWarned = false
    private var forgeTimersRead = false
    private var rewardChestOpen = false
    private var slayerQuestComplete = false
    private var lastDianaMobDeathTime = 0L
    private var puzzlerTargetBlock: BlockPos? = null
    private val hiddenInviteNames = HashSet<String>()

    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.muteRatPet) return
        // 1.8.9's mob.bat.idle at the rat's pitch.
        if (event.soundName == "entity.bat.ambient" && event.sound.pitch == 1.1904762f) event.isCanceled = true
    }

    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!OerConfig.showBlockZapperDestroyedBlocks) return
        val held = Minecraft.getInstance().player?.mainHandItem ?: return
        if (held.isEmpty || Utils.getSkyblockId(held) != "BLOCK_ZAPPER") return
        if (System.currentTimeMillis() - lastBlockChangeClearTime < 400L) {
            if (event.newState.isAir) changedBlocks.add(event.pos)
        } else if (event.oldState.isAir) {
            changedBlocks.remove(event.pos)
        }
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START) return
        val mc = Minecraft.getInstance()
        val player = mc.player
        val now = System.currentTimeMillis()
        val sinceWorldJoin = abs(now - MiscFeatures2.lastWorldJoinTime)
        if (sinceWorldJoin < 3000L) {
            lastDragonDropTime = 0L
            endstoneProtectorDownTime = 0L
            lastTarantulaWebDropTime = 0L
            lastRevenantFleshDropTime = 0L
            lastWolfToothDropTime = 0L
        }
        if (player != null && tickCount % 2 == 0) {
            if (OerConfig.showCompactFeatures) updateCompactCounter(player.mainHandItem)
            if (OerConfig.lockMovementKeys && inDungeon && mc.options.keyUp.isDown &&
                mc.level!!.getBlockState(BlockPos.containing(player.x, player.y, player.z).below()).`is`(Blocks.ICE)
            ) {
                mc.options.keyUp.isDown = false
            }
            if (sinceWorldJoin > 500L) ScoreboardUtils.updateScoreboard()
        }
        if (tickCount % 10 == 0 && sinceWorldJoin > 3000L && player != null) slowTick(mc)
        if (player != null && partyCheckRequested && partyListText != null && !partyCheckRunning) {
            partyCheckRunning = true
            Thread(::processPartyList).start()
        }
        tickCount++
    }

    private fun updateCompactCounter(held: ItemStack) {
        if (held.isEmpty) return
        val uuid = Utils.getItemUuid(held)
        val counter = MiningData.toolCounters[uuid]
        if (counter != null) {
            counter.update(held)
            return
        }
        val newCounter = CompactToolCounter(held)
        if (newCounter.hasCompact) MiningData.toolCounters[uuid] = newCounter
    }

    /** Every 10 ticks, from 3 seconds after joining a world. */
    private fun slowTick(mc: Minecraft) {
        val player = mc.player!!
        val now = System.currentTimeMillis()
        if (OerConfig.puzzlerTimer) puzzlerTimerText = formatCooldown(PersistentValues.lastPuzzler, 86400L)
        if (OerConfig.showFarmingCounter &&
            (LocationTracker.currentIsland == SkyblockIsland.PRIVATE_ISLAND || LocationTracker.currentIsland == SkyblockIsland.GARDEN) &&
            !player.mainHandItem.isEmpty
        ) {
            val id = Utils.getSkyblockId(player.mainHandItem)
            if (id != "" && CropType.entries.any { id.contains(it.name) }) CachedData.farmingCounter = FarmingToolCounter(player.mainHandItem)
        }
        ready = true
        if (OerConfig.darkAuctionWarning || OerConfig.showSkyMallWarning) {
            val date = Date(now)
            val minute = minuteFormat.format(date)
            val second = secondFormat.format(date)
            if (OerConfig.darkAuctionWarning && minute == "53" && second == "0") HudManager.showWarningTitle("Dark Auction", 5)
            if (OerConfig.showSkyMallWarning && (minute == "15" || minute == "35" || minute == "55") && second == "0") {
                HudManager.showWarningTitle("Sky Mall!", 2)
            }
        }
        if (inDungeon && (currentFloor == "F7" || currentFloor == "M7") && !giantKillPending) checkGiantKill(mc)
        if (OerConfig.showSlayerCounter) {
            when (OerConfig.editSlayerCounter) {
                0 -> SlayerTracker.displayedSlayer = "rev"
                1 -> SlayerTracker.displayedSlayer = "tar"
                2 -> SlayerTracker.displayedSlayer = "sven"
                3 -> SlayerTracker.displayedSlayer = "ender"
                4 -> SlayerTracker.displayedSlayer = "blaze"
            }
        }
        if (OerConfig.showCommissionsTracker && WaypointFeatures.inMiningArea) updateCommissions()
        if (OerConfig.showForgeTimer && !forgeTimersRead) readForgeTimers(mc)
        if (OerConfig.showStarCultTimer) updateStarCultTimer(now)
        if (OerConfig.autoSelectSlayer) autoSelectSlayer()
        if (OerConfig.showSkillTrackers) {
            try {
                SkillXpTracker.skillProgressList.forEach(SkillXpTracker::tick)
            } catch (_: ConcurrentModificationException) {
            }
        }
        if (OerConfig.autoSelectCounter) autoSelectFishingCounter(player.mainHandItem)
        if (now - lastDragonDropTime > 1200000L && now - lastDragonDropTime < 10000000L) dragonFightStarted = false
        InventoryChangeTracker.updateInventory(player.inventory.nonEquipmentItems)
        var inDragonNest = false
        for (line in ScoreboardUtils.scoreboardLines) {
            readScoreboardLine(line, player.experienceLevel)
            if (line.contains("Dragon") && line.contains("Nest")) inDragonNest = true
        }
        if (OerConfig.inactiveQuestWarning && HudManager.title != "§cInactive Quest" &&
            abs(now - slayerQuestStartTime) < 4000L && !OerConfig.activeSlayer
        ) {
            HudManager.showWarningTitle("Inactive Quest", 5)
        }
        if (CachedData.streamHideEnabled && !inDungeon) hideServerInScoreboard(mc)
        updateLocationFromTabList()
        if (OerConfig.showEventsDisplay) MiningData.currentCommission.update()
        if (now - lastDianaMobDeathTime < 1000L) {
            for (change in InventoryChangeTracker.changes.values()) {
                if (change.amount > 0) DianaTracker.onItemGained(change)
            }
            InventoryChangeTracker.clearChanges()
        }
        countDrops(now, inDragonNest)
    }

    /** The F7/M7 boss room's giant: which one it is from its armour, counted once a dungeon. */
    private fun checkGiantKill(mc: Minecraft) {
        val giant = mc.level!!.entitiesForRendering().firstOrNull { it is Giant } as Giant? ?: return
        val helmet = giant.getItemBySlot(EquipmentSlot.HEAD)
        if (helmet.isEmpty) return
        val boots = giant.getItemBySlot(EquipmentSlot.FEET)
        if (boots.isEmpty) {
            GiantsTracker.addGiantKill(2)
            giantKillPending = true
            return
        }
        when {
            boots.`is`(Items.DIAMOND_BOOTS) -> {
                GiantsTracker.addGiantKill(0)
                giantKillPending = true
            }
            boots.`is`(Items.LEATHER_BOOTS) -> {
                val color = helmet.get(DataComponents.DYED_COLOR) ?: return
                GiantsTracker.addGiantKill(if (color.rgb() == 16716947) 3 else 1)
                giantKillPending = true
            }
        }
    }

    /** The Forge's slots 11 to 15 with their "Time Remaining", once per opened Forge menu. */
    private fun readForgeTimers(mc: Minecraft) {
        val screen = mc.gui.screen() ?: return
        val menu = mc.player?.containerMenu as? ChestMenu ?: return
        if (!WaypointFeatures.inMiningArea || !screen.title.string.contains("Forge")) return
        if (menu.slots.size <= 49 || !menu.getSlot(49).item.`is`(Items.BARRIER)) return
        forgeTimersRead = true
        MiningData.timers.clear()
        for (slot in 11 until 16) {
            val stack = menu.getSlot(slot).item
            if (stack.isEmpty) continue
            val name = stack.hoverName.legacyText
            if (name.contains("Slot #")) continue
            for (loreLine in Utils.getLore(stack)) {
                if (!loreLine.contains("Time Remaining:")) continue
                var time = Utils.stripFormatting(loreLine).split(":")[1].trim().replace(" ", "")
                try {
                    var days = "0"
                    if (time.contains("d")) time.split("d", limit = 2).let { days = it[0]; time = it[1] }
                    var hours = "0"
                    if (time.contains("h")) time.split("h", limit = 2).let { hours = it[0]; time = it[1] }
                    var minutes = "0"
                    if (time.contains("m")) time.split("m", limit = 2).let { minutes = it[0]; time = it[1] }
                    var seconds = "0"
                    if (time.contains("s")) seconds = time.replace("s", "")
                    val total = days.toInt() * 86400 + hours.toInt() * 3600 + minutes.toInt() * 60 + seconds.toInt()
                    MiningData.timers[System.currentTimeMillis() + total * 1000L] = name
                } catch (_: NumberFormatException) {
                }
            }
        }
        ConfigManager.save()
    }

    /** The Star Cult: every 2h20m from a known start, for the first 5 minutes of each period but the last. */
    private fun updateStarCultTimer(now: Long) {
        val sinceCycle = ((now - 1610717701000L) % 37200000L).toInt()
        val period = sinceCycle / 8400000.0
        val index = period.toInt()
        starCultTimerText = when {
            index >= 4 -> Utils.formatNumber(((index + 1) * 8400000 - sinceCycle + 3600000) / 1000)
            index > 0 && period - index < 0.0357 -> "§aActive!"
            else -> Utils.formatNumber(((index + 1) * 8400000 - sinceCycle) / 1000)
        }
    }

    private fun autoSelectSlayer() {
        val sub = LocationTracker.subLocation
        fun select(slayer: String, counter: Int) {
            if (SlayerTracker.displayedSlayer.contains(slayer)) return
            SlayerTracker.displayedSlayer = slayer
            OerConfig.showSlayerCounter = true
            OerConfig.editSlayerCounter = counter
            ConfigManager.save()
        }
        when {
            sub.contains("Coal Mine") -> select("rev", 0)
            sub.contains("Ruins") || sub.contains("Howling Cave") -> select("sven", 2)
            sub.contains("Spider's Den") -> select("tar", 1)
            LocationTracker.areaName.contains("End") -> select("ender", 3)
            !sub.contains("None") && SlayerTracker.displayedSlayer != "" -> {
                SlayerTracker.displayedSlayer = ""
                OerConfig.showSlayerCounter = false
                OerConfig.editSlayerCounter = 1
                ConfigManager.save()
            }
        }
    }

    /** Holding a rod turns on the fishing counters, and the winter ones on Jerry's Workshop (off elsewhere). */
    private fun autoSelectFishingCounter(held: ItemStack) {
        if (held.isEmpty || !held.`is`(Items.FISHING_ROD)) return
        val sub = LocationTracker.subLocation
        if (sub != "Your Island" && !OerConfig.showFishingCounter) {
            OerConfig.showFishingCounter = true
            OerConfig.showGeneralCounter = true
            OerConfig.showGeneralStats = true
            ConfigManager.save()
        }
        val onJerry = sub == "Jerry's Workshop" || sub == "Jerry Pond"
        if (onJerry) {
            if (!OerConfig.toggleWinterCounter) {
                OerConfig.toggleWinterCounter = true
                OerConfig.showWinterStats = true
                ConfigManager.save()
            }
        } else if (OerConfig.toggleWinterCounter) {
            OerConfig.toggleWinterCounter = false
            OerConfig.showWinterStats = false
            ConfigManager.save()
        }
    }

    /** One sidebar line: the slayer boss state and warnings, the Spooky counter, the dragon fight, the dungeon floor. */
    private fun readScoreboardLine(line: String, experienceLevel: Int) {
        val now = System.currentTimeMillis()
        if (line.contains("Slay the boss!") && !enderEyeWarningShown) {
            InventoryChangeTracker.clearChanges()
            if (OerConfig.showBossSlainTime) SlayerDropFeatures.lastRngTime = now
            if (OerConfig.bossSpawnWarning) HudManager.showWarningTitle("Boss Spawned!", 2)
            enderEyeWarningShown = true
        } else if (line.contains("Boss slain!") || line.contains("Kills")) {
            enderEyeWarningShown = false
        }
        if (OerConfig.bossSoonWarning || OerConfig.bossSoonTimeWarning) checkBossSoon(line, experienceLevel)
        if (line.contains("Boss slain!") && abs(now - slayerQuestStartTime) < 4000L && OerConfig.inactiveQuestWarning) {
            HudManager.showWarningTitle("Inactive Quest", 5)
        } else if ((line.contains("Kills") || line.contains("Combat XP")) && OerConfig.inactiveQuestWarning &&
            HudManager.title.contains("Inactive Quest")
        ) {
            HudManager.clearTitle()
            if (!OerConfig.activeSlayer) {
                OerConfig.activeSlayer = true
                ConfigManager.save()
            }
        }
        if (OerConfig.autoSelectCounter) {
            // Every line after the festival's turns the counter back off, as in OpenExtras.
            if (!OerConfig.toggleSpookyCounter && line.contains("Spooky Festival")) {
                OerConfig.toggleSpookyCounter = true
                OerConfig.showSpookyStats = true
                ConfigManager.save()
            } else if (OerConfig.toggleSpookyCounter) {
                OerConfig.toggleSpookyCounter = false
                OerConfig.showSpookyStats = false
                ConfigManager.save()
            }
        }
        val alnum = line.replace(Regex("[^a-zA-Z0-9:]"), "")
        if (line.contains("Dragon Health:")) {
            val health = try {
                alnum.substring(alnum.indexOf(":") + 1).toInt()
            } catch (_: Exception) {
                0
            }
            if (health > 0 && !dragonFightStarted) {
                InventoryChangeTracker.clearChanges()
                dragonFightStarted = true
            } else if (health == 0) {
                dragonFightStarted = false
            }
        }
        if (alnum.contains("TheCatacombs") && !alnum.contains("Queued")) readDungeonFloor(alnum)
    }

    /** At 80% of the slayer quest's kills: "Boss Soon!", or in the Rift with few levels of time left, "Low Time!". */
    private fun checkBossSoon(line: String, experienceLevel: Int) {
        val clean = ScoreboardUtils.cleanScoreboardLine(line)
        var kills: String? = null
        if (clean.contains("Kills")) {
            kills = clean
        } else if (clean.contains("Slay the boss!")) {
            slayerBossSoonWarned = false
        }
        if (enderEyeWarningShown || kills == null) return
        try {
            val end = kills.indexOf("Kills") - 1
            if (end < 0) return
            val counts = kills.substring(0, end).replace(" ", "")
            val ratio = counts.substring(0, counts.indexOf("/")).toDouble() / counts.substring(counts.indexOf("/") + 1).toDouble()
            if (!slayerBossSoonWarned && ratio >= 0.8) {
                if (OerConfig.bossSoonTimeWarning && LocationTracker.currentIsland == SkyblockIsland.THE_RIFT) {
                    if (experienceLevel > OerConfig.timeWarning) return
                    HudManager.showWarningTitle("Low Time!", 3)
                } else {
                    HudManager.showWarningTitle("Boss Soon!", 3)
                }
                slayerBossSoonWarned = true
                return
            }
            if (ratio < 0.8) slayerBossSoonWarned = false
        } catch (_: Exception) {
            slayerBossSoonWarned = false
        }
    }

    /** The sidebar's "The Catacombs (F7)": the floor, the loot counter's floor and the auto splits floor. */
    private fun readDungeonFloor(alnum: String) {
        try {
            currentFloor = alnum.split("TheCatacombs")[1]
            if (DungeonLootTracker.defaultLoot.containsKey(currentFloor) && OerConfig.showDungeonCounter && OerConfig.editDungeonFloor == 0) {
                DungeonLootHud.selectedFloor = currentFloor
            }
            if (OerConfig.editCustomSplitFloor != 0 || currentFloor.contains(OerConfig.autoDungeonSplitFloor.toString())) return
            if (OerConfig.autoDungeonSplitFloor == 9 && currentFloor == "M7") return
            var floor = currentFloor.replace(Regex("[^\\d]"), "").toInt()
            if (currentFloor == "M7") floor = 9
            if (floor != OerConfig.autoDungeonSplitFloor) {
                DungeonFeatures.loadFloorSplits(floor)
            }
            OerConfig.autoDungeonSplitFloor = floor
        } catch (_: Exception) {
        }
    }

    /** Stream hide: the server line ("01/02/24 m12A") keeps its date and shows the chosen tag instead. */
    private fun hideServerInScoreboard(mc: Minecraft) {
        val scoreboard = mc.level?.scoreboard ?: return
        val objective = scoreboard.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR) ?: return
        for (score in scoreboard.listPlayerScores(objective).toList()) {
            val owner = score.owner()
            var text = Utils.stripFormatting(ScoreboardUtils.formatPlayerName(scoreboard.getPlayersTeam(owner), owner))
                .replace(Regex("\\P{Print}"), "")
            text = Utils.stripFormatting(text)
            if (!text.matches(Regex("\\d\\d/\\d\\d/\\d\\d[\\s\\S]*"))) continue
            scoreboard.resetSinglePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly(owner), objective)
            val hidden = "§7" + text.split(" ")[0] + " §8" + CachedData.streamHideTag
            scoreboard.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly(hidden), objective).set(score.value())
        }
    }

    /** Drops picked up right after a dragon fight, a slayer drop, a golem or Arachne, into their trackers. */
    private fun countDrops(now: Long, inDragonNest: Boolean) {
        val changes = InventoryChangeTracker.changes.values()
        if ((abs(now - lastDragonDropTime) < 20000L || abs(now - summoningEyePlacedTime) < 10000L) && inDragonNest) {
            for (change in changes) {
                if (change.amount > 0) {
                    for ((type, index) in DRAGON_TYPES) {
                        if (change.itemName.contains("$type Dragon Fragment")) {
                            DragonTracker.addFragments(index, change.amount)
                            DragonTracker.saveFile()
                        }
                    }
                }
                if (change.amount < 0 && change.itemName.contains("Sleeping Eye")) DragonTracker.addPlacement(abs(change.amount))
            }
            InventoryChangeTracker.clearChanges()
            return
        }
        val window = DROP_WINDOW_SECONDS * 1000L
        val slayer = when {
            abs(now - lastWolfToothDropTime) < window -> "sven"
            abs(now - lastRevenantFleshDropTime) < window -> "rev"
            abs(now - lastTarantulaWebDropTime) < window -> "tar"
            else -> null
        }
        when {
            slayer != null -> {
                val drops = SlayerTracker.RARE_DROPS.getValue(slayer)
                for (change in changes) {
                    if (change.amount <= 0) continue
                    for ((name, index) in drops) {
                        if (change.itemName.contains(name)) SlayerTracker.addDrop(slayer, index, change.amount)
                    }
                }
            }
            abs(now - endstoneProtectorDownTime) < window * 2 -> {
                for (change in changes) {
                    if (change.amount <= 0) continue
                    for ((name, index) in GOLEM_DROPS) {
                        if (change.itemName.contains(name)) GolemTracker.addDrop(index, change.amount)
                    }
                }
            }
            abs(now - arachneDownTime) < window * 3 -> {
                for (change in changes) {
                    if (change.amount > 0) TarantulaTracker.onDrop(change.itemName, change.amount)
                }
            }
            else -> return
        }
        InventoryChangeTracker.clearChanges()
    }

    /** The party list (from /p list) looked up member by member, on its own thread. */
    private fun processPartyList() {
        var text = partyListText!!
        val lists = ArrayList<List<Component>>()
        var start = text.indexOf(":") + 1
        var end = text.indexOf("●")
        ChatUtils.sendInfo("Finding party data")
        lists.add(PartyLookup.dungeonSummary(stripRankPrefix(text.substring(start, end))))
        text = text.substring(end + 1)
        while (text.contains("●")) {
            end = text.indexOf("●")
            lists.add(PartyLookup.dungeonSummary(stripRankPrefix(text.substring(0, end))))
            if (text.lastIndexOf("●") + 1 == text.length) break
            text = text.substring(end + 1)
        }
        for (list in lists) {
            for (component in list) ChatUtils.addMessage(component)
        }
        partyListText = null
        awaitingPartyList = false
        partyCheckRequested = false
        partyCheckRunning = false
    }

    private fun stripRankPrefix(name: String): String {
        var text = name
        for (rank in arrayOf("[VIP]", "[VIP+]", "[MVP]", "[MVP+]", "[MVP++]", "[YOUTUBE]", "[BUILD TEAM]", "[HELPER]", "[MOD]", "[ADMIN]")) {
            text = text.replace(rank, "")
        }
        return text.replace(Regex("\\s"), "")
    }

    /** "§bUnknown", "§bReady!", or the time left coloured by how much of [cooldownSeconds] remains. */
    private fun formatCooldown(lastUse: Long, cooldownSeconds: Long): String {
        val cooldown = cooldownSeconds * 1000L
        if (lastUse == -1L) return "§bUnknown"
        val now = System.currentTimeMillis()
        if (now - lastUse - cooldown > 0) return "§bReady!"
        val left = lastUse + cooldown - now
        val color = when {
            left > cooldown / 2 -> "§c"
            left > cooldown / 4 -> "§6"
            left > cooldown / 24 -> "§b"
            else -> "§a"
        }
        return color + formatDuration(left)
    }

    private fun formatDuration(millis: Long): String {
        val seconds = millis / 1000L
        return when {
            seconds / 60L == 0L -> seconds.toString() + "s"
            seconds / 3600L == 0L -> (seconds / 60L).toString() + "m" + seconds % 60L + "s"
            seconds / 86400L == 0L -> (seconds / 3600L).toString() + "h" + seconds % 3600L / 60L + "m"
            millis != -1L -> (seconds / 86400L).toString() + "d" + seconds % 86400L / 3600L + "h"
            else -> "Never!"
        }
    }

    /** The four tab list lines after "Commissions", with their goal counts when Format Commissions is on. */
    private fun updateCommissions() {
        try {
            var index = -1
            MiningExtras.resetGemstoneQuests()
            val lines = ArrayList<String>()
            for (info in ScoreboardUtils.getSortedPlayerInfos()) {
                val name = ScoreboardUtils.getTabPlayerName(info).trim()
                if (name.contains("Commissions")) {
                    index = 0
                    continue
                }
                if (index == -1) continue
                if (name.contains("Forge")) break
                val clean = Utils.stripFormatting(name)
                if (clean.length > 4) {
                    if (OerConfig.showGemstoneLocations) MiningExtras.updateGemstoneQuest(clean)
                    lines.add(if (OerConfig.formatCommissions) formatCommissionProgress(name) else name)
                }
                if (++index == 4) break
            }
            if (lines.isNotEmpty()) commissionLines = lines
        } catch (_: Exception) {
        }
    }

    private fun formatCommissionProgress(line: String): String = try {
        val fraction = Utils.stripFormatting(line).split(":", limit = 2)[1].replace("%", "").trim().toDouble() / 100.0
        val goal = commissionGoal(line)
        line.split(":", limit = 2)[0] + ": §d[§a" + (fraction * goal).roundToInt() + "§6/§a" + goal + "§d]"
    } catch (_: Exception) {
        line
    }

    private fun commissionGoal(text: String): Int = when {
        text.contains("Powder Collector") -> 500
        text.contains("Scrap") -> 1
        text.contains("Mithril") -> if (text.contains("Miner")) 350 else 250
        text.contains("Titanium") -> if (text.contains("Miner")) 15 else 10
        text.contains("Ice") -> 50
        text.contains("Star Sentry") -> 10
        text.contains("Golden Goblin") -> 1
        text.contains("Goblin Raid Slayer") -> 20
        text.contains("Goblin Raid") -> 1
        text.contains("Raffle") -> if (text.contains("Lucky")) 20 else 1
        text.contains("Goblin Slayer") -> if (LocationTracker.areaName == "Crystal Hollows") 13 else 100
        text.contains("Collector") ->
            if (listOf("Umber", "Aquamarine", "Tungsten", "Glacite", "Peridot", "Onyx", "Citrine").any { text.contains(it) }) 1500 else 1000
        text.contains("Mineshaft Explorer") -> 1
        text.contains("Corpse Looter") -> 3
        text.contains("Crystal Hunter") -> 1
        text.contains("Corleone") -> 1
        text.contains("Thyst") -> 5
        text.contains("Hard Stone") -> 1000
        text.contains("Chest Looter") -> 3
        text.contains("Sludge") -> 25
        text.contains("Maniac") -> 10
        text.contains("Slayer") -> 13
        else -> 100
    }

    /** The tab list's "Server Info", "Area:" and "Dungeon: Catacombs": whether in a dungeon, and the missing-list warning. */
    private fun updateLocationFromTabList() {
        val mc = Minecraft.getInstance()
        val connection = mc.connection ?: return
        var foundInfo = false
        var foundArea = false
        var dungeon = false
        try {
            for (info in connection.onlinePlayers) {
                val name = ScoreboardUtils.getTabPlayerName(info)
                when {
                    Utils.stripFormatting(name).contains("Server Info") -> foundInfo = true
                    name.contains("Area:") -> {
                        foundArea = true
                        foundInfo = true
                    }
                    name.contains("Dungeon:") && name.contains("Catacombs") -> {
                        dungeon = true
                        foundInfo = true
                    }
                }
            }
            inDungeon = dungeon
        } catch (_: Exception) {
        }
        val now = System.currentTimeMillis()
        if (LocationTracker.onSkyblock && !foundInfo && OerConfig.showErrorMessage &&
            now - lastPlayerListWarningTime > 5000L && now - MiscFeatures2.lastWorldJoinTime > 10000L
        ) {
            ChatUtils.sendError(
                "Unable to locate Server Info. You likely do not have the \"Player List Info\" setting enabled in Hypixel Skyblock Settings > Personal Settings. You can disable this message by turning off §a\"Show Error Messages\"§c, but many features may not work as intended.",
            )
            lastPlayerListWarningTime = now
        }
        if (!foundArea) LocationTracker.areaName = ""
    }

    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val held = event.entityPlayer.mainHandItem
        if (held.isEmpty) return
        val id = Utils.getSkyblockId(held)
        val rightClick = event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
        // The blocked abilities list is behind Hide Boss Messages, as in OpenExtras.
        if (rightClick && OerConfig.hideBossMessages && OerConfig.blockedAbilities.any { it == id }) event.isCanceled = true
        if (OerConfig.maddoxCallTracking && id == "AATROX_BATPHONE" && System.currentTimeMillis() - lastChatOpenTime < 20000L) {
            ChatUtils.sendInfo("Prevented Calling of Batphone")
            event.isCanceled = true
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        val mc = Minecraft.getInstance()
        val formatted = event.message.formattedText
        val text = Utils.stripFormatting(event.message.unformattedText)
        val isChat = event.type != 2.toByte()
        if (OerConfig.showActivePet && isChat && formatted.contains("§b§lSKILL LEVEL UP §3Taming")) {
            PersistentValues.tamingLevel++
            PersistentValues.tamingMultiplier += 0.01
            ConfigManager.save()
            ChatUtils.addMessage(Component.literal("§3[OE] Your taming level has been updated!"))
        }
        if (!ready) return
        if (OerConfig.hideDicerMessages && text.contains("Dicer dropped")) event.isCanceled = true
        if (OerConfig.showPlayerInfo && text.startsWith("Party Finder")) {
            val matcher = PARTY_FINDER_JOIN_PATTERN.matcher(text)
            if (matcher.find()) {
                val name = matcher.group("player").trim()
                if (name != mc.player?.name?.string) {
                    ChatUtils.sendInfo("Finding data for $name")
                    Thread { PartyLookup.printPartyMemberInfo(name) }.start()
                }
            }
        }
        if ((OerConfig.centuryCakeTimer || OerConfig.centuryCakeText) && (text.startsWith("Yum!") || text.startsWith("Big Yum!")) && text.contains("48")) {
            CenturyCakeBuff.markEaten(text)
            PersistentValues.lastCenturyCake = System.currentTimeMillis()
            ConfigManager.save()
        }
        if (OerConfig.showGoblinWarning && !text.contains(":")) {
            if (text.contains("A Golden Goblin has spawned!")) {
                HudManager.showWarningTitle("Golden Goblin!", 3)
            } else if (text.contains("A Diamond Goblin has spawned!")) {
                HudManager.showWarningTitle("Diamond Goblin!", 3)
            }
        }
        if (text.startsWith("[NPC] Puzzler:")) onPuzzlerMessage(text)
        if (OerConfig.showCompactFeatures && text.startsWith("COMPACT!")) {
            val held = mc.player?.mainHandItem
            if (held != null && !held.isEmpty && MiningData.toolCounters.containsKey(Utils.getItemUuid(held))) CompactToolCounter.resetProcCount()
        }
        if ((OerConfig.hideAutoPetMessages || OerConfig.showActivePet) && text.contains("Autopet equipped your") && !text.contains(":")) {
            if (OerConfig.hideAutoPetMessages) event.isCanceled = true
            if (OerConfig.showActivePet) onAutopet(event.message.legacyText)
        }
        if (OerConfig.notifyAbilityCooldown && text.startsWith("You used your") && text.contains("Pickaxe Ability!")) {
            val held = mc.player?.mainHandItem
            if (held != null && !held.isEmpty) {
                val id = Utils.getSkyblockId(held)
                // A non-pickaxe stops the rest of this handler, as in OpenExtras.
                if (!id.contains("PICKAXE") && !id.contains("DRILL")) return
                scheduleAbilityReady(held)
            }
        }
        if (!text.contains(":") && text.contains("Commission Complete! Visit the King to claim your rewards!")) MiningTracker.addCommission()
        if (text.contains("You dug") && !text.contains(":")) DianaTracker.onChatMessage(text)
        if (OerConfig.inactiveQuestWarning && text.contains("SLAYER QUEST FAILED")) {
            OerConfig.activeSlayer = false
            ConfigManager.save()
        }
        if (OerConfig.hideRandomParties && isChat) hideRandomPartyInvite(event, formatted)
        readPartyList(text, formatted)
        try {
            readOtherMessages(event, text, formatted, isChat)
        } catch (_: Exception) {
        }
    }

    /** The Puzzler's arrows: the block to stand on ("Forwards n Right: m" from his spot), or the powder reward. */
    private fun onPuzzlerMessage(text: String) {
        if (text.contains("Mithril Powder")) {
            if (OerConfig.puzzlerTimer) {
                PersistentValues.lastPuzzler = System.currentTimeMillis()
                ConfigManager.save()
            }
            puzzlerTargetBlock = null
            return
        }
        if (LocationTracker.currentIsland != SkyblockIsland.DWARVEN_MINES || !OerConfig.puzzlerSolver) return
        if (!Utils.containsAny(text, "▲", "▼", "▶", "◀") || text.contains("Wrong") || text.contains("tomorrow")) return
        var forwards = 0
        var right = 0
        for (c in Utils.stripFormatting(text.split(":", limit = 2)[1])) {
            when (c) {
                '▲' -> forwards++
                '▼' -> forwards--
                '▶' -> right++
                '◀' -> right--
            }
        }
        puzzlerTargetBlock = BlockPos(181, 195, 135).relative(Direction.SOUTH, forwards).relative(Direction.WEST, right)
        ChatUtils.addMessage(Component.literal("Forwards $forwards Right: $right"))
    }

    /** Autopet's "[Lvl 100] Golden Dragon": the active pet for the pet display. */
    private fun onAutopet(legacy: String) {
        val matcher = PET_LEVEL_PATTERN.matcher(legacy)
        if (!matcher.find()) return
        val level = matcher.group("level").toInt()
        val rarityColor = Utils.getRarityColorCode(matcher.group("tierColor"))
        val name = matcher.group("petName").trim().replace(" ", "_").uppercase()
        PetData.activePet?.clearLastXp()
        PetData.activePet = PetData.findByString("$rarityColor:$name;$level")
        PetData.activePet?.clearLastXp()
        PetData.refreshAll()
    }

    /** The held pickaxe's first "Cooldown: Ns" lore line: a chat note and chime when it is over. */
    private fun scheduleAbilityReady(held: ItemStack) {
        for (loreLine in Utils.getLore(held)) {
            if (!loreLine.contains("Cooldown: ")) continue
            val seconds = try {
                Utils.stripFormatting(loreLine).split(":")[1].trim().replace("s", "").toInt()
            } catch (_: Exception) {
                return
            }
            val name = held.hoverName.legacyText
            DelayedTask({
                ChatUtils.sendInfo("Your Pickaxe ability for $name§a is ready!")
                OeSounds.chime()
            }, 20 * seconds)
            return
        }
    }

    /** Party invites are hidden, and the expiry notice (with its two divider lines) for a hidden one too. */
    private fun hideRandomPartyInvite(event: ClientChatReceivedEvent, formatted: String) {
        val chat = Minecraft.getInstance().gui.hud.chat
        val lines = chat.allMessages
        if (lines.size > 2 && event.message.unformattedText == DIVIDER) {
            val newest = lines[0].content().unformattedText
            val previous = lines[1].content().unformattedText
            if (newest.contains("The party invite from")) {
                val matcher = PARTY_INVITE_EXPIRED_PATTERN.matcher(newest)
                if (matcher.find() && hiddenInviteNames.contains(matcher.group("name")) && previous == DIVIDER) {
                    event.isCanceled = true
                    lines.removeAt(0)
                    lines.removeAt(0)
                    val scrollPos = chat.chatScrollbarPos
                    chat.rescaleChat()
                    chat.scrollChat(scrollPos - 2)
                }
            }
        }
        val matcher = PARTY_INVITE_PATTERN.matcher(formatted)
        if (matcher.find()) {
            event.isCanceled = true
            hiddenInviteNames.add(matcher.group("name"))
        }
    }

    /** The /p list reply for the party check: its leader, moderator and member lines up to the divider. */
    private fun readPartyList(text: String, formatted: String) {
        if (capturingPartyList) {
            when {
                text.contains(DIVIDER) -> {
                    capturingPartyList = false
                    partyListText = partyListBuffer
                }
                text.startsWith("Party Leader:") -> partyListBuffer += text.split("Party Leader:", limit = 2)[1]
                text.startsWith("Party Moderators:") -> partyListBuffer += text.split("Party Moderators:", limit = 2)[1]
                text.startsWith("Party Members:") -> partyListBuffer += text.split("Party Members:", limit = 2)[1]
            }
            return
        }
        if (awaitingPartyList && formatted.contains("§6Party Members")) {
            capturingPartyList = true
            partyListBuffer = ""
            return
        }
        if (awaitingPartyList && formatted.contains("§cYou must be in a party to use this command!")) {
            awaitingPartyList = false
            partyCheckRequested = false
        }
    }

    private fun readOtherMessages(event: ClientChatReceivedEvent, text: String, formatted: String, isChat: Boolean) {
        val now = System.currentTimeMillis()
        if (formatted.contains("§2§l[OPEN MENU]") && OerConfig.maddoxDial) {
            val command = findRunCommand(event.message)
            if (command != null) {
                maddoxCommand = command
                ChatUtils.addMessage(Component.literal(OpenExtrasReborn.CHAT_PREFIX + "§aClick anywhere in chat to open Maddox"))
                maddoxMessageTime = now
            }
        }
        if (formatted.contains("§bCo-op >") && OerConfig.hideCoopChat) event.isCanceled = true
        if (OerConfig.treasureHunterSolver) {
            if (text.startsWith("[NPC] Treasure Hunter")) {
                val location = TreasureHunterLocation.entries.firstOrNull { text.lowercase().contains(it.hint.lowercase()) }
                if (location != null) {
                    treasureLocation = location
                    ChatUtils.sendInfo("Found treasure location!")
                }
            } else if (text.contains("You found a treasure chest!")) {
                treasureLocation = null
            }
        }
        if (!isChat) {
            if (event.message.unformattedText.contains("Combat")) {
                slayerQuestStartTime = now
            } else if (text.contains("Drill Fuel") && OerConfig.showFuelDisplay) {
                readDrillFuel(text)
            }
        }
        if (text.contains("Your Damage:") && isChat) {
            try {
                val damageText = event.message.unformattedText.replace(Regex("[^a-zA-Z0-9:()#]"), "")
                val damage = damageText.substring(damageText.indexOf(":") + 1, damageText.indexOf("(")).toDouble().toInt()
                if (damage != 0) {
                    DragonTracker.addDamage(damage.toLong())
                    DragonTracker.addEyes(damageText.substring(damageText.indexOf("#") + 1, damageText.lastIndexOf(")")).toInt())
                }
            } catch (_: Exception) {
            }
        }
        if (!text.contains(":") && isChat) readKillMessages(event, text)
        if (OerConfig.showBlockZapperDestroyedBlocks && text.contains("Zapped") && text.contains("blocks!")) {
            changedBlocks.clear()
            lastBlockChangeClearTime = now
        }
    }

    /** The first "run command" click action in [component]'s tree. */
    private fun findRunCommand(component: Component): String? {
        (component.style.clickEvent as? ClickEvent.RunCommand)?.let { return it.command() }
        for (sibling in component.siblings) findRunCommand(sibling)?.let { return it }
        return null
    }

    /** The action bar's "1,234/3k Drill Fuel" as a ten-block bar. */
    private fun readDrillFuel(text: String) {
        for (part in text.split(Regex(" {5}"))) {
            if (!part.contains("Drill Fuel")) continue
            try {
                val counts = part.split(" ", limit = 2)[0].split("/", limit = 2)
                val fuel = counts[0].trim().replace(",", "").toInt()
                val max = counts[1].trim().replace("k", "").toInt() * 1000
                val filled = Math.round(fuel.toDouble() / max * 10.0).toInt()
                val bar = StringBuilder("██████████")
                bar.insert(filled, "§f")
                bar.insert(0, " §6[§a")
                bar.append("§6]")
                fuelDisplayText = bar.toString()
            } catch (_: Exception) {
            }
        }
    }

    /** Chat lines without a colon: golem, Arachne and dragon kills, dungeon chest loot, dragon drops, slayer quests. */
    private fun readKillMessages(event: ClientChatReceivedEvent, text: String) {
        val formatted = event.message.formattedText
        val now = System.currentTimeMillis()
        if (formatted.contains("ENDSTONE PROTECTOR DOWN!")) {
            endstoneProtectorDownTime = now
            GolemTracker.golemsKilled++
        }
        if (formatted.contains("ARACHNE DOWN!")) {
            arachneDownTime = now
            TarantulaTracker.addKill()
            InventoryChangeTracker.clearChanges()
        }
        if (text.matches(Regex("\\s+(WOOD|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS"))) {
            rewardChestOpen = true
        } else if (text.matches(Regex("\\s+(Wither|Undead) Essence x\\d+"))) {
            rewardChestOpen = false
        } else if (rewardChestOpen) {
            countChestLoot(text)
        }
        for ((type, index) in DRAGON_TYPES) {
            if (formatted.contains(type.uppercase() + " DRAGON DOWN!")) {
                DragonTracker.addDragonKill(index)
                DragonTracker.addRecentDragon("$type Dragon")
                DragonTracker.incrementDropsSince(-1)
            }
        }
        if (text.contains("You found the mysterious Dark Monolith")) MiningTracker.addMonolith()
        val unformatted = event.message.unformattedText
        if (unformatted.contains("placed a Summoning Eye!")) {
            summoningEyePlacedTime = now
            if (unformatted.contains("You placed a Summoning Eye!") && unformatted.contains("Brace yourselves!")) DragonTracker.addPlacement(1)
        }
        if (LocationTracker.onSkyblock && text.lowercase().contains(OpenExtrasReborn.username.lowercase()) && formatted.contains("§ehas obtained ")) {
            countDragonDrop(formatted)
        }
        if (slayerQuestComplete) onSlayerReward(text)
        slayerQuestComplete = text.contains("SLAYER QUEST COMPLETE")
        if (text.contains("The ground begins to shake as an Endstone Protector rises from below!") && OerConfig.golemWarning) {
            InventoryChangeTracker.clearChanges()
            val player = Minecraft.getInstance().player
            repeat(20) { player?.playSound(SoundEvents.ANVIL_LAND, 2.0f, 1.0f) }
        }
    }

    /** A dungeon reward chest's items, by the floor's loot names (master floors share "F8"). */
    private fun countChestLoot(text: String) {
        val loot = DungeonLootTracker.lootByFloor[currentFloor]
        if (loot != null) {
            for (key in loot.keys.toList()) {
                if (text.contains(key) && !key.contains("Kills")) DungeonLootTracker.addLoot(currentFloor, key, 1)
            }
        } else if (currentFloor.contains("M")) {
            val masterLoot = DungeonLootTracker.lootByFloor["F8"] ?: return
            for (key in masterLoot.keys.toList()) {
                if (text.contains(key) && !key.contains("Kills")) DungeonLootTracker.addLoot("F8", key, 1)
            }
        }
    }

    /** "You has obtained ...": Aspect of the Dragons, an Ender Dragon pet, or a dragon armour piece (with its fragments). */
    private fun countDragonDrop(formatted: String) {
        when {
            formatted.contains("6Aspect of the Dragons§r§e!") -> {
                DragonTracker.resetDropsSince(1)
                DragonTracker.saveFile()
            }
            formatted.contains("Ender Dragon") -> {
                DragonTracker.resetDropsSince(2)
                if (formatted.contains("§6Ender Dragon")) DragonTracker.petCounts[0]++ else DragonTracker.petCounts[1]++
                DragonTracker.saveFile()
            }
            else -> {
                val piece = listOf("Dragon Helmet" to 50, "Dragon Chestplate" to 80, "Dragon Leggings" to 70, "Dragon Boots" to 40)
                    .indexOfFirst { formatted.contains(it.first) }
                if (piece == -1) return
                DragonTracker.addItemDrop(piece)
                val fragments = intArrayOf(50, 80, 70, 40)[piece]
                for ((type, index) in DRAGON_TYPES) {
                    if (formatted.contains(type)) DragonTracker.addFragments(index, fragments)
                }
                DragonTracker.saveFile()
            }
        }
    }

    /** The line after "SLAYER QUEST COMPLETE": the boss kill for its tracker, and the boss kill time. */
    private fun onSlayerReward(text: String) {
        when {
            text.contains("Wolf") -> SlayerTracker.addDrop("sven", 8, 1)
            text.contains("Zombie") -> SlayerTracker.addDrop("rev", 9, 1)
            text.contains("Spider") -> SlayerTracker.addDrop("tar", 8, 1)
            text.contains("Enderman") -> SlayerTracker.addDrop("ender", 0, 1)
            text.contains("Blaze") -> SlayerTracker.addDrop("blaze", 0, 1)
            text.contains("Vampire") -> SlayerTracker.addDrop("vamp", 0, 1)
        }
        if (SlayerDropFeatures.lastRngTime != -1L) {
            val seconds = (System.currentTimeMillis() - SlayerDropFeatures.lastRngTime) / 1000.0
            SlayerDropFeatures.lastRngTime = -1L
            ChatUtils.sendInfo("Slayer Boss took: " + Utils.truncateOrPadZeros(seconds.toString(), 5) + " seconds to kill!")
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onChatReceivedLate(event: ClientChatReceivedEvent) {
        if (!OerConfig.customColorNames || OerConfig.showAllCustomColors) return
        val text = event.message.unformattedText
        markCustomNameSeen { text.contains(it) }
    }

    @SubscribeEvent
    fun onTabListUpdate(event: TabListUpdateEvent) {
        if (!OerConfig.customColorNames || OerConfig.showAllCustomColors) return
        for (entry in event.entries) {
            val text = Utils.stripFormatting(entry).trim()
            markCustomNameSeen { text.contains(it) }
        }
    }

    /** Custom names shown only once seen: the first name [seen] matches starts showing. */
    private fun markCustomNameSeen(seen: (String) -> Boolean): Boolean {
        val name = CustomNameData.customNames.keys.firstOrNull(seen) ?: return false
        CustomNameData.customNameOverrides[name] = CustomNameData.customNames.getValue(name)
        return true
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onItemTooltip(event: ItemTooltipEvent) {
        val stack = event.itemStack
        val toolTip = event.toolTip
        try {
            if (OerConfig.hidePetCandies && stack.`is`(Items.PLAYER_HEAD)) {
                val index = toolTip.indexOfLast { it.contains("Pet Candy Used") }
                if (index != -1) {
                    toolTip.removeAt(index)
                    toolTip.removeAt(index)
                }
            }
            if (!ready) return
            val extra = Utils.getExtraAttributes(stack)
            if (OerConfig.showItemQuality && extra != null && extra.contains("baseStatBoostPercentage")) addItemQuality(event, extra)
            if (OerConfig.sortSackPrices && stack.hoverName.legacyText.contains("Sell Sacks Now")) {
                val sales = SellMessageParser.recentSales
                if (sales != null) {
                    val first = toolTip.firstOrNull()
                    toolTip.clear()
                    if (first != null) toolTip.add(first)
                    toolTip.addAll(sales)
                }
            }
            if (OerConfig.customColorNames && !OerConfig.showAllCustomColors) {
                for (line in toolTip) markCustomNameSeen { line.contains(it) }
            }
            if (CustomNameData.tempLores.isNotEmpty()) {
                val uuid = Utils.getItemUuid(stack)
                val lore = CustomNameData.tempLores[uuid]
                if (uuid != "" && lore != null) {
                    toolTip.clear()
                    toolTip.addAll(lore)
                    toolTip.add("§7Lore Edited")
                }
            }
        } catch (_: Exception) {
        }
        val extra = Utils.getExtraAttributes(stack)
        if ((OerConfig.colorEnchants || OerConfig.hiddenVisualOption) && Utils.getLore(stack).isNotEmpty() &&
            extra != null && extra.contains("enchantments")
        ) {
            colorTooltipEnchants(toolTip, extra)
        }
        addSellValue(event)
    }

    private fun addItemQuality(event: ItemTooltipEvent, extra: net.minecraft.nbt.CompoundTag) {
        val quality = extra.getIntOr("baseStatBoostPercentage", 0)
        val floor = if (extra.contains("item_tier")) extra.getIntOr("item_tier", 0) else -1
        val offset = if (event.showAdvancedItemTooltips) 3 else 1
        var master = floor > 7
        if (extra.contains("dungeon_skill_req")) {
            val matcher = CATACOMBS_REQ_PATTERN.matcher(extra.getStringOr("dungeon_skill_req", ""))
            if (matcher.find()) {
                val req = matcher.group("req").toInt()
                if (req > 24 || (req == 24 && floor == 4)) master = true
            }
        }
        val floorText = if (master) "§c[Master Floor " + (if (floor == -1) "?" else (floor - 3).toString()) else "§b[Floor " + (if (floor == -1) "?" else floor.toString())
        event.toolTip.add(event.toolTip.size - offset, "§6Item Quality: $floorText] $quality/50")
    }

    /** Enchant colours on every line, and the Soul Eater's soul strength above the first blank lore line. */
    private fun colorTooltipEnchants(toolTip: MutableList<String>, extra: net.minecraft.nbt.CompoundTag) {
        var soulStrengthLine = 100
        for (i in toolTip.indices) {
            var line = toolTip[i]
            if (OerConfig.colorEnchants) line = colorEnchants(line)
            if (i != 0 && i < soulStrengthLine && line == "§5§o") soulStrengthLine = i
            toolTip[i] = line
        }
        if (OerConfig.hiddenVisualOption && extra.contains("ultimateSoulEaterData") && soulStrengthLine != 100) {
            toolTip.add(soulStrengthLine, "§cSoul Strength: §a" + NUMBER_FORMAT.format(extra.getDoubleOr("ultimateSoulEaterData", 0.0)))
        }
    }

    /**
     * Each enchant setting's colour before its blue "§9Name" matches; a levelled enchant (ending
     * in a roman numeral or digit) is coloured once per name, the first setting to match winning.
     * Settings are tried from the last to the first.
     */
    private fun colorEnchants(line: String): String {
        var result = line
        val seen = HashSet<String>()
        try {
            for (entry in OerConfig.enchants.asReversed()) {
                val matcher = Pattern.compile("§9(?<enchant>" + entry.key + ")").matcher(line)
                while (matcher.find()) {
                    val enchant = matcher.group("enchant")
                    val levelled = enchant.endsWith("X") || enchant.endsWith("V") || enchant.endsWith("I") ||
                        (enchant.isNotEmpty() && enchant.last() in '1'..'9')
                    if (levelled && !seen.add(enchant.split(" ").dropLast(1).joinToString(""))) continue
                    result = result.replace(enchant, entry.value.orEmpty().replace("&", "§") + enchant)
                }
            }
        } catch (_: PatternSyntaxException) {
        }
        return result
    }

    /** "Sell Value" (and coins per bit in the Community Shop) in auction, reward chest and similar menus, or everywhere. */
    private fun addSellValue(event: ItemTooltipEvent) {
        val stack = event.itemStack
        val offset = if (event.showAdvancedItemTooltips) 2 else 0
        val screen = Minecraft.getInstance().gui.screen()
        val inChest = Minecraft.getInstance().player?.containerMenu is ChestMenu
        if (LocationTracker.onSkyblock && inChest && OerConfig.showAuctionData) {
            try {
                if (stack.isEmpty || stack.hoverName.legacyText.contains("Backpack")) return
                val chestName = screen?.title?.string ?: ""
                if (chestName.contains("Auction") || chestName.matches(Regex("(Wood|Gold|Emerald|Diamond|Obsidian|Bedrock) Chest")) ||
                    LocationTracker.subLocation.contains("Dark") || chestName.contains("Superpairs") || chestName.contains("Community Shop")
                ) {
                    val displayName = stack.hoverName.legacyText
                    if (AUCTION_MENU_ITEMS.any { displayName == "§$it" }) return
                    try {
                        if (Utils.getExtraAttributes(stack)?.contains("id") != true) return
                        val value = ItemValueUtils.getStackValue(stack)
                        if (value == 0.0) return
                        if (chestName.contains("Community Shop")) {
                            val lines = ArrayList(event.toolTip)
                            for (i in lines.indices) {
                                if (!lines[i].contains("Bits")) continue
                                try {
                                    val bits = Utils.stripFormatting(lines[i]).replace("Bits", "").replace(",", "").trim().toInt()
                                    event.toolTip.add(i + 1, "§6Coins per Bit: " + NUMBER_FORMAT.format(value / bits))
                                    event.toolTip.add(i + 1, "§dSell Value: " + NUMBER_FORMAT.format(value))
                                } catch (_: Exception) {
                                }
                            }
                        } else {
                            event.toolTip.add(event.toolTip.size - offset, "§dSell Value: " + NUMBER_FORMAT.format(value))
                        }
                    } catch (_: Exception) {
                    }
                } else if (OerConfig.showAuctionDataEverywhere) {
                    try {
                        val value = ItemValueUtils.getStackValue(stack)
                        if (value != 0.0) event.toolTip.add(event.toolTip.size - offset, "§dSell Value: " + NUMBER_FORMAT.format(value))
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        } else if (OerConfig.showAuctionData && OerConfig.showAuctionDataEverywhere) {
            try {
                if (stack.isEmpty || Utils.getExtraAttributes(stack)?.contains("id") != true) return
                val value = ItemValueUtils.getStackValue(stack)
                if (value != 0.0) event.toolTip.add(event.toolTip.size - offset, "§dSell Value: " + NUMBER_FORMAT.format(value))
            } catch (_: Exception) {
            }
        }
    }

    @SubscribeEvent
    fun onAttackEntity(event: AttackEntityEvent) {
        if (!LocationTracker.subLocation.contains("End") && !LocationTracker.subLocation.contains("Nest")) return
        val target = event.target as? Enderman ?: return
        val level = Minecraft.getInstance().level ?: return
        val box = AABB(target.x - 1.0, target.y, target.z - 1.0, target.x + 1.0, target.y + 5.0, target.z + 1.0)
        val stand = level.getEntitiesOfClass(ArmorStand::class.java, box).firstOrNull() ?: return
        if (stand.hasCustomName() && stand.customName.legacyText.contains("Zealot")) attackedEntities.add(target)
    }

    @SubscribeEvent
    fun onLivingDeath(event: LivingDeathEvent) {
        val entity = event.entity
        if (entity is Enderman && attackedEntities.remove(entity)) zealotKills++
        val player = Minecraft.getInstance().player ?: return
        if (entity.blockPosition().distSqr(player.blockPosition()) >= 500.0) return
        if (LocationTracker.subLocation.contains("Mist")) {
            if (entity is Creeper && entity.isPowered) GhostTracker.addKill()
            return
        }
        val level = Minecraft.getInstance().level ?: return
        val pos = entity.blockPosition()
        val box = AABB(pos.x - 2.0, pos.y - 2.0, pos.z - 2.0, pos.x + 2.0, pos.y + 4.0, pos.z + 2.0)
        val mythological = level.getEntitiesOfClass(ArmorStand::class.java, box).any { stand ->
            val name = stand.customName.legacyText
            Utils.containsAny(name, "Minos", "Gaia", "Azrael", "Minotaur", "Bagheera")
        }
        if (!mythological) return
        lastDianaMobDeathTime = System.currentTimeMillis()
        InventoryChangeTracker.clearChanges()
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return
        if (OerConfig.hideFishingRods && LocationTracker.onSkyblock) {
            level.entitiesForRendering().filter { it is FishingHook && it.playerOwner is RemotePlayer }.forEach { it.discard() }
        }
        if (OerConfig.puzzlerSolver) puzzlerTargetBlock?.let { RenderUtils.drawFilledBlock(it, Color(255, 0, 0, 100)) }
        for (pos in changedBlocks) RenderUtils.drawBlockOutline(pos, Color(255, 0, 0, 225))
        drawBuildersWandPreview(mc)
    }

    @SubscribeEvent
    fun onGuiOpen(event: GuiOpenEvent) {
        forgeTimersRead = false
    }

    /**
     * On the private island, where the held Builder's Wand would place blocks (green with enough
     * of the block in the inventory and wand, red without).
     */
    private fun drawBuildersWandPreview(mc: Minecraft) {
        if (!LocationTracker.onSkyblock || !OerConfig.showBuildersWandOverlay || !LocationTracker.subLocation.contains("Your")) return
        val player = mc.player ?: return
        val level = mc.level ?: return
        val held = player.mainHandItem
        if (held.isEmpty || Utils.getSkyblockId(held) != "BUILDERS_WAND") return
        val hit = mc.hitResult as? BlockHitResult ?: return
        if (hit.type != HitResult.Type.BLOCK) return
        try {
            val state = level.getBlockState(hit.blockPos)
            if (state.isAir) return
            val face = hit.direction
            val positions = HashSet<BlockPos>()
            floodFillBlocks(hit.blockPos, state.block, face, positions)
            if (positions.isEmpty()) return
            val item = state.block.asItem()
            val enough = item != Items.AIR && countAvailable(held, ItemStack(item)) >= positions.size
            for (pos in positions) {
                // TODO(port): 1.8.9 drew the block's own model, see-through; this draws a tinted box.
                val target = pos.relative(face)
                RenderUtils.drawFilledBlock(target, if (enough) Color(255, 255, 255, 170) else Color(255, 255, 255, 40))
                RenderUtils.drawBlockOutline(target, if (enough) Color(0, 255, 0, 51) else Color(255, 0, 0, 51))
            }
        } catch (_: Exception) {
        }
    }

    /** The face's connected same blocks with air in front, as the wand fills them; nothing past 164 blocks. */
    private fun floodFillBlocks(start: BlockPos, block: Block, face: Direction, result: HashSet<BlockPos>) {
        val level = Minecraft.getInstance().level!!
        val visited = HashSet<BlockPos>()
        if (level.getBlockState(start.relative(face)).isAir) result.add(start)
        while (result.size <= 164) {
            val found = HashSet<BlockPos>()
            for (pos in result) {
                if (!visited.add(pos)) continue
                for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
                    if (dx * dx + dy * dy + dz * dz != 1) continue
                    val inPlane = (dx == 0 && face.axis == Direction.Axis.X) || (dy == 0 && face.axis == Direction.Axis.Y) ||
                        (dz == 0 && face.axis == Direction.Axis.Z)
                    if (!inPlane) continue
                    val next = BlockPos(pos.x + dx, pos.y + dy, pos.z + dz)
                    if (level.getBlockState(next).block == block && level.getBlockState(next.relative(face)).isAir) found.add(next)
                }
            }
            result.addAll(found)
            if (result.size == visited.size) return
        }
        result.clear()
    }

    /** How many [block] items the inventory and the wand's storage hold; an Infinidirt Wand counts as 999 dirt. */
    private fun countAvailable(wand: ItemStack, block: ItemStack): Int {
        var count = 0
        val dirt = block.`is`(Items.DIRT)
        for (stack in Minecraft.getInstance().player!!.inventory.nonEquipmentItems) {
            if (ItemStack.isSameItem(block, stack)) count += stack.count
            if (dirt && !stack.isEmpty && Utils.getSkyblockId(stack) == "INFINIDIRT_WAND") return 999
        }
        val extra = Utils.getExtraAttributes(wand) ?: return count
        val data = extra.getByteArray("builder's_wand_data").orElse(null) ?: return count
        try {
            val items = NbtIo.readCompressed(ByteArrayInputStream(data), NbtAccounter.unlimitedHeap()).getListOrEmpty("i")
            for (i in 0 until items.size) {
                val tag = items.getCompoundOrEmpty(i)
                val stored = LegacyItems.fromLegacyTag(tag)
                if (dirt && !stored.isEmpty && Utils.getSkyblockId(stored) == "INFINIDIRT_WAND") return 999
                // 1.8.9 compared the numeric item id only, so every variant of the item counted.
                if (tag.keySet().isNotEmpty() && !stored.isEmpty && stored.item == block.item) count += tag.getByteOr("Count", 0.toByte())
            }
        } catch (_: Exception) {
            return count
        }
        return count
    }
}
