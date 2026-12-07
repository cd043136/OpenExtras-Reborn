package dev.cd.openextras_reborn.skyblock.skills.combat.crimson

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandEquipEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Blaze
import net.minecraft.world.phys.AABB
import java.awt.Color

/** A Crimson Isle miniboss, with its colour in the boss list. */
enum class CrimsonMiniboss(val color: Int) {
    BARBARIAN_DUKE_X(15461183),
    MAGE_OUTLAW(9986295),
    MAGMA_BOSS(13711389),
    ASHFANG(16231511),
    BLADESOUL(4360181);

    /** "Barbarian Duke X", "Mage Outlaw", … */
    val displayName = name.lowercase().replace("_", " ").split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

    companion object {
        fun fromName(text: String): CrimsonMiniboss? = entries.firstOrNull { text.uppercase().contains(it.name) }
    }
}

/** One of Ashfang's blazes, with its highlight colour. */
enum class AshfangMinion(val color: Int) {
    UNDERLING(16711680),
    ACOLYTE(8244223),
    UNKNOWN(16711680),
    FOLLOWER(6843246);

    companion object {
        fun fromName(text: String): AshfangMinion = entries.firstOrNull { text.uppercase().contains(it.name) } ?: UNKNOWN
    }
}

/**
 * Crimson Isle minibosses: their respawn timers and the recent kills, and the Ashfang fight
 * (minion blazes matched to their name tags, wave and gravity well timers, durations over the
 * gravity well and the other skull stands).
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.CrimsonMinibossTracker.
 */
object CrimsonMinibossTracker : TickListener, ChatListener {
    private const val GRAVITY_WELL_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWE2OWNjZjdhZDkwNGM5YTg1MmVhMmZmM2Y1YjRlMjNhZGViZjcyZWQxMmQ1ZjI0Yjc4Y2UyZDQ0YjRhMiJ9fX0="
    private const val DURATION_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODI4N2IzOTdkYWY5NTE2YTBiZDc2ZjVmMWI3YmY5Nzk1MTVkZjNkNWQ4MzNlMDYzNWZhNjhiMzdlZTA4MjIxMiJ9fX0="
    private val ASHFANG_AREA = BlockPos(-485, 135, -1016)
    private val HIGHLIGHT_COLOR = Color(7649755)

    private val ashfangMinionLabels = HashMap<ArmorStand, AshfangMinion>()
    /** Ashfang's blazes and what they are, for the entity highlight. */
    @JvmField var ashfangMinions: MutableMap<Entity, AshfangMinion> = HashMap()
    private val ashfangMinionCache = HashMap<Entity, AshfangMinion>()
    private val gravityWellTimes = HashMap<ArmorStand, Long>()
    private val durationTimes = HashMap<ArmorStand, Long>()
    var recentMinibosses: MutableList<CrimsonMiniboss?> = ArrayList()

    var bossDownTime = -1L
    var waveTime = -1L
        private set
    private var lastMinionSpawnTime = -1L
    private var waveMinionCount = 1

    var dukeTime = -1L
    var mageTime = -1L
    var magmaTime = -1L
    var ashfangTime = -1L
    var bladesoulTime = -1L
    var matriarchStatus = "Unknown"
        private set

    fun init() {
        TickDispatcher.register(this)
        ChatDispatcher.register(this)
        AshfangHud()
        CrimsonBossTimerHud()
    }

    fun resetMinibossTimers() {
        dukeTime = -1L
        mageTime = -1L
        magmaTime = -1L
        ashfangTime = -1L
        bladesoulTime = -1L
    }

    private fun legacyPos(entity: Entity) = BlockPos.containing(entity.x, entity.y + 0.5, entity.z)

    /**
     * Matches [stand] to an unassigned blaze under it (the last one within √40 wins). A blaze
     * alone under its tag 1.5–3 seconds into a wave keeps that kind from then on.
     */
    private fun assignNearestEntity(stand: ArmorStand, minions: MutableMap<Entity, AshfangMinion>, minion: AshfangMinion) {
        val level = Minecraft.getInstance().level ?: return
        val box = AABB(stand.x - 1.5, stand.y - 5.0, stand.z - 1.5, stand.x + 1.5, stand.y + 1.0, stand.z + 1.5)
        var found: Entity? = null
        var count = 0
        for (entity in level.getEntitiesOfClass(LivingEntity::class.java, box)) {
            if (minions.containsKey(entity) || entity !is Blaze) continue
            count++
            if (stand.distanceToSqr(entity.x, entity.y, entity.z) < 40.0) found = entity
        }
        if (found == null) return
        val sinceWave = System.currentTimeMillis() - waveTime
        if (sinceWave in 1501L..2999L && !ashfangMinionCache.containsKey(found) && count == 1) {
            ashfangMinionCache[found] = minion
        }
        minions[found] = ashfangMinionCache.getOrDefault(found, minion)
    }

