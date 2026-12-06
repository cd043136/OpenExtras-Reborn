package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.LivingDeathEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.StainedGlassPaneBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB
import java.awt.Color
import java.util.EnumMap

/**
 * F7's boss fights: the withered dragons' spawn and perch warnings and their health, and the
 * Simon Says device's sequence, highlighted button by button.
 *
 * Ported from OpenExtras features.dungeons.F7BossFeatures.
 */
object F7BossFeatures : TickListener {
    @JvmField val F7_BOSS_NAMES: Set<String> = setOf("Maxor", "Storm", "Goldor", "Necron")
    private val SIMON_SAYS_START_BUTTON = BlockPos(110, 121, 91)
    private val SIMON_SAYS_THIRD_COLOR = Color(Color.red.rgb and 0xB0FFFFFF.toInt(), true)
    private val SIMON_SAYS_SECOND_COLOR = Color(Color.yellow.rgb and 0xB0FFFFFF.toInt(), true)
    private val SIMON_SAYS_NEXT_COLOR = Color(Color.green.rgb and 0xB0FFFFFF.toInt(), true)
    private val mc: Minecraft = Minecraft.getInstance()

    /** The withered dragons alive, by entity. */
    @JvmField val dragonTypes = HashMap<EnderDragon, WitherDragon>()

    /** The Simon Says buttons lit so far, in order. */
    @JvmField var simonSaysSequence: MutableList<BlockPos> = ArrayList()
    private var simonSaysProgress = 0

    fun init() {
        TickDispatcher.register(this)
        DragonHpHud()
    }

    /** Whether dragons are tracked: unless Color Dragon Health is the only dragon option on. */
    private fun tracksDragons() = OerConfig.dragonHealthDisplay || OerConfig.witheredDragonPerchWarning != 0 ||
        (!OerConfig.colorDragonHealth && OerConfig.colorDragonElement)

    /** A dragon's flames over its spawn: after 25, warn that it spawns soon. */
    @SubscribeEvent
    fun onParticleSpawn(event: SpawnParticleEvent) {
        if (!LocationTracker.onSkyblock || !MiscFeatures.inDungeon || OerConfig.witheredDragonSpawnWarning == 0) return
        val player = mc.player ?: return
        if (mc.level == null || player.y > 30.0) return
        if (event.type !== ParticleTypes.FLAME || event.y > 18.0 || event.y < 10.0) return
        val dragon = WitherDragon.fromParticle(event.x, event.z) ?: return
        if (OerConfig.ignoreUnneededDragons && dragon.complete) return
        if (dragon.particleCount >= 25) return
        if (!dragonTypes.containsValue(dragon)) dragon.particleCount++
        if (dragon.particleCount < 25) return
        if (OerConfig.witheredDragonSpawnWarning >= 2) {
            HudManager.showWarningTitle(dragon.chatColor + dragon.name + " §cSpawning Soon!", 2)
        }
        if (OerConfig.witheredDragonSpawnWarning % 2 == 1) {
            ChatUtils.sendInfo(dragon.chatColor + dragon.name + "§a dragon spawning soon!")
        }
    }

