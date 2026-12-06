package dev.cd.openextras_reborn.skyblock.skills.mining

import dev.cd.openextras_reborn.command.CRYSTAL_WAYPOINT_PREFIX
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.MiningEvent
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.ChatPacketPostEvent
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.LabeledWaypoint
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.service.MiningData
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ActionBarListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.item.MinecartItem
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.util.Objects
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.min

/**
 * Crystal Hollows and Dwarven Mines helpers: the treasure chest lock-picking helper (the crit
 * particles marked and counted per chest), the metal detector solver, breadcrumbs, treasure loot,
 * powder rates from the tab list, the precursor parts left, the mining pass, shared and parsed
 * crystal waypoints, automatic crystal waypoints, and the gemstone, power scroll, blocks walked
 * and Divan chamber tooltips.
 *
 * Ported from OpenExtras skyblock.skills.mining.MiningFeatures.
 */
object MiningFeatures : ActionBarListener, TickListener {
    val PRECURSOR_PARTS = listOf(
        "Electron Transmitter", "FTX 3070", "Robotron Reflector", "Superlite Motor", "Control Switch", "Synthetic Heart",
    )

    private val POWDER_RECEIVED_PATTERN = Pattern.compile("You received \\+(?<amount>\\d+) (?<type>\\w+) Powder")
    private val COORDS_PATTERN = Pattern.compile(
        "(?<xCoord>[-\\d]{1,4})(?:[\\s/,y:]+)(?<yCoord>[-\\d]{1,4})(?:[\\s/,z:]+)(?<zCoord>[-\\d]{1,4})",
    )
    private val CHAT_MESSAGE_PATTERN = Pattern.compile(
        "^(?:(?<channel>[^>]*) > )?(?<rank>\\[\\w+\\+*] )?(?<name>[a-zA-Z0-9_]*)[^: ]*: (?<text>.*)",
    )
    private val TREASURE_DISTANCE_PATTERN = Pattern.compile("§3§lTREASURE: §b(?<distance>[0-9,.]+)m")
    private val PRECURSOR_PART_PATTERN = Pattern.compile(
        "\\[NPC] Professor Robot: Thanks for bringing me the (?<part>[\\w\\s]+)! Bring me \\d more components to fix the giant!",
    )
    private val GEM_SLOT_PATTERN = Pattern.compile("§(?<tier>[0-9a-f])\\[§[0-9a-f](?<symbol>.)§\\1]")
    private val POWDER_LOOT_PATTERN = Pattern.compile("§[0-9a-f](?<amount>\\d+) (?<name>§[0-9a-f](?:Mithril|Gemstone) Powder)")
    private val GEM_SLOT_TYPES = setOf("UNIVERSAL", "COMBAT", "DEFENSIVE", "MINING", "OFFENSIVE")

    /** Sound tolerance of the metal detector: (0.05)². */
    private const val DISTANCE_TOLERANCE = 0.0025000000000000005

    private val RED = Color(0x70FF0000, true)
    private val GREEN = Color(0x7000FF00, true)

    private val mc: Minecraft get() = Minecraft.getInstance()

    /** The crystal waypoints before the last parse, for `/crystalwaypoint undolastparse`. */
    var hollowWaypoints: MutableList<KeyValueEntry> = ArrayList(OerConfig.hollowWaypoints)

    val mithrilTracker = PowderRateTracker("§3", "Mithril")
    val gemstoneTracker = PowderRateTracker("§d", "Gemstone")
    val glaciteTracker = PowderRateTracker("§b", "Glacite")

    /** Treasure chest loot, newest last, for the Treasure Loot Display. */
    val treasureLoot = ArrayList<String>()

    /** Blocks the metal detector's pings agree on. */
    val metalDetectorCandidates = HashSet<BlockPos>()
    var metalDetectorSolvedPos: BlockPos? = null
    var metalDetectorPingedDistance = 0.0
    var lastMetalDetectorSolveTime = -1L
    var lastMoveTime = -1L
        private set

    private var lastMetalDetectorPing = -1L
    private var metalDetectorPingPos: Vec3? = Vec3.ZERO
    private var tickCounter = 0
    private var breadcrumbs: MutableSet<Breadcrumb> = HashSet()

    // Ordered like OpenExtras's set, which compared by creation time: the lock-picking helper
    // only looks at the first unvisited particle.
    private var treasureParticles: MutableSet<TreasureParticle> = LinkedHashSet()
    private val chestCounters = LinkedHashSet<ChestCounter>()
    private var lastParticleTime = -1L
    private var lastTreasureParticle: TreasureParticle? = null

