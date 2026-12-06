package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.tracker.DianaTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.burrow.BurrowGuessSolver
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.PacketReceivedEvent
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import dev.cd.openextras_reborn.skyblock.misc.Mayor
import dev.cd.openextras_reborn.skyblock.misc.MayorTracker
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.world.entity.animal.golem.AbstractGolem
import net.minecraft.world.item.BlockItem
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/**
 * Diana: the Ancestral Spade's particle trail is recorded and fitted to guess the burrow, shown
 * as a waypoint with the nearest known hub warp (warps are learnt from the Hub Warps menu); Gaia
 * Construct hit stages are counted for Show Red Gaias.
 *
 * Ported from OpenExtras skyblock.skills.combat.DianaHelper.
 */
object DianaHelper : SlowTickListener {
    /** Config bit → (warp name, warp position). */
    private val WARPS: Map<Int, Pair<String, BlockPos>> = linkedMapOf(
        1 to ("hub" to BlockPos(-3, 70, -70)),
        2 to ("castle" to BlockPos(-250, 130, 45)),
        4 to ("da" to BlockPos(91, 75, 173)),
        8 to ("museum" to BlockPos(-76, 76, 80)),
        16 to ("wizard_tower" to BlockPos(42, 122, 69)),
    )

    /** Gaia Construct → hits since its last red phase, for the iron golem model. */
    val golemStages = HashMap<AbstractGolem, Int>()

    /** The warp closest to the guess, if closer than the player; "/warp" target of the warp key. */
    @Volatile var nearestWarp: String? = null
    private var nearestWarpDistance = 0.0

    private var particleTrail = ArrayList<Vec3>()
    private var trailStart: Vec3? = null
    private var trailOffsets = ArrayList<DoubleArray>()
    private var spadeUseTime = -1L
    private var lastParticleTime = -1L
    private var spadeUsePos: BlockPos? = null
    private var predicted = false
    private var inHubWarpsMenu = false

    fun init() {
        TickDispatcher.register(this)
        MythosHud()
    }

    private fun active() = OerConfig.showDianaWaypoint && MayorTracker.currentMayor == Mayor.DIANA &&
        LocationTracker.onSkyblock && LocationTracker.currentIsland == SkyblockIsland.THE_HUB

    /** 1.8.9's `Entity.getPosition()`: the block half a block above the feet. */
    private fun legacyBlockPos(x: Double, y: Double, z: Double) = BlockPos.containing(x, y + 0.5, z)

    fun findNearestWarp() {
        val player = Minecraft.getInstance().player ?: return
        if (Minecraft.getInstance().level == null) return
        val guess = BurrowGuessSolver.burrowGuess ?: return
        var closest = legacyBlockPos(player.x, player.y, player.z).distToLowCornerSqr(guess[0], guess[1], guess[2])
        var warp: String? = null
        for ((bit, entry) in WARPS) {
            if (OerConfig.hubWarps and bit != bit) continue
            val distance = entry.second.distToLowCornerSqr(guess[0], guess[1], guess[2])
            if (distance < closest) {
                closest = distance
                warp = entry.first
            }
        }
        nearestWarpDistance = closest
        nearestWarp = warp
    }

    /**
     * After the spade: 1.8 seconds later (or 0.75 with Faster Diana Waypoint, then again at 1.8)
     * the trail is fitted once it has at least 11 points.
     */
    override fun onTick() {
        if (!active() || spadeUseTime == -1L) return
        val elapsed = System.currentTimeMillis() - spadeUseTime
        if ((!OerConfig.fasterDianaWaypoint || predicted) && elapsed > 1800L) {
            if (trailOffsets.isEmpty()) {
                spadeUseTime = -1L
                ChatUtils.sendError("Unable to predict burrow point. Try again.")
                return
            }
            if (trailOffsets.size < 11) return
            BurrowGuessSolver.solveFromParticles(trailOffsets, true)
            spadeUseTime = -1L
        } else if (OerConfig.fasterDianaWaypoint && !predicted && elapsed > 750L) {
            if (trailOffsets.isEmpty()) {
                spadeUseTime = -1L
                ChatUtils.sendError("Unable to predict burrow point. Try again.")
                return
            }
            predicted = true
            BurrowGuessSolver.solveFromParticles(trailOffsets, true)
        }
        if (OerConfig.dianaWaypointWarp && OerConfig.hubWarps == 0) {
            ChatUtils.sendInfo("Make sure you open §3/warp -> hub§a to get updated quick warp points!")
        }
    }

