package dev.cd.openextras_reborn.features

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.waypoint.CrystalNucleusWaypoint
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.service.HypixelApi
import dev.cd.openextras_reborn.service.MiningData
import dev.cd.openextras_reborn.service.ProfileSync
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.CameraType
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.SkullBlockEntity
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * A waypoint marker: a block, a beacon beam and a label with the distance. A [custom] one comes
 * from an editable list entry ([sourceEntry]) and may be switched off.
 *
 * Ported from OpenExtras features.Waypoint.
 */
class LabeledWaypoint private constructor(
    val x: Int,
    val y: Int,
    val z: Int,
    val label: String,
    private val timestamp: Long = 0L,
    private val type: Int = 0,
    private val chainIndex: Int = 0,
    val custom: Boolean = false,
    val enabled: Boolean = true,
    val sourceEntry: KeyValueEntry? = null,
) {
    /** A list entry: "x,y,z" (or "x y z"; 0 0 0 if it does not parse), named after the key. */
    constructor(entry: KeyValueEntry) : this(entry, coordsOf(entry.value))

    private constructor(entry: KeyValueEntry, coords: IntArray) : this(
        coords[0], coords[1], coords[2], "§b" + entry.key.replace("&", "§") + " ",
        custom = true, enabled = entry.isEnabled, sourceEntry = entry,
    )

    constructor(waypoint: dev.cd.openextras_reborn.common.data.waypoint.Waypoint) :
        this(waypoint.x, waypoint.y, waypoint.z, "§b" + waypoint.waypointName + " ")

    constructor(pos: BlockPos, label: String) : this(pos.x, pos.y, pos.z, label)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LabeledWaypoint) return false
        return timestamp == other.timestamp && x == other.x && y == other.y && z == other.z && type == other.type && chainIndex == other.chainIndex
    }

    override fun hashCode(): Int = java.util.Objects.hash(timestamp, x, y, z, type, chainIndex)

    companion object {
        /** A burrow from the profile's `griffin.burrows`: start, mob or treasure, and its place in the chain of 4. */
        fun burrow(json: JsonElement): LabeledWaypoint {
            val o = json.asJsonObject
            val type = o.get("type").asInt
            val chain = o.get("chain").asInt
            val kind = when (type) {
                0 -> "§aStart"
                1 -> "§cMob"
                else -> "§6Treasure"
            }
            return LabeledWaypoint(
                o.get("x").asInt, o.get("y").asInt, o.get("z").asInt,
                "$kind, §bPosition: ${chain + 1}/4 §b- ",
                o.get("ts").asLong, type, chain,
            )
        }

        private fun coordsOf(value: String?): IntArray = try {
            val parts = if (value!!.contains(",")) value.split(",", limit = 3) else value.split(" ", limit = 3)
            intArrayOf(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        } catch (_: Exception) {
            intArrayOf(0, 0, 0)
        }
    }
}

/**
 * Waypoints in the world: Diana burrows from the profile API (refreshed every 160 seconds in the
 * Hub, with Allow Diana Refresh), the Dwarven Mines locations (or, for 60 seconds, the one a
 * commission, Fallen Star or Powder Ghast names), the Spider's Den relics (one disappears when
 * its skull is clicked), the Crystal Hollows waypoints, and the treasure hunter's spot.
 *
 * Ported from OpenExtras features.WaypointFeatures.
 */
object WaypointFeatures {
    private val COMMISSION_LOCATION_PATTERN = Pattern.compile("Go to (?<location>(.)+) \\(or talk to Garry\\)")
    private val FALLEN_STAR_PATTERN = Pattern.compile("A Fallen Star has crashed at (?<location>(.)+)! Nearby ore and Powder drops are amplified!")
    private val POWDER_GHAST_PATTERN = Pattern.compile("Find the Powder Ghast near the (?<location>(.)+)!")
    private const val SPIDER_RELIC_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNmYwY2YxM2NiYjM2OGFmOWNlZTEyMzI5NzlhMTRiODRlNmViZjIyYzEzYjE0MjdmOTMxNmQ5NzRiY2UifX19"

    /** Crystal nucleus locations whose crystal was found: Jungle Temple, Mines of Divan, Lost Precursor City, Khazad-dûm, Fairy Grotto, Goblin Queen's Den. */
    private val CRYSTAL_LOCATIONS = arrayOf("Jungle Temple", "Mines of Divan", "Lost Precursor City", "Khazad-dûm", "Fairy Grotto", "Goblin Queen's Den")

