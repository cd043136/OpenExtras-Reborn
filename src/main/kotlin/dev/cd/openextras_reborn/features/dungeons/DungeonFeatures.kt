package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.exceptions.InvalidPlayerNameException
import dev.cd.openextras_reborn.common.tracker.DungeonLootTracker
import dev.cd.openextras_reborn.common.tracker.GiantsTracker
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.ChatPacketReceivedEvent
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.LeftClickEvent
import dev.cd.openextras_reborn.event.PacketReceivedEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.EntitiesDestroyedEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.LivingDeathEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.dungeons.waterboard.WaterBoardSolver
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.service.ProfileStats
import dev.cd.openextras_reborn.skyblock.misc.GeneralFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.RateTracker
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket
import net.minecraft.network.protocol.game.VecDeltaCodec
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.util.regex.Pattern

/**
 * Dungeon run state (doors, blood room, boss, start time, current room) and the features around
 * it: the puzzle solvers (enabled when a run starts), the score-dependent portal colour, the blood
 * camp helper, hidden mage beams, the mimic message, fail sounds, splits floors and the loot,
 * frag and rate counters.
 *
 * Ported from OpenExtras features.dungeons.DungeonFeatures.
 */
object DungeonFeatures : ChatListener {
    @JvmField val CATA_XP_RATE_TRACKER: RateTracker = rateTracker("§3", "EXP Gained", "EXP / Hour")
    @JvmField val RUN_RATE_TRACKER: RateTracker = rateTracker("§a", "Runs Completed", "Runs / Hour")

    private val CIRCLED_NUMBERS = charArrayOf('❶', '❷', '❸', '❹', '❺', '❻', '❼', '❽', '❾', '❿')
    private val BOSS_ENTRY_MESSAGES = setOf(
        "[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.",
        "[BOSS] Scarf: This is where the journey ends for you, Adventurers.",
        "[BOSS] The Professor: I was burdened with terrible news recently...",
        "[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!",
        "[BOSS] Livid: Welcome, you arrive right on time. I am Livid, the Master of Shadows.",
        "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!",
        "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!",
    )

    /** The heads of the Watcher's own armor stands, which aren't blood mobs. */
    private val BLOOD_MOB_SKULL_TEXTURES = setOf(
        "ewogICJ0aW1lc3RhbXAiIDogMTYwMzE3NjQyODEzNSwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODNlZDRjZTIzOTMzZTY2ZTA0ZGYxNjA3MDY0NGY3NTk5ZWViNTUzMDdmN2VhZmU4ZDkyZjQwZmIzNTIwODYzYyIKICAgIH0KICB9Cn0=",
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjU2MTU5NWQ5Yzc0NTc3OTZjNzE5ZmFlNDYzYTIyMjcxY2JjMDFjZjEwODA5ZjVhNjRjY2IzZDZhZTdmOGY2In19fQ==",
        "eyJ0aW1lc3RhbXAiOjE1Njk1ODM2NDYxMTksInByb2ZpbGVJZCI6IjQxZDNhYmMyZDc0OTQwMGM5MDkwZDU0MzRkMDM4MzFiIiwicHJvZmlsZU5hbWUiOiJNZWdha2xvb24iLCJzaWduYXR1cmVSZXF1aXJlZCI6dHJ1ZSwidGV4dHVyZXMiOnsiU0tJTiI6eyJ1cmwiOiJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzgyYWRhMWM3ZmNjOGNmMzVkZWZlYjk0NGE0ZjhmZmE5YTlkMjYwNTYwZmM3ZjVmNTgyNmRlODA4NTQzNTk2N2MifX19",
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2FiNGM0ZDZlZTY5YmMyNGJiYTJiOGZhZjY3YjlmNzA0YTA2YjAxYWE5M2YzZWZhNmFlZjdhOTY5NmM0ZmVlZiJ9fX0=",
    )
    private val GHOST_PATTERN = Pattern.compile("☠ (?<name>\\w+) .*and became a ghost.")
    private val SCOREBOARD_SERVER_ROOM_PATTERN =
        Pattern.compile("(?<date>\\d{2}/\\d{2}/\\d{2})(?: (?<serverCode>[\\w\\d]+))?(?: (?<room>[\\d,-]+))?")
    private val CATACOMBS_XP_PATTERN = Pattern.compile("\\+(?<exp>[\\d,.]+) Catacombs Experience")
    private val ORUO_FAIL_PATTERN =
        Pattern.compile("^\\[STATUE] Oruo the Omniscient: \\w+ chose the wrong answer! I shall never forget this moment of misrememberance\\.")
    private val WITHER_DOOR_PATTERN = Pattern.compile("(?<player>\\w+) opened a WITHER door!")
    private val HIGHLIGHT_COLOR = Color(0, 255, 0, 80)