    @SubscribeEvent
    fun onOpenWindow(event: OpenWindowEvent) {
        inHubWarpsMenu = LocationTracker.onSkyblock && event.guiId == "minecraft:chest" &&
            Utils.stripFormatting(TextCompat.formattedText(event.title)).contains("Hub Warps")
    }

    /** A warp head saying "Click to warp!" is unlocked: its bit is added to the known warps. */
    @SubscribeEvent
    fun onSetSlot(event: SetSlotEvent) {
        if (event.slot !in 0..53 || !inHubWarpsMenu) return
        val stack = event.stack
        if (stack.isEmpty || (stack.item as? BlockItem)?.block !is AbstractSkullBlock) return
        var unlocked = false
        var bit = 0
        for (line in Utils.getLore(stack)) {
            val text = Utils.stripFormatting(line)
            if (text.contains("Click to warp!")) unlocked = true
            if (text.contains("/warp ")) {
                for ((key, entry) in WARPS) if (text.contains(entry.first)) bit = key
            }
        }
        if (unlocked && OerConfig.hubWarps and bit == 0) {
            OerConfig.hubWarps = OerConfig.hubWarps or bit
            ConfigManager.save()
        }
    }

    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        if (OerConfig.showRedGaias && MayorTracker.currentMayor == Mayor.DIANA &&
            event.soundName == "block.anvil.land" && event.sound.volume == 0.8f
        ) {
            onGaiaHit(event.sound.pitch > 1.0f)
        }
    }

    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (event.entityPlayer !== player || !OerConfig.showDianaWaypoint || MayorTracker.currentMayor != Mayor.DIANA) return
        if (!LocationTracker.onSkyblock && LocationTracker.currentIsland != SkyblockIsland.THE_HUB) return
        val held = player.mainHandItem
        if (held.isEmpty || Utils.getSkyblockId(held) != "ANCESTRAL_SPADE") return
        particleTrail = ArrayList()
        trailStart = null
        spadeUseTime = System.currentTimeMillis()
        lastParticleTime = spadeUseTime
        spadeUsePos = legacyBlockPos(player.x, player.y, player.z)
        predicted = false
        nearestWarp = null
        nearestWarpDistance = 0.0
        trailOffsets = ArrayList()
        BurrowGuessSolver.burrowGuess = null
        BurrowGuessSolver.requestDianaLookup()
    }

    /** The guess, labelled with the warp to use when the warp is closer than the player. */
    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val player = Minecraft.getInstance().player ?: return
        if (Minecraft.getInstance().level == null || MayorTracker.currentMayor != Mayor.DIANA) return
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_HUB || !OerConfig.showDianaWaypoint) return
        val guess = BurrowGuessSolver.burrowGuess ?: return
        val pos = BlockPos.containing(guess[0], guess[1], guess[2])
        val distance = player.distanceToSqr(Vec3.atCenterOf(pos))
        if (distance <= 16.0) return
        var text = "§3[OE] §aGuess "
        val warp = nearestWarp
        if (OerConfig.dianaWaypointWarp && warp != null && distance > nearestWarpDistance) text += "§7[$warp] "
        WaypointFeatures.renderWaypointAt(pos, text)
    }

    /**
     * The spade's trail: dripping lava pairs within 1.9 seconds of the spade, each within 0.4
     * seconds and 4 blocks of the last. The first must be near the player; the one near where the
     * spade was used is the start the offsets are taken from.
     */
    @SubscribeEvent
    fun onPacketReceived(event: PacketReceivedEvent) {
        val player = Minecraft.getInstance().player ?: return
        if (!OerConfig.showDianaWaypoint || !LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_HUB) return
        val packet = event.packet as? ClientboundLevelParticlesPacket ?: return
        val now = System.currentTimeMillis()
        if (now - spadeUseTime > 1900L || now - lastParticleTime > 800L) return
        if (packet.particle().type != ParticleTypes.DRIPPING_LAVA || packet.count() != 2) return
        if (packet.xDist() != 0f || packet.yDist() != 0f || packet.zDist() != 0f) return
        val vec = Vec3(packet.x(), packet.y(), packet.z())
        val usePos = spadeUsePos
        if (trailStart == null && usePos != null && usePos.distToLowCornerSqr(vec.x, vec.y, vec.z) < 16.0) {
            trailStart = vec
            BurrowGuessSolver.offset = doubleArrayOf(vec.x, vec.y, vec.z)
        }
        if (particleTrail.isNotEmpty()) {
            if (now - lastParticleTime > 400L) return
            val start = trailStart ?: return
            val gap = particleTrail.last().distanceTo(vec)
            if (gap < 4.0 && gap != 0.0) {
                trailOffsets.add(doubleArrayOf(vec.x - start.x, vec.y - start.y, vec.z - start.z))
                particleTrail.add(vec)
                lastParticleTime = now
            }
        } else if (legacyBlockPos(player.x, player.y, player.z).distToLowCornerSqr(vec.x, vec.y, vec.z) < 8.0) {
            particleTrail.add(vec)
            lastParticleTime = now
        }
    }

    /**
     * An anvil sound near a Gaia Construct: a low one counts a hit on every Gaia golem within 10
     * blocks, a high one (the red phase) resets them.
     */
    private fun onGaiaHit(reset: Boolean) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val level = mc.level ?: return
        val box = AABB(player.x - 10.0, player.y - 10.0, player.z - 10.0, player.x + 10.0, player.y + 10.0, player.z + 10.0)
        for (golem in level.getEntitiesOfClass(AbstractGolem::class.java, box)) {
            val stands = Utils.getArmorStandsAbove(golem) ?: continue
            if (stands.none { it.name.string.contains("Gaia") }) continue
            if (reset) {
                golemStages.computeIfPresent(golem) { _, _ -> 0 }
            } else {
                golemStages[golem] = (golemStages[golem] ?: 0) + 1
            }
        }
    }
}