    private val mc: Minecraft get() = Minecraft.getInstance()

    var inHub = false
        private set
    var inMiningArea = false
        private set
    var burrowFetchPending = false
    var lastBurrowFetchTime = 0L
    var lastBurrowSearchTime = 0L
    private var lastApiRequestTime = 0L
    private var tickCounter = 0
    private var showingEventWaypoint = false
    private var partialTicks = 0f

    var burrowWaypoints: MutableSet<LabeledWaypoint> = HashSet()
    var crystalHollowWaypoints: MutableSet<LabeledWaypoint> = newConcurrentSet()
    val dwarvenMinesWaypoints: MutableSet<LabeledWaypoint> = newConcurrentSet()
    val spiderDenWaypoints: MutableSet<LabeledWaypoint> = newConcurrentSet()
    private val eventWaypoints = HashSet<LabeledWaypoint>()

    private fun <T> newConcurrentSet(): MutableSet<T> = Collections.newSetFromMap(ConcurrentHashMap())

    fun init() {
        // 1.8.9 drew the refresh timer after the experience or jump bar. The bar's background is
        // drawn at level 0 too, unlike the level number.
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.INFO_BAR,
            Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "diana_refresh_timer"),
        ) { graphics, _ -> drawRefreshTimer(graphics) }
    }

    /** Rebuilds the Crystal Hollows waypoints from the list in the settings, keeping only custom, enabled ones. */
    fun reloadCrystalHollowWaypoints() {
        crystalHollowWaypoints.clear()
        OerConfig.hollowWaypoints.forEach { crystalHollowWaypoints.add(LabeledWaypoint(it)) }
        crystalHollowWaypoints = crystalHollowWaypoints.filterTo(newConcurrentSet()) { it.custom && it.enabled }
    }

    /** Marks each crystal whose nucleus location is in the Crystal Hollows list as found. */
    fun markFoundCrystals() {
        for (entry in OerConfig.hollowWaypoints) {
            val index = CRYSTAL_LOCATIONS.indexOfFirst { entry.key.contains(it) }
            if (index >= 0) MiningData.crystalsFound[index] = true
        }
    }

    /** Puts the Crystal Hollows list back to the nucleus locations alone. */
    fun resetCrystalHollowWaypoints() {
        val entries = ArrayList<KeyValueEntry>()
        for (location in CrystalNucleusWaypoint.entries) {
            val entry = KeyValueEntry(location)
            entries.add(entry)
            crystalHollowWaypoints.add(LabeledWaypoint(entry))
        }
        crystalHollowWaypoints = crystalHollowWaypoints.filterTo(newConcurrentSet()) { it.custom && it.enabled }
        OerConfig.hollowWaypoints = entries
    }

    /** The Dwarven Mines and Spider's Den markers from their lists. */
    fun reloadAreaWaypoints() {
        dwarvenMinesWaypoints.clear()
        PersistentValues.mineWaypoints.forEach { if (it != null) dwarvenMinesWaypoints.add(LabeledWaypoint(it)) }
        spiderDenWaypoints.clear()
        OerConfig.spiderDenWaypoints.forEach { spiderDenWaypoints.add(LabeledWaypoint(it)) }
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START) return
        tickCounter++
        inHub = LocationTracker.onSkyblock && LocationTracker.currentIsland == SkyblockIsland.THE_HUB
        inMiningArea = LocationTracker.currentIsland == SkyblockIsland.DWARVEN_MINES ||
            LocationTracker.currentIsland == SkyblockIsland.CRYSTAL_HOLLOWS ||
            LocationTracker.currentIsland == SkyblockIsland.MINESHAFT
        if (tickCounter % 20 != 0 || !OerConfig.allowDianaRefresh || !inHub) return
        val now = System.currentTimeMillis()
        if (lastApiRequestTime == 0L) lastApiRequestTime = now
        if (lastBurrowFetchTime == 0L) lastBurrowFetchTime = now
        if (now - lastBurrowFetchTime > 160000L && now - lastApiRequestTime > 15000L && !burrowFetchPending) {
            lastApiRequestTime = now
            OpenExtrasReborn.runAsync(::fetchBurrows)
            return
        }
        if (burrowFetchPending || now - lastBurrowSearchTime <= 60000L) return
        if (lastBurrowSearchTime == 0L) {
            lastBurrowSearchTime = now
            return
        }
        lastBurrowSearchTime = now
        val count = burrowWaypoints.size
        ChatUtils.sendInfo("Searching for burrows...")
        DelayedTask({
            if (count != 0) ChatUtils.sendInfo("$count burrows registered") else ChatUtils.sendError(NO_BURROWS)
        }, 50)
    }

    private const val NO_BURROWS = "Hypixel API does not have any more burrows. Swap lobbies or wait for burrows to update."

    private fun fetchBurrows() {
        ProfileSync.loadProfileData(HypixelApi.fetchUuid(mc.user.name))
    }

    /** The profile's burrows, while Allow Diana Refresh is on (see [ProfileSync.loadProfileData]). */
    fun loadDianaBurrows(profile: JsonObject, uuid: String) {
        if (!OerConfig.allowDianaRefresh) {
            burrowFetchPending = false
            return
        }
        val now = System.currentTimeMillis()
        val burrows = HashSet<LabeledWaypoint>()
        val member = profile.getAsJsonObject("members").getAsJsonObject(uuid)
        val griffin = member.getAsJsonObject("griffin")
        if (griffin == null || !griffin.has("burrows")) {
            if (inHub) ChatUtils.sendError("Player does not have burrows object? Maybe wrong profile!")
            burrowFetchPending = false
            return
        }
        griffin.getAsJsonArray("burrows").forEach { burrows.add(LabeledWaypoint.burrow(it)) }
        val lastSave = member.get("last_save").asLong
        if (now - lastSave > 200000L) {
            lastBurrowFetchTime = now - 145000L
            lastBurrowSearchTime = now - 145000L
            burrowWaypoints = burrows
        } else if (lastSave != lastBurrowFetchTime && inHub) {
            ChatUtils.sendInfo("Searching for burrows...")
            DelayedTask({
                ChatUtils.sendInfo("${burrows.size} burrows registered")
                burrowWaypoints = burrows
                lastBurrowFetchTime = lastSave
                lastBurrowSearchTime = lastSave
            }, 40)
        }
        burrowFetchPending = false
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        mc.level ?: return
        partialTicks = event.partialTicks
        val viewer = mc.cameraEntity ?: return
        val pos = viewer.getPosition(partialTicks)
        val color = Color(OerConfig.waypointsColor, true)
        if (OerConfig.allowDianaRefresh && burrowWaypoints.isNotEmpty() && inHub) renderWaypoints(burrowWaypoints, pos, viewer, color)
        if (OerConfig.showAreaWaypoints && LocationTracker.onSkyblock && LocationTracker.areaName == "Dwarven Mines" && !showingEventWaypoint) {
            renderWaypoints(dwarvenMinesWaypoints, pos, viewer, color)
        }
        if (OerConfig.showTargetWaypoints && showingEventWaypoint && eventWaypoints.isNotEmpty()) renderWaypoints(eventWaypoints, pos, viewer, color)
        if (OerConfig.showSpiderDenWaypoints && LocationTracker.currentIsland == SkyblockIsland.SPIDERS_DEN) {
            renderWaypoints(spiderDenWaypoints, pos, viewer, color)
        }
        if (OerConfig.showCrystalHollowWaypoints && LocationTracker.areaName.contains("Crystal Hollow")) {
            renderWaypoints(crystalHollowWaypoints, pos, viewer, color)
        }
        MiscFeatures.treasureLocation?.let { renderWaypoint(LabeledWaypoint(it), pos, viewer, color) }
    }

    private fun drawRefreshTimer(graphics: GuiGraphicsExtractor) {
        if (!OerConfig.allowDianaRefresh || !OerConfig.showRefreshDuration || !inHub) return
        var left = (160000L - System.currentTimeMillis() + lastBurrowFetchTime).toInt()
        if (left > 60000) left = (60000L - System.currentTimeMillis() + lastBurrowSearchTime).toInt()
        val text = "Time to Refresh: " + Utils.formatDuration(maxOf(left, 0))
        LegacyGui.drawString(graphics, text, mc.window.guiScaledWidth / 2.0f - mc.font.width(text) / 2.0f, 0.0f, Color.green.rgb)
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        if (event.entity !== mc.player) return
        DelayedTask({
            inHub = false
            showingEventWaypoint = false
            if (!OerConfig.saveWaypointsAcrossInstances) {
                OerConfig.hollowWaypoints.clear()
                crystalHollowWaypoints.clear()
                for (location in CrystalNucleusWaypoint.entries) {
                    val entry = KeyValueEntry(location)
                    OerConfig.hollowWaypoints.add(entry)
                    crystalHollowWaypoints.add(LabeledWaypoint(entry))
                }
                crystalHollowWaypoints = crystalHollowWaypoints.filterTo(newConcurrentSet()) { it.custom && it.enabled }
                MiningData.crystalsFound.fill(false)
            } else {
                markFoundCrystals()
            }
            MiningData.currentCommission.reset()
        }, 40)
    }

    @SubscribeEvent
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type == 2.toByte()) return
        val text = TextCompat.formattedText(event.message)
        if (OerConfig.allowDianaRefresh && !text.contains(":")) {
            val cleanText = Utils.stripFormatting(text)
            if (cleanText.startsWith("You dug out a Griffin Burrow") || cleanText.contains("You finished the")) {
                popNearbyWaypoint(burrowWaypoints)
                if (burrowWaypoints.isEmpty()) {
                    val now = System.currentTimeMillis()
                    if (now - lastBurrowFetchTime < 120000L) {
                        ChatUtils.sendInfo("Searching for burrows...")
                        lastBurrowSearchTime = now
                        DelayedTask({ ChatUtils.sendError(NO_BURROWS) }, 50)
                    } else if (!burrowFetchPending) {
                        lastApiRequestTime = now
                        OpenExtrasReborn.runAsync(::fetchBurrows)
                    }
                }
            }
        }
        if (text.contains(":")) return
        for (pattern in arrayOf(COMMISSION_LOCATION_PATTERN, FALLEN_STAR_PATTERN, POWDER_GHAST_PATTERN)) {
            // The commission is matched on the stripped text, the other two on the raw text.
            val subject = if (pattern === COMMISSION_LOCATION_PATTERN) Utils.stripFormatting(text) else text
            val matcher = pattern.matcher(subject)
            if (matcher.find()) showEventWaypoint(matcher.group("location"))
        }
    }

    /** Clicking a Spider's Den relic skull takes its waypoint (and list entry) away. */
    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!OerConfig.showSpiderDenWaypoints) return
        val pos = event.pos ?: return
        val state = event.world.getBlockState(pos)
        if (!state.`is`(Blocks.PLAYER_HEAD) && !state.`is`(Blocks.PLAYER_WALL_HEAD)) return
        val skull = event.world.getBlockEntity(pos) as? SkullBlockEntity ?: return
        val textures = skull.ownerProfile?.partialProfile()?.properties()?.get("textures") ?: return
        if (textures.none { it.value().contains(SPIDER_RELIC_TEXTURE) }) return
        val waypoint = popNearbyWaypoint(spiderDenWaypoints) ?: return
        if (waypoint.sourceEntry != null) {
            OerConfig.spiderDenWaypoints.remove(waypoint.sourceEntry)
            ConfigManager.save()
        }
    }

    /** Takes out the first waypoint within 5 blocks of the player. */
    private fun popNearbyWaypoint(waypoints: MutableSet<LabeledWaypoint>): LabeledWaypoint? {
        val player = mc.player ?: return null
        val position = player.position()
        for (waypoint in HashSet(waypoints)) {
            if (Vec3(waypoint.x.toDouble(), waypoint.y.toDouble(), waypoint.z.toDouble()).distanceTo(position) < 5.0) {
                waypoints.remove(waypoint)
                return waypoint
            }
        }
        return null
    }

    /** Shows the Dwarven Mines waypoints naming [location] alone for 60 seconds. */
    private fun showEventWaypoint(location: String) {
        eventWaypoints.clear()
        for (entry in PersistentValues.mineWaypoints) {
            if (entry == null || !Utils.stripFormatting(entry.key.replace("&", "§")).contains(location)) continue
            showingEventWaypoint = true
            DelayedTask({ showingEventWaypoint = false }, 1200)
            eventWaypoints.add(LabeledWaypoint(entry))
        }
    }

    /** A single marker at [pos] labelled [text], during a world render. */
    fun renderWaypointAt(pos: BlockPos, text: String) {
        val viewer = mc.cameraEntity ?: return
        renderWaypoint(LabeledWaypoint(pos, text), viewer.getPosition(partialTicks), viewer, Color(OerConfig.waypointsColor, true))
    }

    fun renderWaypoint(waypoint: LabeledWaypoint, pos: Vec3, viewer: Entity, color: Color) = renderWaypoints(listOf(waypoint), pos, viewer, color)

    fun renderWaypoints(waypoints: Collection<LabeledWaypoint>, pos: Vec3, viewer: Entity, color: Color) {
        try {
            val view = MarkerView(viewer, pos, partialTicks)
            for (w in waypoints) drawMarker(view, w.x, w.y, w.z, w.label, true, color.rgb, false)
        } catch (_: Exception) {
        }
    }

    /** Where the markers are seen from: the viewer at [pos], 4 blocks back in third person. */
    class MarkerView(val viewer: Entity, val pos: Vec3, val partialTicks: Float) {
        val yaw = Mth.wrapDegrees(viewer.yRot)
        val look: Vec3 = viewer.lookAngle
        val sign = if (Minecraft.getInstance().options.cameraType == CameraType.THIRD_PERSON_FRONT) -1 else 1
        val eye: Vec3 = Vec3(pos.x, pos.y + viewer.eyeHeight, pos.z).let {
            if (Minecraft.getInstance().options.cameraType != CameraType.FIRST_PERSON) it.subtract(look.scale(4.0 * sign)) else it
        }
    }

    /**
     * A waypoint marker: the block, a beacon beam past 5 blocks, and above it [label] (when within
     * 20 blocks, or, if [labelWhenLooking], when looked at within 12°) with the distance in green,
     * yellow (100+) or red (250+). The label keeps its size with distance (from 12 blocks) and is
     * pulled in to the render distance. Nothing is drawn behind the viewer.
     */
    fun drawMarker(view: MarkerView, x: Int, y: Int, z: Int, label: String, labelWhenLooking: Boolean, color: Int, seeThrough: Boolean) {
        val baseDistance = 12.0
        val pos = view.pos
        val tx = x + 0.5
        val ty = y + 3.5
        val tz = z + 0.5
        var dx = (tx - pos.x).toFloat()
        var dy = (ty - pos.y).toFloat()
        var dz = (tz - pos.z).toFloat()
        val eye = view.eye
        val facing = ((tx - eye.x) * view.look.x + (ty - eye.y) * view.look.y + (tz - eye.z) * view.look.z) * view.sign
        if (facing < 0.0) return
        val distance = sqrt((dx * dx + dy * dy + dz * dz).toDouble())
        val distanceAbove = sqrt((dx * dx + (dy - 1f) * (dy - 1f) + dz * dz).toDouble())
        val block = BlockPos(x, y, z)
        if (distance > 5.0) {
            if (seeThrough) RenderUtils.drawBeaconBeamNoDepth(block, color, view.partialTicks) else RenderUtils.drawBeaconBeam(block, color, view.partialTicks)
        }
        if (seeThrough) RenderUtils.drawFilledBlockNoDepth(block, color) else RenderUtils.drawFilledBlock(block, color)
        var scale = 1.0f
        if (distance > baseDistance) {
            val renderDistance = mc.options.renderDistance().get() * 16.0
            if (distance > renderDistance) {
                scale = (renderDistance / baseDistance).toFloat()
                val ratio = (renderDistance / distance).toFloat()
                dx *= ratio
                dy *= ratio
                dy += view.viewer.eyeHeight * (1.0f - ratio)
                dz *= ratio
            } else {
                scale = (distance / baseDistance).toFloat()
            }
        }
        var text = ""
        var labelScale = 1.0f
        if (distanceAbove > 20.0) {
            val angle = Math.toDegrees(atan(-dx / (if (dz == 0f) 0.001f else dz).toDouble())).toFloat().let {
                if (dz < 0f) (if (dx < 0f) it + 180f else it - 180f) else it
            }
            val lookingYaw = abs(Mth.wrapDegrees(angle - view.yaw)) < 12.0f
            val pitch = Math.toDegrees(asin(-dy / (if (distance == 0.0) 1.0E-5 else distance))).toFloat()
            if (labelWhenLooking && lookingYaw && abs(pitch - view.viewer.xRot) < 12.0f) text = label
        } else {
            text = label
            labelScale = 1.4f
        }
        text += when {
            distance < 100.0 -> "§a"
            distance < 250.0 -> "§e"
            else -> "§c"
        }
        text += "(" + distance.roundToLong() + "m)"
        if (distance > 5.0) RenderUtils.drawWaypointLabel(pos.x + dx, pos.y + dy, pos.z + dz, text, scale * 1.2f * labelScale)
    }
}