    /** Minion name tags near Ashfang; more than 6 new ones within a second start a wave. */
    @SubscribeEvent
    fun onArmorStandRename(event: ArmorStandRenameEvent) {
        val player = Minecraft.getInstance().player ?: return
        if (Minecraft.getInstance().level == null || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (!OerConfig.colorAshfangBlazes && !OerConfig.displayAshfangTimer) return
        if (!LocationTracker.subLocation.contains("Ashfang") && Utils.horizontalDistanceSq(ASHFANG_AREA, legacyPos(player)) > 4500.0) return
        val name = event.newName
        if (!name.contains("Ashfang")) return
        if (!name.contains("Follower") && !name.contains("Acolyte") && !name.contains("Underling")) return
        if (ashfangMinionLabels.containsKey(event.armorStand)) return
        val minion = AshfangMinion.fromName(name)
        if (minion == AshfangMinion.UNKNOWN) return
        ashfangMinionLabels[event.armorStand] = minion
        assignNearestEntity(event.armorStand, ashfangMinions, minion)
        if (event.firstName) {
            val now = System.currentTimeMillis()
            if (now - lastMinionSpawnTime > 1000L) {
                lastMinionSpawnTime = now
                waveMinionCount = 1
            } else if (++waveMinionCount > 6) {
                waveTime = now
            }
        }
    }

    /** Gravity wells (beam, and 20 seconds counting down) and the other skull stands (10 seconds). */
    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        if (mc.player == null || mc.level == null || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (!OerConfig.displayAshfangDurations && !OerConfig.displayGravityWells) return
        if (!LocationTracker.subLocation.contains("Ashfang")) return
        val now = System.currentTimeMillis()
        for ((stand, time) in gravityWellTimes) {
            val left = 20000L - (now - time)
            if (OerConfig.displayGravityWells) RenderUtils.drawBeaconBeam(legacyPos(stand), 845114987, event.partialTicks)
            if (OerConfig.displayAshfangDurations) {
                RenderUtils.drawWorldTextWithShadow(stand.x, stand.y + 3.0, stand.z, "${maxOf(left, 0L) / 1000.0}s", Color.green)
            }
        }
        if (OerConfig.displayAshfangDurations) {
            for ((stand, time) in durationTimes) {
                val left = 10000L - (now - time)
                RenderUtils.drawWorldTextWithShadow(stand.x, stand.y + 3.5, stand.z, "${maxOf(left, 0L) / 1000.0}s", HIGHLIGHT_COLOR)
            }
        }
    }

    @SubscribeEvent
    fun onArmorStandEquip(event: ArmorStandEquipEvent) {
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE || !LocationTracker.subLocation.contains("Ashfang")) return
        if (!OerConfig.displayAshfangDurations && !OerConfig.displayGravityWells) return
        if (event.skullTexture.isEmpty() || event.slot != 4) return
        when (event.skullTexture) {
            GRAVITY_WELL_TEXTURE -> gravityWellTimes[event.armorStand] = System.currentTimeMillis()
            DURATION_TEXTURE -> durationTimes[event.armorStand] = System.currentTimeMillis()
        }
    }

