package dev.cd.openextras_reborn.skyblock.skills.combat.crimson

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandEquipEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Blaze
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import kotlin.math.abs

/**
 * A Blaze slayer attunement: the highlight colour, and the dagger's `td_attune_mode` that hits it.
 * ASHEN and AURIC are the fire daggers' modes, SPIRIT and CRYSTAL the twilight daggers'.
 */
enum class DaggerAttunement(val color: Int, val mode: Int) {
    ASHEN(6843246, 0),
    SPIRIT(16777215, 2),
    AURIC(16763707, 1),
    CRYSTAL(8244223, 3),
    UNKNOWN(16711680, -1),
    IMMUNE(16711680, -1);

    /** The other dagger's matching attunement: ASHEN → SPIRIT → AURIC → CRYSTAL → ASHEN. */
    fun next(): DaggerAttunement = when (this) {
        ASHEN -> SPIRIT
        SPIRIT -> AURIC
        AURIC -> CRYSTAL
        CRYSTAL -> ASHEN
        else -> UNKNOWN
    }

    companion object {
        fun byName(text: String): DaggerAttunement = entries.firstOrNull { it.name == text } ?: UNKNOWN
    }
}

/**
 * Blaze slayer (Inferno Demonlord): the boss and its demons coloured by attunement, which dagger
 * to hold and whether it is attuned right, and the fire pillar's countdown.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.BlazeSlayerHelper.
 */
object BlazeSlayerHelper : TickListener, ChatListener {
    private val ATTUNEMENT_PATTERN = Regex("(?<sword>ASHEN|SPIRIT|AURIC|CRYSTAL|IMMUNE) ♨(?<hits>\\d+) (?<time>\\d\\d:\\d\\d)")
    private val IMMUNE_PATTERN = Regex("IMMUNE (?<time>\\d\\d:\\d\\d)")
    private val FIRE_DAGGERS = setOf("FIREDUST_DAGGER", "BURSTFIRE_DAGGER", "HEARTFIRE_DAGGER")
    private val TWILIGHT_DAGGERS = setOf("MAWDUST_DAGGER", "BURSTMAW_DAGGER", "HEARTMAW_DAGGER")
    private const val PILLAR_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOWMyZTlkODM5NWNhY2Q5OTIyODY5YzE1MzczY2Y3Y2IxNmRhMGE1Y2U1ZjNjNjMyYjE5Y2ViMzkyOWM5YTExIn19fQ=="

    /** The boss and its demons and what they are attuned to, for the entity highlight. */
    @JvmField var entityAttunements: MutableMap<Entity, DaggerAttunement> = HashMap()
    private var slayerBoss: Entity? = null
    private var pillarCandidateStand: ArmorStand? = null
    private var currentAttunement = DaggerAttunement.ASHEN
    private var bossSpawnTime = -1L
    private val bossStands = HashSet<ArmorStand>()
    private var pillarStand: ArmorStand? = null
    private var bossTimerSeconds = 0
    var bossActive = false
        private set

    // The Attunement Display's state.
    private var twilightDaggerStack: ItemStack? = null
    var twilightDagger: ItemStack
        get() = twilightDaggerStack ?: ItemStack(Items.IRON_SWORD).also { twilightDaggerStack = it }
        private set(value) {
            twilightDaggerStack = value
        }
    private var fireDaggerStack: ItemStack? = null
    var fireDagger: ItemStack
        get() = fireDaggerStack ?: ItemStack(Items.STONE_SWORD).also { fireDaggerStack = it }
        private set(value) {
            fireDaggerStack = value
        }
    /** 0 a fire dagger, 1 a twilight dagger, -1 neither. */
    private var heldDaggerType = -1
    var holdingFireDagger = false
        private set
    var fireDaggerAttuned = true
        private set
    var twilightDaggerAttuned = true
        private set
    var shouldSwapDagger = false
        private set

    // The Pillar Display's state.
    var pillarText: String? = null
        private set
    private var lastPillarTime = -1L

    fun init() {
        TickDispatcher.register(this)
        ChatDispatcher.register(this)
        PillarHud()
        AttunementHud()
    }