    /** Each floor's default splits: F1-F7, F7 in detail, then Kuudra. */
    private val FLOOR_SPLITS: List<List<KeyValueEntry>> = listOf(
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "You have proven yourself. You may pass.",
            "&dBonzo Entry" to "[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.",
            "&cStage One" to "[BOSS] Bonzo: Oh I'm dead!",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dScarf Entry" to "[BOSS] Scarf: This is where the journey ends for you, Adventurers.",
            "&cStage One" to "[BOSS] Scarf: Those toys are not strong enough I see.",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dProfessor Entry" to "[BOSS] The Professor: I was burdened with terrible news recently...",
            "&aStage 1" to "[BOSS] The Professor: Oh? You found my Guardians one weakness?",
            "&bStage 2" to "[BOSS] The Professor: I see. You have forced me to use my ultimate technique.",
            "&cStage 3" to "[BOSS] The Professor: What?! My Guardian power is unbeatable!",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dThorn Entry" to "[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dLivid Entry" to "[BOSS] Livid: Welcome, you arrive right on time. I am Livid, the Master of Shadows.",
            "&cKilled" to "Impossible! How did you figure out which one I was?!",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dSadan Entry" to "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!",
            "&aTerras" to "[BOSS] Sadan: ENOUGH!",
            "&cGiants" to "[BOSS] Sadan: You did it. I understand now, you have earned my respect.",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dBoss Entry" to "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!",
            "&aMaxor Kill" to "[BOSS] Storm: Pathetic Maxor, just like expected.",
            "&bStorm Kill" to "[BOSS] Goldor: Who dares trespass into my domain?",
            "&cGoldor Kill" to "[BOSS] Necron: You went further than any human before, congratulations.",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&2Blood Open" to "The BLOOD DOOR has been opened!",
            "&bBlood Clear" to "[BOSS] The Watcher: You have proven yourself. You may pass.",
            "&dBoss Entry" to "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!",
            "&5Maxor Kill" to "[BOSS] Storm: Pathetic Maxor, just like expected.",
            "&3Storm Kill" to "[BOSS] Goldor: Who dares trespass into my domain?",
            "&6Terminals" to "The Core entrance is opening!",
            "&6Goldor Kill" to "[BOSS] Necron: You went further than any human before, congratulations.",
            "&cNecron Kill" to "[BOSS] Necron: All this, for nothing...",
            "&4Cleared" to "EXTRA STATS",
        ),
        splits(
            "&dSupplies" to "[NPC] Elle: OMG! Great work collecting my supplies!",
            "&bBallista" to "[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!",
            "&cKuudra" to "[NPC] Elle: POW! SURELY THAT'S IT! I don't think he has any more in him!",
            "&aCleared" to "KUUDRA DOWN!",
        ),
    )

    private val mc: Minecraft = Minecraft.getInstance()

    /** Blood mobs being tracked by the blood camp helper, by entity id. */
    internal val bloodMobs = HashMap<Int, BloodMob>()

    /** The last player to open a wither door (their name tag gets highlighted). */
    @JvmField var lastDoorOpener = ""
    @JvmField var bloodOpened = false
    @JvmField var bloodCleared = false
    @JvmField var bloodClearTime = -1L
    @JvmField var bloodOpenTime = -1L
    @JvmField var doorCountAnnounced = false
    @JvmField var dungeonStartTime = 0L

    /** The room in the sidebar (e.g. "-60,-204"), or "" if it shows none. */
    @JvmField var currentRoomKey = ""
    @JvmField var bossEntered = false

    /** The colour the "Select all the X items" terminal asks for. */
    @JvmField var terminalColorTarget = 0
    private var lastTrappedChestTime = -1L
    private var lastBossKillTime = 0L
    var witherDoorsOpened = 0
        private set
    private var bloodOpenSeconds = 0
    private var bloodRoomPos: BlockPos? = null
    private var bloodRoomOutlineBlocks: Set<BlockPos>? = null
    private var bloodRoomFacing: Direction? = null
    private var mageClickTime = -1L
    private var mageClickLookVec: Vec3? = null
    private var mageClickOrigin: Vec3? = null
    private var mageBeamHitPos: Vec3? = null
    private var mageBeamHitTime = -1L