    fun init() {
        ChatDispatcher.register(this)
        TickDispatcher.register(this)
        HollowsMapHud()
        MiningPassHud()
        PowderTrackerHud()
        MetalDetectorHud()
        PrecursorPartsHud()
        TreasureLootHud()
    }

    /** Treasure and loot chests in the Crystal Hollows: their items, powder summed by type. */
    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!OerConfig.treasureLootDisplay || LocationTracker.areaName != "Crystal Hollows") return
        val screen = event.screen as? ContainerScreen ?: return
        val name = screen.title.legacyText
        if (!name.contains("Treasure Chest") && !name.contains("Loot Chest")) return
        val loot = HashMap<String, Int>()
        for (i in 0 until min(27, event.items.size)) {
            val item = event.items[i]
            if (item.isEmpty) continue
            val displayName = item.hoverName.legacyText
            val matcher = POWDER_LOOT_PATTERN.matcher(displayName)
            if (matcher.find()) {
                loot.merge(matcher.group("name"), matcher.group("amount").toInt(), Int::plus)
            } else {
                loot.merge(displayName, item.count, Int::plus)
            }
        }
        loot.forEach { (name, count) -> treasureLoot.add("§9" + HudRenderable.NUMBER_FORMAT.format(count.toLong()) + "x " + name) }
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        if (event.entity !== mc.player) return
        treasureParticles.clear()
        chestCounters.clear()
        breadcrumbs.clear()
        metalDetectorCandidates.clear()
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onItemTooltip(event: ItemTooltipEvent) {
        try {
            val stack = event.itemStack
            if (stack.isEmpty) return
            val offset = if (mc.options.advancedItemTooltips) 3 else 1
            val tooltip = event.toolTip
            fun add(line: String) = tooltip.add(tooltip.size - offset, line)
            val extra = Utils.getExtraAttributes(stack)
            if (OerConfig.showBlocksWalked && extra != null && extra.contains("blocks_walked")) {
                add("§dBlocks Walked: §3" + HudRenderable.NUMBER_FORMAT.format(extra.getIntOr("blocks_walked", 0).toLong()))
            }
            if (OerConfig.showPowerScrollBuffs && extra != null && extra.contains("power_ability_scroll")) {
                val type = GemstoneType.byId(extra.getStringOr("power_ability_scroll", ""))
                if (type != null && type.statBonus.isNotEmpty()) {
                    add(type.color.toString() + type.displayName + " Power Scroll §7(" + type.statBonus + "§7)")
                }
            }
            if (OerConfig.showGemstoneBuffs && extra != null && extra.contains("gems")) {
                val gems = extra.getCompoundOrEmpty("gems")
                if (gems.keySet().isNotEmpty()) {
                    if (!LegacyInput.isShiftKeyDown()) {
                        add("§3[Hold Shift to Show Gemstones]")
                    } else {
                        add("§3Gemstones:")
                        addGemstoneLines(tooltip, gems, ::add)
                    }
                }
            }
            if (OerConfig.showGemstoneChambers && extra != null) {
                val id = Utils.getSkyblockId(stack)
                if (id.contains("DIVAN") && (id.contains("HELMET") || id.contains("CHESTPLATE") || id.contains("LEGGINGS") || id.contains("BOOTS"))) {
                    val chambers = when {
                        extra.contains("gemstone_slots") -> extra.getIntOr("gemstone_slots", 0)
                        extra.contains("gems") -> extra.getCompoundOrEmpty("gems").getListOrEmpty("unlocked_slots").size
                        else -> 0
                    }
                    add("§a * $chambers§d/§65 §5Chambers")
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * One line per gem in [gems], struck through when the tooltip's slot for it is empty (tier 0)
     * or no slot of the tooltip matches it.
     */
    private fun addGemstoneLines(tooltip: List<String>, gems: net.minecraft.nbt.CompoundTag, add: (String) -> Unit) {
        val slots = ArrayList<StoredGemstone>()
        for (line in tooltip.toList()) {
            val matcher = GEM_SLOT_PATTERN.matcher(line)
            while (matcher.find()) {
                val type = GemstoneType.bySymbol(matcher.group("symbol")) ?: continue
                slots.add(StoredGemstone(type).apply { parseTier(matcher.group("tier")) })
            }
        }
        for (key in gems.keySet()) {
            var type: GemstoneType? = null
            val quality = gems.getStringOr(key, "")
            for (slotType in GEM_SLOT_TYPES) {
                if (type != null) break
                type = if (key.contains(slotType) && !key.contains("gem")) {
                    GemstoneType.byId(gems.getStringOr(key + "_gem", ""))
                } else {
                    GemstoneType.byId(key)
                }
            }
            if (type == null) continue
            var state = 0
            for (slot in slots) {
                if (!slot.matched && slot.name.contains(type.displayName)) {
                    state = if (slot.tier == 0) 2 else 1
                    slot.matched = true
                    break
                }
            }
            val line = type.color.toString() + " - " + capitalizeWords(quality.lowercase()) + " " + type.displayName
            add(if (state == 1) line else "§7§m" + Utils.stripFormatting(line))
        }
    }

    /** Commons Lang's `WordUtils.capitalize`: the first letter after each space upper-cased. */
    private fun capitalizeWords(text: String): String {
        val out = StringBuilder(text.length)
        var start = true
        for (c in text) {
            out.append(if (start) c.titlecaseChar() else c)
            start = c.isWhitespace()
        }
        return out.toString()
    }

    /** Crit particles near a chest are the lock's next click; they are hidden and marked instead. */
    @SubscribeEvent
    fun onSpawnParticle(event: SpawnParticleEvent) {
        if (!OerConfig.treasureChestHelper || LocationTracker.areaName != "Crystal Hollows" || event.type != ParticleTypes.CRIT) return
        val level = mc.level ?: return
        event.isCanceled = true
        var chest: ChestBlockEntity? = null
        val hit = mc.hitResult
        if (hit is BlockHitResult && hit.type == HitResult.Type.BLOCK) {
            chest = level.getBlockEntity(hit.blockPos) as? ChestBlockEntity
        }
        if (chest == null) chest = chestNear(event.x, event.y, event.z, 20.0)
        if (chest == null) return
        val particle = TreasureParticle(event.x, event.y, event.z, chest)
        val sinceSound = System.currentTimeMillis() - lastParticleTime
        if (sinceSound in 151L..599L) lastTreasureParticle?.let { treasureParticles.remove(TreasureParticle(it)) }
        lastTreasureParticle = particle
        treasureParticles.add(particle)
    }

    /** A loaded chest whose centre is closer than √[maxDistanceSq] to the point. */
    private fun chestNear(x: Double, y: Double, z: Double, maxDistanceSq: Double): ChestBlockEntity? {
        val level = mc.level ?: return null
        val center = BlockPos.containing(x, y, z)
        val reach = Math.ceil(Math.sqrt(maxDistanceSq)).toInt()
        for (pos in BlockPos.betweenClosed(center.offset(-reach, -reach, -reach), center.offset(reach, reach, reach))) {
            val chest = level.getBlockEntity(pos) as? ChestBlockEntity ?: continue
            if (distanceSq(chest, x, y, z) < maxDistanceSq) return chest
        }
        return null
    }

    /** 1.8.9's `TileEntity.getDistanceSq`: to the block's centre. */
    private fun distanceSq(chest: ChestBlockEntity, x: Double, y: Double, z: Double): Double {
        val dx = chest.blockPos.x + 0.5 - x
        val dy = chest.blockPos.y + 0.5 - y
        val dz = chest.blockPos.z + 0.5 - z
        return dx * dx + dy * dy + dz * dz
    }

    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        val area = LocationTracker.areaName
        val volume = event.sound.volume
        val pitch = event.sound.pitch
        if (OerConfig.muteWindChanges && (area == "Dwarven Mines" || area == "Crystal Hollows") &&
            event.soundName == "block.note_block.pling" && (volume == 0.8f || volume == 8.0f)
        ) {
            event.isCanceled = true
        }
        if (area != "Crystal Hollows") return
        val player = mc.player ?: return
        if (OerConfig.metalDetectorLocator && event.soundName == "block.note_block.harp" && volume == 1.0f) {
            lastMetalDetectorPing = System.currentTimeMillis()
            metalDetectorPingPos = player.position()
        }
        if (OerConfig.treasureChestHelper && treasureParticles.isNotEmpty()) {
            if (event.soundName == "entity.villager.no" && pitch == 1.0f && volume == 1.0f) {
                resetNearbyChestCounter(false)
            } else if (event.soundName == "entity.experience_orb.pickup" && volume == 1.0f && pitch == 1.0f) {
                onLockClick()
            }
        }
        // TODO(port): 1.8.9 sent this pitch as 132/63; check the modern client still reports it unclamped.
        if (OerConfig.wormNotifier && event.soundName == "entity.spider.step" && volume == 1.0f && pitch == 2.0952382f) {
            HudManager.showWarningTitle("Worm Spawned!", 3)
        }
    }

    /**
     * A correct lock click: the particle looked at (the first unvisited one, if within √35 and
     * near the chest aimed at), or else the unvisited one closest to the look line, counts for
     * its chest.
     */
    private fun onLockClick() {
        lastParticleTime = System.currentTimeMillis()
        val player = mc.player ?: return
        val hit = mc.hitResult
        val look = player.lookAngle
        val eye = Vec3(player.x, player.y + player.eyeHeight, player.z)
        var clicked: TreasureParticle? = null
        var found = false
        for (particle in treasureParticles) {
            if (particle.visited) continue
            if (eye.distanceToSqr(particle.pos) >= 35.0) break
            if (hit is BlockHitResult && hit.type == HitResult.Type.BLOCK) {
                val target = Vec3(hit.blockPos.x + 0.5, hit.blockPos.y.toDouble(), hit.blockPos.z + 0.5)
                if (particle.pos.distanceToSqr(target) < 3.0 && offLookLine(particle, eye, look) < 0.15) {
                    found = true
                    clicked = particle
                    particle.markVisited()
                }
                break
            }
            if (offLookLine(particle, eye, look) < 0.15) {
                found = true
                clicked = particle
                particle.markVisited()
            }
            break
        }
        if (!found) {
            var closest: TreasureParticle? = null
            var best = 1.0
            for (particle in treasureParticles) {
                if (particle.visited) continue
                val distance = offLookLine(particle, eye, look)
                if (distance < best) {
                    closest = particle
                    best = distance
                }
            }
            if (closest != null) {
                clicked = closest
                closest.markVisited()
            }
        }
        if (clicked != null) {
            for (counter in chestCounters) {
                if (counter.chest == clicked.chest) {
                    counter.count = min(5, counter.count + 1)
                    return
                }
            }
            chestCounters.add(ChestCounter(clicked.chest))
        } else if (hit is BlockHitResult && hit.type == HitResult.Type.BLOCK) {
            val chest = mc.level?.getBlockEntity(hit.blockPos) as? ChestBlockEntity ?: return
            chestCounters.add(ChestCounter(chest))
        }
    }

    /** Distance of the particle from the look line through [eye]. */
    private fun offLookLine(particle: TreasureParticle, eye: Vec3, look: Vec3): Double =
        particle.pos.subtract(eye).cross(look).length() / look.length()

    @SubscribeEvent
    fun onChatPacketPost(event: ChatPacketPostEvent) {
        if (event.type == 2.toByte() || LocationTracker.areaName != "Crystal Hollows") return
        val unformatted = event.message.string
        if (unformatted.contains("You found") && unformatted.contains("Metal Detector")) {
            metalDetectorCandidates.clear()
            metalDetectorSolvedPos = null
        }
        val cleanText = Utils.stripFormatting(event.message.legacyText)
        if (OerConfig.showAutomatonParts && cleanText.startsWith("[NPC] Professor Robot:")) {
            if (!cleanText.contains("You've brought me all of the components!") &&
                !cleanText.contains("I think Automatons nearby are built with similar components. Find them and bring them to me!")
            ) {
                val matcher = PRECURSOR_PART_PATTERN.matcher(cleanText)
                if (matcher.find() && OerConfig.precursorComponents.remove(matcher.group("part"))) ConfigManager.save()
            } else {
                OerConfig.precursorComponents.clear()
                OerConfig.precursorComponents.addAll(PRECURSOR_PARTS)
                ConfigManager.save()
            }
        }
        if (cleanText == "You purchased a new pass for 10,000 Coins") {
            OerConfig.miningPass = System.currentTimeMillis()
            ConfigManager.save()
        }
        if (OerConfig.autoRenewMiningPass && cleanText == "Click here to purchase a new 6 hour pass for 10,000 Coins") {
            ChatUtils.queueCommand("/purchasecrystallhollowspass")
        }
        if (cleanText == "You uncovered a treasure chest!") {
            MiningTracker.addChestFound()
        } else if (cleanText == "You have successfully picked the lock on this chest!") {
            MiningTracker.addChestOpened()
        }
        val chat = CHAT_MESSAGE_PATTERN.matcher(cleanText)
        if (chat.find() && onPlayerChat(cleanText, chat.group("channel"), chat.group("name"), chat.group("text"))) return
        val powder = POWDER_RECEIVED_PATTERN.matcher(cleanText)
        if (!cleanText.contains(":") && powder.find()) {
            var amount = powder.group("amount").toInt()
            val events = MiningData.currentCommission
            if (events.eventActive && events.currentEvent == MiningEvent.POWDER) amount *= 2
            MiningTracker.addPowder(powder.group("type") == "Mithril", amount)
            ConfigManager.save()
        }
        if (OerConfig.treasureChestHelper && cleanText == "You have successfully picked the lock on this chest!") {
            resetNearbyChestCounter(true)
            lastTreasureParticle = null
        }
    }

    /**
     * A player's chat line: shared crystal waypoints are added (or offered), and with Parse All
     * Waypoints any coordinates are offered as a waypoint. Returns whether the packet is done with.
     */
    private fun onPlayerChat(cleanText: String, channel: String?, name: String, message: String): Boolean {
        if (name == mc.player?.name?.string) {
            if (cleanText.contains(CRYSTAL_WAYPOINT_PREFIX)) ChatUtils.sendInfo("You sent your current custom waypoints!")
            return true
        }
        if (!OerConfig.ignoreWaypointParseMessages && cleanText.contains(CRYSTAL_WAYPOINT_PREFIX)) {
            if (!message.startsWith(CRYSTAL_WAYPOINT_PREFIX)) return false
            val text = message.substring(CRYSTAL_WAYPOINT_PREFIX.length)
            if (!OerConfig.addParsedCrystalHollowsWaypoints) {
                ChatUtils.addMessage(
                    TextCompat.fromLegacy(dev.cd.openextras_reborn.OpenExtrasReborn.CHAT_PREFIX + " §eClick Here§a to import waypoints.")
                        .withStyle { it.withClickEvent(ClickEvent.RunCommand("crystalwaypoint parse $text")) },
                )
                return false
            }
            if (OerConfig.autoParsePartyMessages && channel != "Party") return true
            try {
                hollowWaypoints = ArrayList(OerConfig.hollowWaypoints)
                val added = StringBuilder()
                var count = 0
                if (text.contains("\\n")) {
                    for (part in text.split("\\n")) {
                        val entry = KeyValueEntry.parse(part) ?: continue
                        addParsedWaypoint(entry)
                        added.append(" §b- ").append(entry.key).append("\n")
                        count++
                    }
                    added.setLength(added.length - 1)
                } else {
                    val entry = KeyValueEntry.parse(text) ?: return true
                    addParsedWaypoint(entry)
                    added.append(" §b- ").append(entry.key)
                    count++
                }
                ChatUtils.addMessage(
                    TextCompat.fromLegacy("§aAdded $count Waypoints: §8(Hover)")
                        .withStyle { it.withHoverEvent(HoverEvent.ShowText(TextCompat.fromLegacy(added.toString()))) },
                )
                ChatUtils.addMessage(
                    TextCompat.fromLegacy("§eClick Here §ato remove these points.")
                        .withStyle { it.withClickEvent(ClickEvent.RunCommand("crystalwaypoint undolastparse")) },
                )
                ConfigManager.save()
            } catch (_: Exception) {
                ChatUtils.sendError("Unable to automatically add waypoints. An error occurred.")
            }
            return false
        }
        if (OerConfig.parseAllWaypoints) {
            val coords = COORDS_PATTERN.matcher(message)
            if (coords.find()) {
                try {
                    val text = coords.group("xCoord").toInt().toString() + "," + coords.group("yCoord").toInt() + "," + coords.group("zCoord").toInt()
                    ChatUtils.addMessage(
                        TextCompat.fromLegacy(dev.cd.openextras_reborn.OpenExtrasReborn.CHAT_PREFIX + "§eClick Here to add a waypoint at: " + text)
                            .withStyle { it.withClickEvent(ClickEvent.RunCommand("crystalwaypoint create $text")) },
                    )
                } catch (_: Exception) {
                }
            }
        }
        return false
    }

    /** A shared waypoint replaces the custom one of the same name. */
    private fun addParsedWaypoint(entry: KeyValueEntry) {
        if (OerConfig.hollowWaypoints.removeIf { it.key == entry.key }) {
            WaypointFeatures.crystalHollowWaypoints.removeIf { it.custom && it.sourceEntry?.key == entry.key }
        }
        WaypointFeatures.crystalHollowWaypoints.add(LabeledWaypoint(entry))
        OerConfig.hollowWaypoints.add(entry)
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val player = mc.player ?: return
        if (mc.level == null) return
        if (OerConfig.metalDetectorLocator && OerConfig.showMetalDetectorWaypoint) {
            metalDetectorSolvedPos?.let { WaypointFeatures.renderWaypointAt(it.below(), "§6Treasure") }
        }
        if (OerConfig.showBreadcrumbsInHollows && LocationTracker.areaName == "Crystal Hollows") {
            if (OerConfig.editBreadcrumbDelay == 0 && isMoving()) breadcrumbs.add(Breadcrumb(player.x, player.y, player.z))
            val color = Color(OerConfig.breadcrumbsColor, true)
            for (crumb in breadcrumbs) {
                if (crumb.distanceSqTo(player.x, player.y, player.z) >= 2200.0) continue
                if (OerConfig.useFootstepParticles) {
                    // TODO(port): 1.8.9 drew a footstep particle here; 26.3 has none, so a flat grey print stands in.
                    RenderUtils.drawFilledBox(AABB(crumb.x - 0.25, crumb.y + 0.1, crumb.z - 0.25, crumb.x + 0.25, crumb.y + 0.11, crumb.z + 0.25), FOOTSTEP)
                } else {
                    RenderUtils.drawFilledBox(AABB(crumb.x - 0.1, crumb.y + 0.1, crumb.z - 0.1, crumb.x + 0.1, crumb.y + 0.3, crumb.z + 0.1), color)
                }
            }
        }
        if (OerConfig.treasureChestHelper && LocationTracker.areaName == "Crystal Hollows") {
            for (particle in treasureParticles) {
                val box = AABB(particle.x - 0.06, particle.y - 0.06, particle.z - 0.06, particle.x + 0.06, particle.y + 0.06, particle.z + 0.06)
                RenderUtils.drawFilledBox(box, if (particle.visited) GREEN else RED)
            }
            for (counter in chestCounters) {
                val pos = counter.chest.blockPos
                RenderUtils.drawWorldText(pos.x + 0.5, pos.y + 0.25, pos.z + 0.5, "§a" + counter.count + " §b/ §65")
            }
        }
    }

    private val FOOTSTEP = Color(200, 200, 200, 200)

    private fun isMoving(): Boolean {
        val motion = mc.player?.deltaMovement ?: return false
        return motion.x != 0.0 || abs(motion.y) >= 0.2 || motion.z != 0.0
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START) return
        val player = mc.player ?: return
        if (mc.level == null) return
        val now = System.currentTimeMillis()
        val moving = isMoving()
        if (moving) lastMoveTime = now
        if (OerConfig.showMetalDetectorWaypoint && !LocationTracker.subLocation.contains("Mines of Divan")) metalDetectorSolvedPos = null
        if (!OerConfig.showBreadcrumbsInHollows && !OerConfig.treasureChestHelper) return
        val delay = OerConfig.editBreadcrumbDelay
        if (treasureParticles.isNotEmpty()) {
            treasureParticles = treasureParticles.filterTo(LinkedHashSet()) { now - it.lastUpdateTime <= 200L }
        }
        val last = lastTreasureParticle
        if (treasureParticles.isEmpty() && last != null && now - lastParticleTime > 150L) {
            treasureParticles.add(TreasureParticle(last))
            lastParticleTime = now
        }
        if (chestCounters.isNotEmpty() && chestCounters.removeIf { distanceSq(it.chest, player.x, player.y, player.z) > 250.0 }) {
            lastTreasureParticle = null
        }
        tickCounter++
        if (delay != 0 || breadcrumbs.isNotEmpty()) {
            val crumbs = HashSet(breadcrumbs)
            if (delay != 0 && moving && tickCounter % delay == 0) crumbs.add(Breadcrumb(player.x, player.y, player.z))
            val lifetime = OerConfig.editBreadcrumbRemoveTime * 1000L
            if (lifetime != 0L && tickCounter % 5 == 0) crumbs.removeIf { now - it.createdTime > lifetime }
            breadcrumbs = crumbs
        }
    }

    /** The metal detector's action bar distance: blocks at that distance from where it pinged. */
    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (LocationTracker.areaName != "Crystal Hollows" || !OerConfig.metalDetectorLocator) return
        val matcher = TREASURE_DISTANCE_PATTERN.matcher(formattedText)
        if (!matcher.find()) return
        val now = System.currentTimeMillis()
        if (now - lastMetalDetectorPing > 1000L) return
        val from = metalDetectorPingPos ?: return
        try {
            if (metalDetectorSolvedPos != null || now - lastMoveTime < 1000L) return
            val distance = matcher.group("distance").toDouble()
            metalDetectorPingedDistance = distance
            val blocks = findBlocksAtDistance(distance, from.x, from.y, from.z)
            metalDetectorPingPos = null
            if (blocks.isEmpty()) return
            if (metalDetectorCandidates.isEmpty()) metalDetectorCandidates.addAll(blocks) else metalDetectorCandidates.retainAll(blocks)
            lastMetalDetectorSolveTime = now
            if (metalDetectorCandidates.size == 1) metalDetectorSolvedPos = metalDetectorCandidates.first()
        } catch (_: Exception) {
        }
    }

    /** Buying a mining pass from the minecart in a menu starts its timer. */
    @SubscribeEvent
    fun onMouseInputPost(event: GuiScreenEvent.MouseInputEvent.Post) {
        if (!OerConfig.showMiningPassDuration) return
        val screen = event.gui as? AbstractContainerScreen<*> ?: return
        val slot = (screen as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
        if (!slot.hasItem() || slot.item.item !is MinecartItem) return
        if (Utils.getLore(slot.item).any { it.contains("Click to purchase!") }) {
            OerConfig.miningPass = System.currentTimeMillis()
            ConfigManager.save()
        }
    }

    /** Sneak right-clicking with the metal detector starts over. */
    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val player = mc.player ?: return
        if (!OerConfig.metalDetectorLocator) return
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR && event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return
        val held = player.mainHandItem
        if (held.isEmpty) return
        if (Utils.getSkyblockId(held) == "DWARVEN_METAL_DETECTOR" && mc.options.keyShift.isDown) {
            metalDetectorCandidates.clear()
            metalDetectorSolvedPos = null
        }
    }

    /** Entering a crystal's area adds its waypoint where the player stands (once, if none has its name). */
    override fun onTick() {
        if (!OerConfig.autoAddMiningWaypoints || LocationTracker.areaName != "Crystal Hollows") return
        val subLocation = LocationTracker.subLocation
        val found = MiningData.crystalsFound
        val index = CRYSTAL_AREAS.indices.firstOrNull { !found[it] && subLocation.contains(CRYSTAL_AREAS[it]) } ?: return
        val area = CRYSTAL_AREAS[index]
        found[index] = true
        if (OerConfig.hollowWaypoints.any { it.key.contains(area) }) return
        val player = mc.player ?: return
        val pos = BlockPos.containing(player.x, player.y + 0.5, player.z).below()
        val entry = KeyValueEntry(area, pos.x.toString() + "," + pos.y + "," + pos.z)
        ChatUtils.sendInfo("Automatically Added $area Waypoint")
        ChatUtils.addMessage(
            TextCompat.fromLegacy("§eClick Here§a to set the $area waypoint at your current location.")
                .withStyle { it.withClickEvent(ClickEvent.RunCommand("crystalwaypoint $area")) },
        )
        OerConfig.hollowWaypoints.add(entry)
        WaypointFeatures.crystalHollowWaypoints.add(LabeledWaypoint(entry))
        ConfigManager.save()
    }

    private val CRYSTAL_AREAS = arrayOf("Jungle Temple", "Mines of Divan", "Lost Precursor City", "Khazad-dûm", "Fairy Grotto", "Goblin Queen's Den")

    /**
     * Air blocks over gold, a chest or (unless Assume Only Gold) air whose distance from the
     * point is within the detector's tolerance of [distance], searched in a box 40 blocks tall.
     */
    private fun findBlocksAtDistance(distance: Double, x: Double, y: Double, z: Double): Set<BlockPos> {
        val level = mc.level ?: return emptySet()
        val result = HashSet<BlockPos>()
        val bx = x.toInt()
        val by = y.toInt()
        val bz = z.toInt()
        val fx = x - bx
        val fy = y - by
        val fz = z - bz
        val range = distance.toInt() + 2
        val base = fx * fx + fy * fy + fz * fz
        for (i in -range until range) {
            for (j in -20 until 20) {
                for (k in -range until range) {
                    val distanceSq = base + i * (i + 2.0 * fx) + j * (j + 2.0 * fy) + k * (k + 2.0 * fz)
                    if (!isWithinTolerance(distance, distanceSq)) continue
                    val pos = BlockPos(bx - i, by - j, bz - k)
                    val below = level.getBlockState(pos.below())
                    if ((below.`is`(Blocks.GOLD_BLOCK) || below.`is`(Blocks.CHEST) || !OerConfig.assumeOnlyGold && below.isAir) &&
                        level.getBlockState(pos).isAir
                    ) {
                        result.add(pos)
                    }
                }
            }
        }
        return result
    }

    private fun isWithinTolerance(distance: Double, distanceSq: Double): Boolean {
        val squared = distance * distance
        return distanceSq > squared + DISTANCE_TOLERANCE - 0.11 * distance && distanceSq < squared + DISTANCE_TOLERANCE + 0.11 * distance
    }

    /** A wrong click (or, with [remove], the lock picked) resets the counter of the chest nearby. */
    private fun resetNearbyChestCounter(remove: Boolean) {
        val player = mc.player ?: return
        val level = mc.level ?: return
        for (counter in chestCounters) {
            val chest = counter.chest
            if (chest.isRemoved || level.getBlockEntity(chest.blockPos) !== chest) continue
            if (distanceSq(chest, player.x, player.y, player.z) >= 125.0) continue
            counter.count = 0
            if (remove) chestCounters.remove(counter)
            return
        }
    }

    /** A breadcrumb left where the player walked, or (as [TreasureParticle]) a lock particle. */
    open class Breadcrumb(val x: Double, val y: Double, val z: Double) {
        val createdTime = System.currentTimeMillis()
        var lastUpdateTime = createdTime + 1000L
        var visited = false
        val pos: Vec3 get() = Vec3(x, y, z)

        fun distanceSqTo(px: Double, py: Double, pz: Double): Double {
            val dx = x - px
            val dy = y - py
            val dz = z - pz
            return dx * dx + dy * dy + dz * dz
        }
    }

    /** A lock particle by a chest; equal to another at the same place with the same visited state. */
    class TreasureParticle(x: Double, y: Double, z: Double, val chest: ChestBlockEntity) : Breadcrumb(x, y, z) {
        constructor(other: TreasureParticle) : this(other.x, other.y, other.z, other.chest)

        fun markVisited() {
            visited = true
            lastUpdateTime = System.currentTimeMillis()
        }

        override fun equals(other: Any?): Boolean =
            this === other || other is TreasureParticle && x == other.x && y == other.y && z == other.z && visited == other.visited

        override fun hashCode(): Int = Objects.hash(x, y, z, visited)
    }

    /** Correct clicks on a chest's lock, up to 5; equal by chest. */
    class ChestCounter(val chest: ChestBlockEntity) {
        var count = 1

        override fun equals(other: Any?): Boolean = this === other || other is ChestCounter && chest == other.chest
        override fun hashCode(): Int = Objects.hash(chest)
    }

    /**
     * A gem slot read from the tooltip: a gemstone type, or the gemstones a combined slot takes,
     * and its tier from the slot's colour (8 empty, then f, a, 9, 5, 6).
     */
    private class StoredGemstone(type: GemstoneType) {
        val name: String = when (type) {
            GemstoneType.OFFENSIVE -> "SapphireJasper"
            GemstoneType.DEFENSIVE -> "RubyAmethyst"
            GemstoneType.COMBAT -> "RubyAmethystSapphireJasper"
            GemstoneType.UNIVERSAL -> GemstoneType.entries.take(GemstoneType.entries.size - 4).joinToString("") { it.displayName }
            else -> type.displayName
        }
        var tier = 0
        var matched = false

        fun parseTier(code: String) {
            val index = TIER_CODES.indexOf(code)
            if (index >= 0) tier = index
        }

        companion object {
            val TIER_CODES = listOf("8", "f", "a", "9", "5", "6")
        }
    }

    /** Powder gained in a mining area, from the tab list's running totals. */
    class PowderRateTracker(private val color: String, private val powder: String) :
        dev.cd.openextras_reborn.skyblock.hud.listener.RateTracker() {
        override val displayText: String
            get() {
                val rate = perHourSamples.poll() ?: HudRenderable.NUMBER_FORMAT.format(perHour)
                // OpenExtras printed the gain as a raw double ("1234.0").
                return "$color$powder Gained: $gained\n${color}Powder / Hour: $rate\n${color}Time Elapsed: $elapsedText"
            }
    }
}