    private fun attuneFromNameTag(stand: ArmorStand, map: MutableMap<Entity, DaggerAttunement>) {
        val text = Utils.stripFormatting(stand.customName.legacyText)
        val attunement = if (text.contains("IMMUNE")) {
            DaggerAttunement.IMMUNE
        } else {
            ATTUNEMENT_PATTERN.find(text)?.let { DaggerAttunement.byName(it.groups["sword"]!!.value) } ?: DaggerAttunement.UNKNOWN
        }
        if (attunement != DaggerAttunement.UNKNOWN) attuneNearbyEntities(stand, map, attunement)
    }

    /** The first skeleton, zombified piglin or blaze under [stand] gets [attunement]; a blaze is the boss. */
    private fun attuneNearbyEntities(stand: ArmorStand, map: MutableMap<Entity, DaggerAttunement>, attunement: DaggerAttunement) {
        val level = Minecraft.getInstance().level ?: return
        val box = AABB(stand.x - 1.5, stand.y - 5.0, stand.z - 1.5, stand.x + 1.5, stand.y + 1.0, stand.z + 1.5)
        val entity = level.getEntitiesOfClass(LivingEntity::class.java, box)
            .firstOrNull { it is AbstractSkeleton || it is ZombifiedPiglin || it is Blaze } ?: return
        if (attunement != DaggerAttunement.UNKNOWN && attunement != DaggerAttunement.IMMUNE) {
            currentAttunement = attunement
            updateDaggerHud()
        }
        map[entity] = attunement
        if (entity is Blaze) slayerBoss = entity
    }