    /** A dragon spawned at one of the spawn points; one whose statue is already gone is done. */
    @JvmStatic
    fun registerDragon(entity: Entity?) {
        if (!LocationTracker.onSkyblock) return
        val player = mc.player ?: return
        val level = mc.level ?: return
        if (entity !is EnderDragon || !tracksDragons() || player.y > 30.0) return
        if (dragonTypes.containsKey(entity)) return
        val dragon = WitherDragon.nearestTo(entity.blockPosition()) ?: return
        dragon.markSpawning()
        dragonTypes[entity] = dragon
        if (isStainedGlassPane(level.getBlockState(dragon.heartPos))) return
        dragon.complete = true
    }

    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.simonSaysSolver) return
        val level = mc.level ?: return
        val player = mc.player ?: return
        if (player.y < 70.0 || player.y > 140.0) return
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return
        val pos = event.pos ?: return
        if (!level.getBlockState(pos).`is`(Blocks.STONE_BUTTON)) return
        if (pos == SIMON_SAYS_START_BUTTON) {
            resetSimonSays()
            return
        }
        if (pos.x != 110) return
        onButtonPressed(pos)
    }

    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!LocationTracker.onSkyblock || !MiscFeatures.currentFloor.contains("7") || !DungeonFeatures.bloodCleared) return
        val player = mc.player ?: return
        val pos = event.pos
        if (OerConfig.simonSaysSolver && player.y >= 70.0 && player.y <= 140.0) {
            val state = event.newState
            if (pos == SIMON_SAYS_START_BUTTON) {
                if (state.`is`(Blocks.STONE_BUTTON) && state.getValue(BlockStateProperties.POWERED)) resetSimonSays()
            } else if (pos.y in 120..123 && pos.z in 92..95) {
                if (pos.x == 111) {
                    if (state.`is`(Blocks.SEA_LANTERN) && !simonSaysSequence.contains(pos)) simonSaysSequence.add(pos)
                } else if (pos.x == 110) {
                    if (state.`is`(Blocks.STONE_BUTTON)) {
                        if (state.getValue(BlockStateProperties.POWERED)) onButtonPressed(pos)
                    } else if (state.isAir) {
                        simonSaysProgress = 0
                    }
                }
            }
        }
        // A statue's glass breaking means its dragon is done.
        if (!OerConfig.ignoreUnneededDragons && OerConfig.witheredDragonPerchWarning == 0) return
        if (player.y > 30.0 || pos.y > 22 || pos.y < 20) return
        if (isStainedGlassPane(event.newState)) return
        val color = paneColor(event.oldState) ?: return
        for (dragon in WitherDragon.entries) {
            if (!dragon.complete && dragon.dyeColor == color) dragon.complete = true
        }
    }

    private fun resetSimonSays() {
        simonSaysSequence = ArrayList()
        simonSaysProgress = 0
    }

    /** A button at x 110 lights the block east of it. */
    private fun onButtonPressed(button: BlockPos) {
        val index = simonSaysSequence.indexOf(button.east())
        simonSaysProgress = if (index != -1) index + 1 else simonSaysProgress + 1
    }

    /** The Simon Says buttons still to press: the next green, the one after yellow, the rest red. */
    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val player = mc.player ?: return
        if (mc.level == null || !OerConfig.simonSaysSolver || !LocationTracker.onSkyblock || !DungeonFeatures.bloodCleared) return
        if (player.y >= 150.0 || player.y <= 90.0 || simonSaysSequence.isEmpty()) return
        for (i in simonSaysProgress until simonSaysSequence.size) {
            val pos = simonSaysSequence[i]
            val box = AABB(
                pos.x - 0.33 - 0.003, pos.y + 0.25 - 0.003, pos.z + 0.25 - 0.003,
                pos.x + 0.003, pos.y + 0.75 + 0.003, pos.z + 0.75 + 0.003,
            )
            val color = when {
                i == simonSaysProgress -> SIMON_SAYS_NEXT_COLOR
                OerConfig.showNextSsClick && i == simonSaysProgress + 1 -> SIMON_SAYS_SECOND_COLOR
                else -> SIMON_SAYS_THIRD_COLOR
            }
            RenderUtils.drawFilledBox(box, color)
        }
    }

    /** Every 5 ticks: which dragon is which (by the relic on its armor stand), perches and health. */
    override fun onTick() {
        if (!LocationTracker.onSkyblock || !MiscFeatures.currentFloor.contains("7")) return
        val player = mc.player ?: return
        val level = mc.level ?: return
        if (player.y > 30.0) return
        if (tracksDragons()) {
            for (dragon in level.entitiesForRendering().filterIsInstance<EnderDragon>()) {
                if (dragonTypes.containsKey(dragon)) continue
                val pos = dragon.blockPosition()
                val stands = level.getEntitiesOfClass(ArmorStand::class.java, AABB(pos.x - 5.0, pos.y - 2.0, pos.z - 5.0, pos.x + 5.0, pos.y + 2.0, pos.z + 5.0))
                for (stand in stands) {
                    val id = Utils.getSkyblockId(stand.getItemBySlot(EquipmentSlot.HEAD))
                    if (id.isEmpty() || !id.contains("_KING_RELIC")) continue
                    val type = WitherDragon.fromName(id) ?: continue
                    type.markSpawning()
                    dragonTypes[dragon] = type
                    break
                }
            }
        }
        val gone = dragonTypes.keys.filterTo(HashSet()) { it.isRemoved }
        gone.forEach { dragonTypes.remove(it) }
        if (OerConfig.witheredDragonPerchWarning != 0) dragonTypes.forEach { (entity, dragon) -> checkPerch(entity, dragon) }
        if (OerConfig.dragonHealthDisplay) dragonTypes.forEach { (entity, dragon) -> updateHealthLabel(gone, entity, dragon) }
    }

    /** Near its statue (within √600 blocks): warn once, and again every 5 seconds (always for purple). */
    private fun checkPerch(entity: EnderDragon, dragon: WitherDragon) {
        if (dragon.complete) return
        val heart = dragon.heartPos
        val distanceSq = Math.pow(entity.x - heart.x, 2.0) + Math.pow(entity.z - heart.z, 2.0)
        if (distanceSq >= 600.0) {
            dragon.warned = false
            return
        }
        if (dragon.warned) return
        if (!isStainedGlassPane(mc.level!!.getBlockState(heart))) dragon.complete = true
        val now = System.currentTimeMillis()
        if (dragon != WitherDragon.PURPLE && now - dragon.lastWarningTime <= 5000L) return
        dragon.warned = true
        dragon.lastWarningTime = now
        if (OerConfig.witheredDragonPerchWarning >= 2) {
            HudManager.showWarningTitle(dragon.chatColor + dragon.name + " §cDragon Near!", 2)
        }
        if (OerConfig.witheredDragonPerchWarning % 2 == 1) {
            ChatUtils.sendInfo(dragon.chatColor + dragon.name + " §adragon close to statue.")
        }
    }

    /** "- RED Dragon: 751M ❤", green over 500M, yellow over 300M, gold over the chosen value, else red. */
    private fun updateHealthLabel(gone: Set<EnderDragon>, entity: EnderDragon, dragon: WitherDragon) {
        val health = entity.health
        val color = when {
            health > 5.0E8f -> "a"
            health > 3.0E8f -> "e"
            health > OerConfig.customDragonHealthColor * 1000000 -> "6"
            else -> "c"
        }
        if (health == 0.0f || entity in gone || !dragonTypes.containsValue(dragon)) {
            DragonHpHud.labels[dragon] = ""
            return
        }
        DragonHpHud.labels[dragon] = "§8- §r${dragon.name} Dragon: §$color${HudRenderable.formatCompact(health.toDouble())} §c❤"
    }

    @SubscribeEvent
    fun onLivingDeath(event: LivingDeathEvent) {
        if (!LocationTracker.onSkyblock) return
        val player = mc.player ?: return
        if (mc.level == null) return
        val entity = event.entity as? EnderDragon ?: return
        if (!tracksDragons() || player.y > 30.0) return
        val dragon = dragonTypes[entity] ?: return
        DragonHpHud.labels.remove(dragon)
        dragonTypes.remove(entity)
    }

    private fun isStainedGlassPane(state: BlockState) = state.block is StainedGlassPaneBlock

    private fun paneColor(state: BlockState): DyeColor? = (state.block as? StainedGlassPaneBlock)?.color
}