    override fun onTick() {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        CrimsonIsleFeatures.ensureMatriarchDayKnown()
        matriarchStatus = if (CrimsonIsleFeatures.matriarchDoneToday) {
            val seconds = (CrimsonIsleFeatures.nextMatriarchReset - System.currentTimeMillis()) / 1000L
            if (seconds < 0L) CrimsonIsleFeatures.updateMatriarchReset()
            HudRenderable.formatDurationSeconds(seconds)
        } else {
            "§aReady!"
        }
        if (!LocationTracker.subLocation.contains("Ashfang")) return
        if (!OerConfig.displayGravityWells && !OerConfig.colorAshfangBlazes && !OerConfig.displayAshfangDurations) return
        val minions = HashMap<Entity, AshfangMinion>()
        for ((stand, minion) in ashfangMinionLabels) {
            if (!stand.isRemoved) assignNearestEntity(stand, minions, minion)
        }
        ashfangMinions = minions
        val now = System.currentTimeMillis()
        gravityWellTimes.entries.removeIf { now - it.value > 25000L || it.key.isRemoved }
        durationTimes.entries.removeIf { now - it.value > 12000L || it.key.isRemoved }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        val now = System.currentTimeMillis()
        if (OerConfig.displayAshfangTimer && cleanText == "Ashfang Follower's Cryogenic Blast hit you for 2,000 damage!") bossDownTime = now
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (!OerConfig.displayMinibossTimer && !OerConfig.displayMinibossList) return
        if (!cleanText.contains("DOWN!")) return
        val boss = when {
            cleanText.contains("DUKE") -> CrimsonMiniboss.BARBARIAN_DUKE_X.also { dukeTime = now }
            cleanText.contains("MAGE") -> CrimsonMiniboss.MAGE_OUTLAW.also { mageTime = now }
            cleanText.contains("BLADESOUL") -> CrimsonMiniboss.BLADESOUL.also { bladesoulTime = now }
            cleanText.contains("ASHFANG") -> CrimsonMiniboss.ASHFANG.also { ashfangTime = now }
            cleanText.contains("MAGMA") -> CrimsonMiniboss.MAGMA_BOSS.also { magmaTime = now }
            else -> return
        }
        if (!OerConfig.displayMinibossList) return
        recentMinibosses.add(boss)
        if (recentMinibosses.size > 5) recentMinibosses.removeAt(0)
        if (OerConfig.crimsonMinibossWarning) {
            val size = recentMinibosses.size
            if (size >= 4 && recentMinibosses.subList(size - 4, size).distinct().size == 1) {
                // Only changes the text: shown only while another title is still up.
                HudManager.title = "Fourth Miniboss Killed!"
            }
        }
    }
}

/**
 * Ashfang Display: the wave and gravity well timers and how long Ashfang stays frozen.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.AshfangHud.
 */
class AshfangHud : HudElement("Ashfang Display", 0.6f, 0.6f) {
    override fun getHeight() = 20
    override fun getWidth() = 120
    override fun isEnabled() = OerConfig.displayAshfangTimer
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRIMSON_ISLE
    override fun isVisibleInZone(zone: String) = zone.contains("Ashfang")

    override fun render() {
        currentRow = 0
        val now = System.currentTimeMillis()
        val waveTime = CrimsonMinibossTracker.waveTime
        if (waveTime != -1L) {
            val left = 45000L - (now - waveTime)
            drawRow(3319882, "Wave Time:", "${maxOf(left, 0L) / 1000.0}s")
            when {
                left > 30000L -> drawRow(6254187, "Gravity Well: In", "${(left - 30000L) / 1000.0}s")
                left > 10000L -> drawRow(6254187, "Gravity Well:", "${maxOf(left - 10000L, 0L) / 1000.0}s")
                else -> drawRow(6254187, "Gravity Well:", "Unknown")
            }
        } else {
            drawRow(3319882, "Wave Time:", "Unknown")
            drawRow(6254187, "Gravity Well:", "Unknown")
        }
        val downTime = CrimsonMinibossTracker.bossDownTime
        if (downTime != -1L) {
            val left = 3000L - (now - downTime)
            if (left < 0L) CrimsonMinibossTracker.bossDownTime = -1L else drawRow(3313576, "Frozen:", "${left}ms")
        } else {
            drawRow(3313576, "Frozen:", "Unknown")
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(3319882, "Wave Time:", "1234ms")
        drawRow(6254187, "Gravity Well: In", "4269ms")
        drawRow(3313576, "Frozen:", "1000ms")
    }
}

/**
 * Crimson Boss Timer: each miniboss's 2-minute respawn, the Matriarch, and the last five kills.
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.CrimsonBossTimerHud.
 */
class CrimsonBossTimerHud : HudElement("Crimson Boss Timer", 0.588f, 0.2f) {
    override fun getHeight() = 110
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.displayMinibossTimer || OerConfig.displayMinibossList
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRIMSON_ISLE

    override fun render() {
        currentRow = 0
        if (OerConfig.displayMinibossTimer) {
            with(CrimsonMinibossTracker) {
                drawRow(15461183, "Duke", formatCooldown(dukeTime, 120L))
                drawRow(9986295, "Mage", formatCooldown(mageTime, 120L))
                drawRow(13711389, "Magma", formatCooldown(magmaTime, 120L))
                drawRow(16231511, "Ashfang", formatCooldown(ashfangTime, 120L))
                drawRow(4360181, "Bladesoul", formatCooldown(bladesoulTime, 120L))
                drawRow(16231446, "Matriarch", matriarchStatus)
            }
        }
        if (OerConfig.displayMinibossList) {
            drawRow(3319882, "Recent Bosses:", "")
            // A kill read from the profile with an unknown name fails the HUD there (and reports
            // the error), as in OpenExtras.
            for (boss in CrimsonMinibossTracker.recentMinibosses) drawRows(boss!!.color, boss.displayName)
        }
    }

    override fun renderPreview() = render()
}