    fun onScoreboardLine(text: String) {
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE || !OerConfig.blazePillarWarning) return
        if (text.contains("Slay the boss!")) {
            bossSpawnTime = System.currentTimeMillis()
            bossStands.clear()
            bossActive = true
            pillarStand = null
            slayerBoss = null
        } else if (text.contains("Boss slain!")) {
            bossActive = false
            bossStands.clear()
            bossTimerSeconds = 0
            entityAttunements.clear()
            pillarStand = null
            slayerBoss = null
            currentAttunement = DaggerAttunement.ASHEN
        }
    }

    /** Whether to swap daggers, and whether each dagger is on the attunement it needs. */
    private fun updateDaggerHud() {
        val mode = currentAttunement.mode
        when (currentAttunement) {
            DaggerAttunement.ASHEN, DaggerAttunement.AURIC -> {
                shouldSwapDagger = heldDaggerType == 1
                fireDaggerAttuned = attuneMode(fireDagger) == mode
                twilightDaggerAttuned = attuneMode(twilightDagger) == currentAttunement.next().mode
            }
            DaggerAttunement.CRYSTAL, DaggerAttunement.SPIRIT -> {
                shouldSwapDagger = heldDaggerType == 0
                twilightDaggerAttuned = attuneMode(twilightDagger) == mode
                fireDaggerAttuned = attuneMode(fireDagger) == currentAttunement.next().mode
            }
            else -> {}
        }
    }

    private fun attuneMode(stack: ItemStack): Int = Utils.getExtraAttributes(stack)?.getIntOr("td_attune_mode", -1) ?: -1

    /** The pillar's head on a stand near the boss makes it the pillar candidate. */
    @SubscribeEvent
    fun onArmorStandEquip(event: ArmorStandEquipEvent) {
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (event.slot != 0 || !OerConfig.blazePillarWarning || event.skullTexture != PILLAR_TEXTURE) return
        val boss = slayerBoss ?: return
        val candidate = pillarCandidateStand
        if (candidate != null && !candidate.isRemoved) return
        if (event.armorStand.distanceToSqr(boss) < 20.0) pillarCandidateStand = event.armorStand
    }

    /**
     * The boss's tags (♨ hits and timer, or IMMUNE) as they appear and change, recognised by the
     * timer matching the boss's; the pillar's "hits" tag next to the candidate.
     */
    @SubscribeEvent
    fun onArmorStandRename(event: ArmorStandRenameEvent) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (mc.level == null) return
        if (!OerConfig.colorBlazeSlayerMobs && !OerConfig.blazePillarWarning && !OerConfig.showAttunementDisplay) return
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        val stand = event.armorStand
        if (event.firstName) {
            val name = event.newName
            val candidate = pillarCandidateStand
            if (name.contains("hits") && candidate != null && candidate.distanceToSqr(stand) < 15.0) {
                pillarCandidateStand = null
                pillarStand = stand
                pillarText = name
                lastPillarTime = System.currentTimeMillis()
            }
            if (stand.distanceToSqr(player) > 625.0) return
            if (!name.contains("♨") && !name.contains("IMMUNE")) return
            if (stand in bossStands) return
            val text = Utils.stripFormatting(name)
            if (name.contains("♨")) {
                val match = ATTUNEMENT_PATTERN.find(text) ?: return
                val seconds = Utils.parseColonTime(match.groups["time"]!!.value)
                val sword = DaggerAttunement.byName(match.groups["sword"]!!.value)
                if (seconds >= 256) {
                    if (System.currentTimeMillis() - bossSpawnTime < 5000L && bossStands.isEmpty()) {
                        bossStands.add(stand)
                        bossTimerSeconds = seconds
                        attuneNearbyEntities(stand, entityAttunements, sword)
                    }
                } else if (bossTimerSeconds != 0 && abs(seconds - bossTimerSeconds) < 7) {
                    bossStands.add(stand)
                    attuneNearbyEntities(stand, entityAttunements, sword)
                }
            } else {
                val match = IMMUNE_PATTERN.find(text) ?: return
                val seconds = Utils.parseColonTime(match.groups["time"]!!.value)
                if (bossTimerSeconds != 0 && abs(seconds - bossTimerSeconds) < 7) {
                    bossStands.add(stand)
                    attuneNearbyEntities(stand, entityAttunements, DaggerAttunement.IMMUNE)
                }
            }
            return
        }
        if (event.oldName == event.newName) return
        val name = Utils.stripFormatting(event.newName)
        // Six to eight hits left: the attunement is worth re-reading.
        val fewHits = name.contains("♨6") || name.contains("♨7") || name.contains("♨8")
        when {
            stand in bossStands -> {
                if (!name.contains("IMMUNE")) {
                    val match = ATTUNEMENT_PATTERN.find(name) ?: return
                    bossTimerSeconds = Utils.parseColonTime(match.groups["time"]!!.value)
                    if (fewHits) {
                        val sword = DaggerAttunement.byName(match.groups["sword"]!!.value)
                        if (sword != DaggerAttunement.UNKNOWN) attuneNearbyEntities(stand, entityAttunements, sword)
                    }
                } else if (fewHits) {
                    attuneNearbyEntities(stand, entityAttunements, DaggerAttunement.IMMUNE)
                }
            }
            event.oldName.contains("Danger!") && !name.contains("Danger!") -> {
                val match = ATTUNEMENT_PATTERN.find(name) ?: return
                val seconds = Utils.parseColonTime(match.groups["time"]!!.value)
                if (bossTimerSeconds != 0 && abs(seconds - bossTimerSeconds) < 3) {
                    bossStands.add(stand)
                    bossTimerSeconds = seconds
                    if (fewHits) {
                        val sword = DaggerAttunement.byName(match.groups["sword"]!!.value)
                        if (sword != DaggerAttunement.UNKNOWN) attuneNearbyEntities(stand, entityAttunements, sword)
                    }
                }
            }
            pillarStand === stand -> {
                pillarText = name
                lastPillarTime = System.currentTimeMillis()
            }
        }
    }

    override fun onTick() {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (OerConfig.blazePillarWarning) {
            val pillar = pillarStand
            if (System.currentTimeMillis() - lastPillarTime > 5000L || pillar == null || pillar.isRemoved) {
                pillarStand = null
                pillarText = null
            }
        }
        if (OerConfig.colorBlazeSlayerMobs || OerConfig.showAttunementDisplay) {
            val map = HashMap<Entity, DaggerAttunement>()
            for (stand in bossStands) {
                if (!stand.isRemoved) attuneFromNameTag(stand, map)
            }
            entityAttunements = map
        }
        if (OerConfig.showAttunementDisplay) {
            val held = Minecraft.getInstance().player?.mainHandItem ?: return
            if (held.isEmpty) {
                heldDaggerType = -1
                return
            }
            val id = Utils.getSkyblockId(held)
            heldDaggerType = when (id) {
                in FIRE_DAGGERS -> 0
                in TWILIGHT_DAGGERS -> 1
                else -> -1
            }
            if (heldDaggerType == -1) return
            if (heldDaggerType == 0) fireDagger = held else twilightDagger = held
            holdingFireDagger = heldDaggerType == 0
            updateDaggerHud()
        }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        if (cleanText.contains("SLAYER QUEST FAILED") || cleanText.contains("SLAYER QUEST COMPLETE")) {
            currentAttunement = DaggerAttunement.ASHEN
            bossActive = false
        }
    }
}