/**
 * F7's five withered dragons: their colour, statue heart, statue glass colour and spawn point.
 *
 * Ported from OpenExtras features.dungeons.WitherDragon.
 */
enum class WitherDragon(
    val color: Int,
    val heartPos: BlockPos,
    val dyeColor: DyeColor,
    private val spawnX: Int,
    private val spawnZ: Int,
    val chatColor: String,
) {
    RED(16711680, BlockPos(23, 21, 59), DyeColor.RED, 27, 59, "§c"),
    GREEN(2675733, BlockPos(23, 22, 94), DyeColor.GREEN, 27, 94, "§a"),
    PURPLE(9378260, BlockPos(57, 20, 130), DyeColor.PURPLE, 56, 125, "§5"),
    BLUE(3370974, BlockPos(88, 22, 94), DyeColor.LIGHT_BLUE, 84, 94, "§b"),
    ORANGE(14581043, BlockPos(89, 22, 56), DyeColor.ORANGE, 85, 56, "§6");

    /** Its statue is broken, so it needs no warnings. */
    @JvmField var complete = false
    var lastWarningTime = -1L
    var warned = true
    var particleCount = 0

    fun markSpawning() {
        particleCount = 0
        warned = true
        lastWarningTime = System.currentTimeMillis()
    }

    private fun distanceSqXZ(x: Double, z: Double) = Math.pow(x - spawnX, 2.0) + Math.pow(z - spawnZ, 2.0)

    companion object {
        /** The first dragon whose name is in [text] (a relic's id). */
        fun fromName(text: String): WitherDragon? = entries.firstOrNull { text.contains(it.name) }

        /** The dragon whose spawn is nearest, if under √75 blocks away. */
        fun fromParticle(x: Double, z: Double): WitherDragon? = nearest(x, z, 75.0)

        /** The dragon spawning exactly at [pos]'s x and z. */
        fun nearestTo(pos: BlockPos): WitherDragon? = nearest(pos.x.toDouble(), pos.z.toDouble(), 1.0)

        private fun nearest(x: Double, z: Double, maxDistanceSq: Double): WitherDragon? {
            val dragon = entries.minByOrNull { it.distanceSqXZ(x, z) }!!
            return if (dragon.distanceSqXZ(x, z) < maxDistanceSq) dragon else null
        }

        fun resetAll() {
            for (dragon in entries) {
                dragon.warned = true
                dragon.complete = false
            }
        }
    }
}

/**
 * Dragon HP Display: each withered dragon's health, in its colour.
 *
 * Ported from OpenExtras features.dungeons.DragonHpHud.
 */
class DragonHpHud : HudElement("Dragon HP Display", 0.05f, 0.1f) {
    override fun getHeight() = 50
    override fun getWidth() = 120
    override fun isEnabled() = OerConfig.dragonHealthDisplay

    override fun render() {
        currentRow = 0
        if (F7BossFeatures.dragonTypes.isEmpty()) return
        labels.forEach { (dragon, label) -> if (label.isNotEmpty()) drawRows(dragon.color, label) }
    }

    override fun renderPreview() {
        currentRow = 0
        drawRows(WitherDragon.RED.color, "RED Dragon§3: §a751M §c❤")
        drawRows(WitherDragon.GREEN.color, "GREEN Dragon§3: §6151M §c❤")
    }

    companion object {
        val labels: MutableMap<WitherDragon, String> = EnumMap(WitherDragon::class.java)
    }
}