    val threeWeirdosSolver = ThreeWeirdosSolver()
    val blazeSolver = BlazeSolver()
    val quizSolver = QuizSolver()
    val waterBoardSolver = WaterBoardSolver()
    val creeperBeamsSolver = CreeperBeamsSolver()
    val teleportMazeSolver = TeleportMazeSolver()
    val ticTacToeSolver = TicTacToeSolver()
    val icePathSolver = IcePathSolver()
    val iceFillSolver = IceFillSolver()
    val arrowPuzzleSolver = ArrowPuzzleSolver()
    val boulderSolver = BoulderSolver()
    val solvers: List<PuzzleSolver> = listOf(
        threeWeirdosSolver, blazeSolver, quizSolver, waterBoardSolver, creeperBeamsSolver, teleportMazeSolver,
        ticTacToeSolver, icePathSolver, iceFillSolver, arrowPuzzleSolver, boulderSolver,
    )

    private var wasInDungeon = false
    private var tickCounter = 0
    var solversEnabled = false
        private set

    /** Set when a menu opens; the solvers are re-enabled once no screen is open. */
    @JvmField var pendingSolverCheck = false

    fun init() {
        ChatDispatcher.register(this)
        DungeonMapHud()
        DungeonLootHud()
        FragCounterHud()
        CryptCounterHud()
        CustomSplitsHud()
        BlazeHpHud()
        DungeonOverviewHud()
        SpiritBearTimerHud()
        ScoreEstimateHud()
        RunRatesHud()
        WitherDoorCounterHud()
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ -> boulderSolver.command.register(dispatcher) }
    }

    /** The sidebar's "Time Elapsed: 2m 05s" in seconds; 0 if missing or under a minute. */
    @JvmStatic
    fun getTimeElapsedSeconds(): Int {
        try {
            for (line in ScoreboardUtils.scoreboardLines) {
                val text = Utils.stripFormatting(line).replace(Regex("[^a-zA-Z0-9:]"), "")
                if (!text.contains("TimeElapsed:")) continue
                val parts = text.split("TimeElapsed:")[1].replace("s", "").split("m")
                return parts[0].toInt() * 60 + parts[1].toInt()
            }
        } catch (_: Exception) {
        }
        return 0
    }

    /** Replaces the custom splits with [floor]'s defaults: 1-7, 9 for F7 in detail, 10 for Kuudra. */
    @JvmStatic
    fun loadFloorSplits(floor: Int) {
        OerConfig.customSplitMessages.clear()
        when (floor) {
            10 -> OerConfig.customSplitMessages.addAll(FLOOR_SPLITS[8].map(::copy))
            9 -> OerConfig.customSplitMessages.addAll(FLOOR_SPLITS[7].map(::copy))
            in 1..7 -> OerConfig.customSplitMessages.addAll(FLOOR_SPLITS[floor - 1].map(::copy))
        }
        DungeonScoreCalculator.reloadSplits()
        ConfigManager.save()
    }

    fun enableSolvers() {
        disableSolvers()
        solversEnabled = true
        if (OerConfig.riddleSolver) threeWeirdosSolver.enable()
        if (OerConfig.blazeSolver) blazeSolver.enable()
        if (OerConfig.triviaSolver) quizSolver.enable()
        if (OerConfig.waterSolver) waterBoardSolver.enable()
        if (OerConfig.creeperSolver) creeperBeamsSolver.enable()
        if (OerConfig.teleportPadSolver) teleportMazeSolver.enable()
        if (OerConfig.ticTacToeSolver) ticTacToeSolver.enable()
        if (OerConfig.silverfishSolver) icePathSolver.enable()
        if (OerConfig.iceSolver) iceFillSolver.enable()
        if (OerConfig.arrowSolver) arrowPuzzleSolver.enable()
        if (OerConfig.boxSolver) boulderSolver.enable()
    }

    private fun disableSolvers() {
        solversEnabled = false
        solvers.forEach { it.disable() }
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        if (event.entity !== mc.player) return
        disableSolvers()
        solvers.forEach { it.solved = false }
        bloodMobs.clear()
    }

    /** Blood camp helper: follows the moves of the blood mobs' armor stands near the Watcher. */
    @SubscribeEvent
    fun onPacketReceived(event: PacketReceivedEvent) {
        val level = mc.level ?: return
        val player = mc.player ?: return
        if (!OerConfig.bloodCampHelper || !MiscFeatures.inDungeon || !bloodOpened || bloodCleared) return
        val roomPos = bloodRoomPos ?: return
        val packet = event.packet as? ClientboundMoveEntityPacket.PosRot ?: return
        val entity = packet.getEntity(level) as? ArmorStand ?: return
        if (entity.y < 71.5) return
        val texture = Utils.getSkullTexture(entity.getItemBySlot(EquipmentSlot.HEAD)) ?: return
        if (texture in BLOOD_MOB_SKULL_TEXTURES) return
        if (entity.blockPosition().distSqr(roomPos) > 900.0 || player.blockPosition().distSqr(roomPos) > 900.0) return
        val bloodMob = bloodMobs.getOrPut(entity.id) { BloodMob(entity) }
        bloodMob.addMovement(packet.positionDelta.decode(VecDeltaCodec()).endPosition())
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START) return
        val player = mc.player ?: return
        mc.level ?: return
        tickCounter++
        if (MiscFeatures.inDungeon && (OerConfig.showCryptsCounter || OerConfig.showScoreApproximation) && tickCounter % 10 == 0) {
            DungeonScoreCalculator.updateFloorAndSpeed()
        }
        if (tickCounter % 5 != 0) return
        if (tickCounter % 10 == 0) everyTenTicks(player.y)
        if (!MiscFeatures.inDungeon) return
        currentRoomKey = ""
        for (line in ScoreboardUtils.scoreboardLines) {
            val matcher = SCOREBOARD_SERVER_ROOM_PATTERN.matcher(line)
            if (matcher.find()) {
                currentRoomKey = matcher.group("room") ?: ""
                break
            }
        }
    }

    private fun everyTenTicks(playerY: Double) {
        if (OerConfig.showRunOverview && MiscFeatures.inDungeon && dungeonStartTime != 0L) {
            MiscFeatures.dungeonStats[0] = getTimeElapsedSeconds()
        }
        if (tickCounter % 20 == 0 && pendingSolverCheck) {
            if (!wasInDungeon && MiscFeatures.inDungeon) {
                wasInDungeon = true
                if (!solversEnabled) enableSolvers()
            }
            if (mc.gui.screen() == null) {
                pendingSolverCheck = false
                if (wasInDungeon) enableSolvers()
            }
        }
        if (OerConfig.hideMageBeams && mageClickTime != -1L && System.currentTimeMillis() - mageClickTime > 1000L) {
            mageClickOrigin = null
        }
        val portalScore = OerConfig.turnPortalGreen300Score && OerConfig.showScoreApproximation
        if (!(portalScore && !bossEntered) && !OerConfig.bloodCampHelper) return
        if (portalScore && bloodCleared) {
            if (bloodRoomPos != null && bloodRoomOutlineBlocks == null) findBloodRoomPortal()
            return
        }
        if (bloodOpened && playerY > 68.0 && playerY < 89.0) {
            val player = mc.player ?: return
            val watcher = mc.level?.entitiesForRendering()?.firstOrNull {
                it is ArmorStand && it.distanceToSqr(player) < 900.0 && it.name.legacyText.contains("§lThe Watcher")
            }
            if (watcher != null) bloodRoomPos = watcher.blockPosition()
        }
    }

    /** The portal out of the blood room, within 20 blocks of the Watcher, and which way it faces. */
    private fun findBloodRoomPortal() {
        val level = mc.level ?: return
        val roomPos = bloodRoomPos ?: return
        val blocks = HashSet<BlockPos>()
        var first: BlockPos? = null
        var facing: Direction? = null
        for (x in roomPos.x - 20 until roomPos.x + 20) {
            for (z in roomPos.z - 20 until roomPos.z + 20) {
                for (y in 69 until 75) {
                    val pos = BlockPos(x, y, z)
                    val state = level.getBlockState(pos)
                    if (!state.`is`(Blocks.NETHER_PORTAL)) continue
                    blocks.add(pos)
                    if (facing == null) {
                        facing = if (state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X) Direction.NORTH else Direction.WEST
                    }
                    if (first == null) first = pos
                }
            }
        }
        if (facing == null) return
        val offset = first!!.subtract(roomPos)
        if (facing == Direction.NORTH) {
            if (offset.z > 0) facing = Direction.SOUTH
        } else if (offset.x > 0) {
            facing = Direction.EAST
        }
        bloodRoomFacing = facing
        bloodRoomOutlineBlocks = blocks
    }

    /** A mage's click: where the beam starts and which way it goes. */
    @SubscribeEvent
    fun onLeftClick(event: LeftClickEvent) {
        if (!MiscFeatures.inDungeon || !OerConfig.hideMageBeams) return
        if (DungeonScoreCalculator.self?.className != "Mage") return
        val player = mc.player ?: return
        if (player.mainHandItem.isEmpty) return
        mageClickOrigin = Vec3(player.x, player.y, player.z)
        mageClickLookVec = player.lookAngle
        mageClickTime = System.currentTimeMillis()
        mageBeamHitTime = -1L
    }

    /**
     * Hide Mage Beams: other players' beams are hidden; a mage's own beam shows only for 200 ms
     * after its first spark near the click, within 0.75 blocks of the line it was fired along.
     */
    @SubscribeEvent
    fun onParticleSpawn(event: SpawnParticleEvent) {
        if (!MiscFeatures.inDungeon || !OerConfig.hideMageBeams) return
        val self = DungeonScoreCalculator.self ?: return
        if (event.type !== ParticleTypes.FIREWORK) return
        event.isCanceled = true
        if (self.className != "Mage") return
        val now = System.currentTimeMillis()
        val origin = mageClickOrigin
        if (origin != null && mageBeamHitTime == -1L) {
            val pos = Vec3(event.x, event.y, event.z)
            if (origin.distanceToSqr(pos) < 3.0) {
                mageClickOrigin = null
                mageBeamHitPos = pos
                mageBeamHitTime = now
            }
        }
        if (mageBeamHitTime == -1L || now - mageBeamHitTime >= 200L) return
        val hitPos = mageBeamHitPos ?: return
        val look = mageClickLookVec ?: return
        val distance = Vec3(event.x, event.y, event.z).subtract(hitPos).cross(look).length() / look.length()
        if (distance < 0.75) event.isCanceled = false
    }

    @SubscribeEvent
    fun onChatPacket(event: ChatPacketReceivedEvent) {
        val cleanText = Utils.stripFormatting(event.message.legacyText)
        if (cleanText in BOSS_ENTRY_MESSAGES) bossEntered = true
        if (cleanText == "[BOSS] The Watcher: You have proven yourself. You may pass.") {
            bloodCleared = true
            bloodClearTime = System.currentTimeMillis()
        }
        if (cleanText.startsWith(" ☠") && cleanText.endsWith(" reconnected") && cleanText.contains(mc.user.name)) {
            if (!solversEnabled) enableSolvers()
        }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!MiscFeatures.inDungeon) return
        if (OerConfig.copyFails && ORUO_FAIL_PATTERN.matcher(cleanText).find()) {
            playPling()
            MiscFeatures.dungeonStats[6]++
            Utils.copyToClipboard(cleanText, "Copied Fail to Clipboard")
        }
        if (OerConfig.showCustomSplits && OerConfig.editCustomSplitFloor <= 9) {
            DungeonScoreCalculator.onChatForSplits(event)
        }
        if (cleanText.contains("SKYTILS-DUNGEON-SCORE-MIMIC") || cleanText.contains("Mimic Killed!") || cleanText.contains("Mimic dead!")) {
            DungeonScoreCalculator.mimicKilled = true
            DungeonScoreCalculator.updateBonusScore()
        } else if (cleanText.contains("Blaze Puzzle Finished!") && !cleanText.contains(mc.player?.name?.string ?: "")) {
            DungeonScoreCalculator.pendingPuzzleRoom = true
            DungeonScoreCalculator.onPuzzleCompleted()
        }
        if (cleanText.contains(": Here, I found this map when I first entered the dungeon")) startRun()
        if (containsColon) return
        if (cleanText.contains("Starting in 4 seconds.")) {
            if (!solversEnabled) enableSolvers()
            if (OerConfig.cataExpTracker) {
                if (!CATA_XP_RATE_TRACKER.isActive) CATA_XP_RATE_TRACKER.reset()
                if (!RUN_RATE_TRACKER.isActive) RUN_RATE_TRACKER.reset()
            }
        }
        if (OerConfig.cataExpTracker && cleanText.contains("Catacombs Experience")) {
            val text = cleanText.trim()
            if (text.startsWith("+")) {
                val matcher = CATACOMBS_XP_PATTERN.matcher(text)
                if (matcher.find()) CATA_XP_RATE_TRACKER.addGain(matcher.group("exp").replace(",", "").toDouble())
            }
        }
        if (OerConfig.showItemCooldown && cleanText.contains("Used Guided Sheep!")) {
            GeneralFeatures.addAbilityCooldown(30.0, "Guided Sheep", true)
        }
        if (OerConfig.showDoorOpener || OerConfig.showRunOverview || OerConfig.showWitherDoors) {
            val matcher = WITHER_DOOR_PATTERN.matcher(cleanText)
            if (matcher.matches()) {
                witherDoorsOpened++
                lastDoorOpener = matcher.group("player")
                if (OerConfig.showRunOverview) {
                    val elapsed = getTimeElapsedSeconds()
                    MiscFeatures.dungeonStats[1] = witherDoorsOpened
                    ChatUtils.addMessage("§bIt has been $elapsed seconds")
                }
            }
        }
        if (cleanText.contains("Milestone")) {
            CIRCLED_NUMBERS.forEachIndexed { i, c -> if (cleanText.indexOf(c) != -1) MiscFeatures.dungeonStats[7] = i + 1 }
        }
        if (cleanText.contains("☠ Defeated ") && cleanText.contains("in ") && System.currentTimeMillis() - lastBossKillTime > 90000L) {
            onBossKilled(cleanText)
        }
        onBloodMessages(cleanText)
        val ghost = GHOST_PATTERN.matcher(cleanText)
        if (ghost.find()) {
            playPling()
            if (OerConfig.copyFails) Utils.copyToClipboard(cleanText, "Copied Fail to Clipboard")
            if (OerConfig.showScoreApproximation && DungeonScoreCalculator.deaths == 0) {
                var name = ghost.group("name")
                if (name == "You") name = mc.player?.name?.string ?: name
                Thread { checkFirstDeathSpirit(name) }.start()
            }
        }
        if (cleanText.contains("PUZZLE FAIL!")) {
            playPling()
            MiscFeatures.dungeonStats[6]++
            if (OerConfig.copyFails) Utils.copyToClipboard(cleanText, "Copied Fail to Clipboard")
        }
    }

    /** Mort's map message: a new run. */
    private fun startRun() {
        witherDoorsOpened = 0
        MiscFeatures.dungeonStats.fill(0)
        doorCountAnnounced = false
        bloodOpened = false
        bloodCleared = false
        bloodClearTime = -1L
        bloodOpenTime = -1L
        bloodRoomPos = null
        bloodRoomFacing = null
        bloodRoomOutlineBlocks = null
        dungeonStartTime = System.currentTimeMillis()
        DungeonScoreCalculator.reset()
        DelayedTask({
            DungeonScoreCalculator.partyMembers.clear()
            DungeonScoreCalculator.deadPlayers.clear()
            DungeonScoreCalculator.updatePartyMembers()
        }, 20)
    }

    /** "☠ Defeated Maxor in 01m 32s": loot counter, run rate, and prices if 10 minutes old. */
    private fun onBossKilled(text: String) {
        if (System.currentTimeMillis() - MiscFeatures.lastPriceDownloadTime > 600000L) {
            MiscFeatures.lastPriceDownloadTime = System.currentTimeMillis()
            Thread(ConfigManager::downloadPriceData).start()
        }
        lastBossKillTime = System.currentTimeMillis()
        val floor = MiscFeatures.currentFloor
        DungeonLootTracker.addLoot(floor, "Boss Kills", 1)
        RUN_RATE_TRACKER.addGain(1.0)
        if (floor.contains("M")) DungeonLootTracker.addLoot("F8", "$floor Kills", 1)
        val parts = text.split("in ")[1].split("s")[0].replace(" ", "").split("m")
        try {
            val seconds = parts[0].toInt() * 60 + parts[1].toInt()
            DungeonLootTracker.addLoot(floor, "Time Spent", seconds)
            if (floor.contains("M")) DungeonLootTracker.addLoot("F8", "Time Spent", seconds)
        } catch (_: Exception) {
        }
    }

    /** The door count at the end, the blood door opening, and the score's room counts after it. */
    private fun onBloodMessages(text: String) {
        if (text.contains("EXTRA STATS") && OerConfig.showRunOverview) {
            doorCountAnnounced = true
            ChatUtils.addMessage("§7Total Doors: $witherDoorsOpened")
            return
        }
        if (text.contains("The BLOOD DOOR has been opened!") ||
            (!bloodOpened && text.contains("[BOSS] The Watcher: Ah, you've finally arrived."))
        ) {
            bloodOpened = true
            bloodOpenSeconds = getTimeElapsedSeconds()
            bloodOpenTime = System.currentTimeMillis()
            GiantsTracker.addRun(bloodOpenSeconds)
            if (!bloodCleared || !bossEntered) DungeonScoreCalculator.updateSkillAndExploration()
        }
    }

    /** The first death costs one point less with a Legendary Spirit pet. */
    private fun checkFirstDeathSpirit(name: String) {
        val uuid = try {
            HypixelApi.fetchUuid(name)
        } catch (_: InvalidPlayerNameException) {
            ChatUtils.sendInfo("$name is nicked! Death counted as 2 point loss, although they may have a spirit pet.")
            DungeonScoreCalculator.firstDeathSpirit = false
            DungeonScoreCalculator.updateSkillScore()
            return
        }
        val pets = ProfileStats.petSummary(HypixelApi.fetchSelectedProfile(uuid), uuid) ?: return
        var spirit = false
        for (pet in pets) {
            if (pet.contains("Legendary Spirit")) {
                spirit = true
                ChatUtils.sendInfo("$name had a spirit pet! Death counted as 1 point loss.")
                break
            }
        }
        DungeonScoreCalculator.firstDeathSpirit = spirit
        DungeonScoreCalculator.updateSkillScore()
    }

    /** F4's Spirit Bear: its timer starts when the sea lantern appears. */
    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!OerConfig.spiritBearTimer || !MiscFeatures.inDungeon || !MiscFeatures.currentFloor.contains("4")) return
        if (currentRoomKey != "30,344") return
        if (event.pos.x != 7 || event.pos.y != 77 || event.pos.z != 34) return
        if (event.newState.`is`(Blocks.SEA_LANTERN)) SpiritBearTimerHud.spiritBearSpawnTime = System.currentTimeMillis()
    }

    /** The mimic is a baby zombie without armor. */
    @SubscribeEvent
    fun onLivingDeath(event: LivingDeathEvent) {
        if (!MiscFeatures.inDungeon || !OerConfig.showScoreApproximation || DungeonScoreCalculator.mimicKilled) return
        val zombie = event.entity as? Zombie ?: return
        if (!zombie.isBaby) return
        if (ARMOR_SLOTS.any { !zombie.getItemBySlot(it).isEmpty }) return
        onMimicKilled()
    }

    /** Opening a trapped chest on F6/F7 may release the mimic. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!MiscFeatures.inDungeon || DungeonScoreCalculator.floor < 6 || DungeonScoreCalculator.mimicKilled) return
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return
        val pos = event.pos ?: return
        val blockEntity = mc.level?.getBlockEntity(pos) ?: return
        if (blockEntity.blockState.`is`(Blocks.TRAPPED_CHEST)) lastTrappedChestTime = System.currentTimeMillis()
    }

    /** The mimic's name tag going away within 3 seconds of a trapped chest. */
    @SubscribeEvent
    fun onEntitiesDestroyed(event: EntitiesDestroyedEvent) {
        if (!MiscFeatures.inDungeon || DungeonScoreCalculator.floor < 6 || DungeonScoreCalculator.mimicKilled) return
        if (System.currentTimeMillis() - lastTrappedChestTime >= 3000L) return
        val level = mc.level ?: return
        for (id in event.entityIds) {
            val entity = level.getEntity(id)
            if (entity is ArmorStand && entity.name.legacyText.contains("Mimic")) {
                onMimicKilled()
                return
            }
        }
    }

    private fun onMimicKilled() {
        if (OerConfig.mimicKilledMessage && !DungeonScoreCalculator.mimicKilled) ChatUtils.queueCommand("/pc Mimic Killed!")
        DungeonScoreCalculator.mimicKilled = true
        DungeonScoreCalculator.updateBonusScore()
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        if (mc.level == null || mc.player == null || !MiscFeatures.inDungeon) return
        if ((OerConfig.turnPortalGreen300Score || OerConfig.changePortalColor) && OerConfig.showScoreApproximation && bloodCleared && !bossEntered) {
            renderPortalColor()
        }
        if (!OerConfig.bloodCampHelper || bloodCleared || !bloodOpened) return
        try {
            for (bloodMob in bloodMobs.values) {
                val pos = bloodMob.predictedPos ?: continue
                RenderUtils.drawBoxOutline(
                    AABB(pos.x - 0.4, pos.y + 0.8, pos.z - 0.4, pos.x + 0.4, pos.y + 0.75 + 0.9, pos.z + 0.4),
                    Color(OerConfig.bloodOutlineColor, true),
                )
                val secondsLeft = maxOf(0.0, (bloodMob.predictedSpawnTime - System.currentTimeMillis()) / 1000.0)
                RenderUtils.drawWorldTextWithShadow(pos.x, pos.y + 1.5, pos.z, "§a${secondsLeft}s", null)
                if (System.currentTimeMillis() - bloodMob.lastUpdateTime > 500L) bloodMob.predictedPos = null
            }
        } catch (_: ConcurrentModificationException) {
        }
    }

    /** The blood room's portal in green at 300 score, or in the chosen colour at 270. */
    private fun renderPortalColor() {
        val score = DungeonScoreCalculator.totalScore
        val color = when {
            OerConfig.turnPortalGreen300Score && score >= 300 -> HIGHLIGHT_COLOR
            OerConfig.changePortalColor && score >= 270 -> Color(OerConfig.portalColorSelection, true)
            else -> null
        } ?: return
        val facing = bloodRoomFacing ?: return
        bloodRoomOutlineBlocks?.forEach { RenderUtils.drawBlockFace(it, color, facing) }
    }

    private fun playPling() {
        mc.player?.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 0.2f)
    }

    private val ARMOR_SLOTS = arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)

    private fun splits(vararg entries: Pair<String, String>) = entries.map { KeyValueEntry(it.first, it.second) }

    private fun copy(entry: KeyValueEntry) = KeyValueEntry(entry.key, entry.value)

    /** "EXP Gained: 1,234", "EXP / Hour: 5,678", "Time Elapsed: 3m4s", in [color]. */
    private fun rateTracker(color: String, gainedLabel: String, rateLabel: String) = object : RateTracker() {
        override val displayText: String
            get() {
                val rate = perHourSamples.poll() ?: HudRenderable.NUMBER_FORMAT.format(perHour)
                return "$color$gainedLabel: $gainedText\n$color$rateLabel: $rate\n${color}Time Elapsed: $elapsedText"
            }
    }
}