/**
 * Attunement Display: during the boss, the held dagger and the other one, each with whether it is
 * attuned right, and an arrow when it is time to swap.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.AttunementHud.
 */
class AttunementHud : HudElement("Attunement Display", 0.48f, 0.53f, 1.0f) {
    override fun getHeight() = 60
    override fun getWidth() = 90
    override fun isEnabled() = OerConfig.showAttunementDisplay
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRIMSON_ISLE

    override fun render() {
        currentRow = 0
        if (!BlazeSlayerHelper.bossActive) return
        val fire = BlazeSlayerHelper.holdingFireDagger
        val fireOk = BlazeSlayerHelper.fireDaggerAttuned
        val twilightOk = BlazeSlayerHelper.twilightDaggerAttuned
        val held = if (fire) BlazeSlayerHelper.fireDagger else BlazeSlayerHelper.twilightDagger
        val other = if (fire) BlazeSlayerHelper.twilightDagger else BlazeSlayerHelper.fireDagger
        val pose = HudManager.graphics.pose()
        pose.pushMatrix()
        // The held dagger at 2×, its mark at 3× beside it.
        pose.scale(2.0f, 2.0f)
        renderItemStack(held)
        pose.scale(0.5f, 0.5f)
        pose.translate(34.0f, 5.0f)
        pose.scale(3.0f, 3.0f)
        drawStyledString(if (fire && fireOk || !fire && twilightOk) "§a✔" else "§c✖", 0, 0, 16711680)
        pose.scale(1 / 3.0f, 1 / 3.0f)
        pose.translate(-34.0f, -5.0f)
        // The swap arrow at 4×.
        pose.translate(15.0f, 25.0f)
        pose.scale(4.0f, 4.0f)
        if (BlazeSlayerHelper.shouldSwapDagger) drawStyledString("§c↳", 0, 0, 16711680)
        pose.scale(0.25f, 0.25f)
        // The other dagger at 4/3×, its mark at 2×.
        pose.translate(17.0f, 10.0f)
        pose.scale(4 / 3.0f, 4 / 3.0f)
        renderItemStack(other)
        pose.scale(0.5f, 0.5f)
        pose.translate(34.0f, 5.0f)
        pose.scale(3.0f, 3.0f)
        drawStyledString(if (!fire && fireOk || fire && twilightOk) "§a✔" else "§c✖", 0, 0, 16711680)
        pose.popMatrix()
    }

    override fun renderPreview() = render()
}

/**
 * Pillar Display: the fire pillar's countdown and hits, while it lasts.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.PillarHud.
 */
class PillarHud : HudElement("Pillar Display", 0.47f, 0.35f, 1.5f) {
    override fun getHeight() = 10
    override fun getWidth() = 50
    override fun isEnabled() = OerConfig.blazePillarWarning
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRIMSON_ISLE

    override fun render() {
        currentRow = 0
        BlazeSlayerHelper.pillarText?.let { drawRow(16777215, it, "") }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16777215, "§6§l3s §c§l8 hits", "")
    }
}