/**
 * Mythos Tracker: Diana mob kills, coins, feathers and the rare drops, in the hub and on the
 * Private Island.
 *
 * Ported from OpenExtras skyblock.skills.combat.MythosHud.
 */
class MythosHud : HudElement("Mythos Tracker", 0.289f, 0.344f) {
    override fun getHeight(): Int {
        var lines = 0
        if (OerConfig.showMythosCounter) lines += 11
        if (OerConfig.showsRareMythosDrops) lines += 9
        return lineHeightsOf(lines)
    }

    override fun getWidth() = mc.font.width("Crowns of Greed: 10,000")
    override fun isEnabled() = OerConfig.showMythosCounter || OerConfig.showsRareMythosDrops
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.THE_HUB || island == SkyblockIsland.PRIVATE_ISLAND

    private fun row(color: Int, label: String, count: Int) = drawRow(color, label, formatCompact(count.toLong()))

    override fun render() {
        currentRow = 0
        val t = DianaTracker
        if (OerConfig.showMythosCounter) {
            row(4762527, "Minos Kills:", t.totalMobs)
            row(16237352, "Coins Gained:", t.coins)
            row(12306373, "Feathers Found:", t.griffinFeathers)
            row(10283126, "Souvenirs:", t.washedUpSouvenirs)
            row(12403716, "Crowns of Greed:", t.crownsOfGreed)
            row(3373219, "Minos Hunters:", t.minosHunters)
            row(6909312, "Siamese Lynxes:", t.siameseLynxes)
            row(8952555, "Gaia Constructs:", t.gaiaConstructs)
            row(13213470, "Minotaurs:", t.minotaurs)
            row(16408415, "Minos Champ:", t.minosChampions)
            row(14359066, "Minos Inquis:", t.minosInquisitors)
        }
        if (OerConfig.showsRareMythosDrops) {
            row(6185059, "Ancient Claws:", t.ancientClaws)
            row(12105912, "Enchanted Iron:", t.enchantedIron)
            row(16448605, "Enchanted Gold:", t.enchantedGold)
            row(11939829, "Antique Remedies:", t.antiqueRemedies)
            row(14387712, "Tiger Plushies:", t.tigerPlushies)
            row(1831497, "Turtle Shelmets:", t.turtleShelmets)
            row(9685248, "Daedalus Sticks:", t.daedalusSticks)
            row(16071669, "Minos Relics:", t.minosRelics)
            row(13172864, "Chimeras:", t.chimeraBooks)
        }
    }

    override fun renderPreview() = render()
}