/**
 * A blood mob's armor stand on its way down: its moves so far give where it will land and when.
 * The first four mobs of a run take 27 moves (in the first 32.5 seconds), the others 14.
 *
 * Ported from OpenExtras features.dungeons.BloodMob.
 */
internal class BloodMob(entity: Entity) {
    private val spawnIndex = DungeonFeatures.bloodMobs.size
    private val createdTime = System.currentTimeMillis()
    var lastUpdateTime = System.currentTimeMillis()
        private set
    var predictedSpawnTime = createdTime
        private set
    private val startPos = Vec3(entity.x, entity.y + 0.5, entity.z)
    var predictedPos: Vec3? = null
    private var totalMotion = Vec3.ZERO
    private var updateCount = 0

    /** [delta] in blocks (1.8.9's packets counted 1/32 blocks). */
    fun addMovement(delta: Vec3) {
        lastUpdateTime = System.currentTimeMillis()
        totalMotion = totalMotion.add(delta)
        updateCount++
        val moves = if (spawnIndex < 4 && System.currentTimeMillis() - DungeonFeatures.bloodOpenTime < 32500L) 27 else 14
        if (moves - updateCount <= 0) return
        predictedSpawnTime = createdTime + (lastUpdateTime - createdTime) / updateCount * moves + 100L
        predictedPos = Vec3(
            totalMotion.x / updateCount * moves,
            totalMotion.y / updateCount * moves,
            totalMotion.z / updateCount * moves,
        ).add(startPos)
    }
}
