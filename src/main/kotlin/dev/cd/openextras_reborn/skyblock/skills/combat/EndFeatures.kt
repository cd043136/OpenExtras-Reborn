package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.ChatPacketReceivedEvent
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.MiddleClickEvent
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.InputEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Guardian
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import java.awt.Color
import java.util.regex.Pattern
import kotlin.math.sqrt

/**
 * The End: Voidgloom Seraph tracking (own or pick-block-marked boss, hit phase, beacons, nearby
 * skulls, hidden guardian beams), approximate ender nodes, the etherwarp target, the excess mana
 * readout, Final Destination procs, Soulflow and active items, and muted enderman and hurt sounds.
 *
 * Ported from OpenExtras skyblock.skills.combat.EndFeatures.
 */
object EndFeatures : TickListener {
    private val SOULFLOW_PATTERN: Pattern = Pattern.compile("Internalized: (?<value>.+)⸎ Soulflow")
    private val TIMER_PATTERN: Pattern = Pattern.compile("\\d+:\\d+")
    private val OVERFLOW_MANA_PATTERN: Pattern = Pattern.compile(" §3(?<value>\\d+)ʬ")
    private val MANA_WITH_OVERFLOW_PATTERN: Pattern = Pattern.compile("§b(?<current>\\d+)/(?<max>\\d+)✎ §3(?<value>\\d+)ʬ")
    private val MANA_PATTERN: Pattern = Pattern.compile("§b(?<mana>\\d+)/(?<totalMana>\\d+)✎")
    private const val SKULL_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWIwNzU5NGUyZGYyNzM5MjFhNzdjMTAxZDBiZmRmYTExMTVhYmVkNWI5YjIwMjllYjQ5NmNlYmE5YmRiYjRiMyJ9fX0="
    private val ARMOR_SLOTS = arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)

    /** Beacons the boss placed near the player. */
    val beacons: MutableSet<BlockPos> = HashSet()

    /** The Voidgloom Seraph being tracked, for the boss highlight and hurt-effect hiding. */
    @JvmField var ownBoss: Enderman? = null
    var markedBoss: Enderman? = null
        private set
    var overflowMana = 0
        private set
    var finalDestinationProcTime = -1L
        private set
    private var lastTotalMana = 0
    private var lastSneakTime = -1L
    private var highlightedEntities: MutableSet<Entity> = HashSet()

    /** Guardians around the boss, whose beams are hidden. */
    val hiddenEntities: MutableSet<Entity> = HashSet()
    private val enderNodes: MutableSet<BlockPos> = HashSet()

    fun init() {
        DragonHud()
        GolemLootHud()
        VoidgloomHud()
        SoulflowHud()
        OverflowManaHud()
        FinalDestinationHud()
        TickDispatcher.register(this)
    }

    fun hasBeacons() = beacons.isNotEmpty()
    fun isHitPhase() = VoidgloomHud.hitPhase
    fun areSkullsNearby() = VoidgloomHud.skullsNearby

    /** 1.8.9's `Entity.getPosition()`: the block half a block above the feet. */
    private fun legacyBlockPos(entity: Entity) = BlockPos.containing(entity.x, entity.y + 0.5, entity.z)

    /** A proc is a sneak within 0.7 seconds while wearing four Final Destination pieces. */
    private fun checkFinalDestination() {
        if (!OerConfig.showFinalDestinationDisplay || System.currentTimeMillis() - lastSneakTime > 700L) return
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (mc.level == null) return
        for (slot in ARMOR_SLOTS) {
            val armor = player.getItemBySlot(slot)
            if (armor.isEmpty || !Utils.getSkyblockId(armor).contains("FINAL_DESTINATION")) return
        }
        finalDestinationProcTime = System.currentTimeMillis()
    }

    private fun rayTrace(range: Double, partialTicks: Float): BlockHitResult? {
        val player = Minecraft.getInstance().player ?: return null
        val eyes = player.getEyePosition(partialTicks)
        val look = player.getViewVector(partialTicks)
        return Utils.rayTraceBlocks(eyes, eyes.add(look.x * range, look.y * range, look.z * range), true)
    }

    @SubscribeEvent
    fun onKeyInput(event: InputEvent.KeyInputEvent) {
        val mc = Minecraft.getInstance()
        if (mc.player != null && mc.options.keyShift.consumeClick()) lastSneakTime = System.currentTimeMillis()
    }

    /** Pick block on a Voidgloom Seraph marks it as the boss to track. */
    @SubscribeEvent
    fun onMiddleClick(event: MiddleClickEvent) {
        if (!LocationTracker.areaName.contains("End") || !OerConfig.pickBlockMarkBoss) return
        val hit = Minecraft.getInstance().hitResult as? EntityHitResult ?: return
        val enderman = hit.entity as? Enderman ?: return
        val stands = Utils.getArmorStandsAbove(enderman) ?: return
        if (stands.any { it.name.string.contains("Voidgloom Seraph") }) markedBoss = enderman
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        val entity = event.entity
        if (entity === Minecraft.getInstance().player) {
            enderNodes.clear()
            beacons.clear()
            VoidgloomHud.bossActive = false
        }
        // After the eye warning, a boss near the player with a fresh timer (3:57 or more) is marked.
        if (OerConfig.showOnlyForOwnBoss && MiscFeatures.enderEyeWarningShown && entity is Enderman && markedBoss == null) {
            DelayedTask({
                val stands = Utils.getArmorStandsAbove(entity) ?: return@DelayedTask
                val player = Minecraft.getInstance().player ?: return@DelayedTask
                for (stand in stands) {
                    if (!stand.hasCustomName()) continue
                    val name = Utils.stripFormatting(stand.name.string)
                    if (TIMER_PATTERN.matcher(name).find() && Utils.parseColonTime(name) >= 237 && entity.distanceToSqr(player) < 625.0) {
                        markedBoss = entity
                        break
                    }
                }
            }, 20)
        }
    }

    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        if (OerConfig.muteEndermanSounds && event.soundName.contains("entity.enderman")) event.isCanceled = true
        if (OerConfig.mutePlayerSounds && event.soundName.contains("entity.player.hurt")) event.isCanceled = true
        if (OerConfig.showBeaconWarning && event.soundName == "entity.elder_guardian.curse") {
            VoidgloomHud.beaconExplodeTime = System.currentTimeMillis() + ((1.97f - event.sound.pitch) * 3330.0f).toLong()
        }
    }

    /** A beacon placed within 20 blocks while the boss recently held one. */
    @SubscribeEvent
    fun onBlockChange(event: BlockChangeEvent) {
        if (!LocationTracker.areaName.contains("The End") || !(OerConfig.highlightBeaconBlocks || OerConfig.showBeaconWarning)) return
        val player = Minecraft.getInstance().player ?: return
        if (System.currentTimeMillis() - VoidgloomHud.lastBeaconTime < 5000L && !VoidgloomHud.holdingBeacon &&
            event.newState.`is`(Blocks.BEACON) && sqrt(event.pos.distSqr(legacyBlockPos(player))) < 20.0
        ) {
            beacons.add(event.pos)
        }
        if (event.oldState.`is`(Blocks.BEACON)) beacons.remove(event.pos)
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        if (OerConfig.approximateEnderNodes) {
            for (node in enderNodes) {
                try {
                    RenderUtils.drawFilledBlock(node, 2113863680)
                } catch (_: Exception) {
                }
            }
        }
        if (OerConfig.highlightBeaconBlocks) for (beacon in beacons) RenderUtils.drawFilledBlock(beacon, OerConfig.beaconOutlineColor)
        if (OerConfig.highlightSkullTextures == 2) {
            val color = Color(OerConfig.skullOutlineColor, true)
            for (entity in highlightedEntities) {
                RenderUtils.drawFilledBox(
                    AABB(entity.x - 0.4, entity.y + 0.8, entity.z - 0.4, entity.x + 0.4, entity.y + 0.75 + 0.9, entity.z + 0.4),
                    color,
                )
            }
        }
        if (OerConfig.losEtherwarpLocation && Minecraft.getInstance().options.keyShift.isDown) drawEtherwarpTarget(event.partialTicks)
    }

    /**
     * Where an etherwarp would land: the block looked at within 57 blocks (plus Tuned
     * Transmission), in the target colour if both blocks above are visible and free, the unusable
     * colour if not, and the unknown colour if neither is visible.
     */
    private fun drawEtherwarpTarget(partialTicks: Float) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val level = mc.level ?: return
        val held = player.mainHandItem
        if (held.isEmpty) return
        val extra = Utils.getExtraAttributes(held) ?: return
        if (!extra.getBooleanOr("ethermerge", false)) return
        val range = 57 + extra.getIntOr("tuned_transmission", 0)
        val hit = rayTrace(range.toDouble(), partialTicks) ?: return
        if (hit.type != HitResult.Type.BLOCK) return
        val pos = hit.blockPos
        val state = level.getBlockState(pos)
        if (!state.isSolid || state.`is`(Blocks.BARRIER)) return
        val above = pos.above()
        val aboveState = level.getBlockState(above)
        val aboveIsSkull = aboveState.block is AbstractSkullBlock
        val feetFree = !aboveState.isSolid || aboveIsSkull
        val feetVisible = Utils.isBlockVisible(above)
        val headVisible = Utils.isBlockVisible(above.above())
        val headSolid = level.getBlockState(above.above()).isSolid
        if (feetVisible && headVisible) {
            if (!feetFree || headSolid && !aboveIsSkull) {
                if (OerConfig.displayUnuseableBlocks) RenderUtils.drawFilledBlock(pos, OerConfig.etherwarpUnuseableBlocks)
            } else {
                RenderUtils.drawFilledBlock(pos, OerConfig.etherwarpTargetedBlock)
            }
        } else if (!feetVisible && !headVisible) {
            if (OerConfig.displayUnknownBlocks) RenderUtils.drawFilledBlock(pos, OerConfig.etherwarpUnknownBlocks)
        } else if ((!feetFree || !headSolid || aboveIsSkull) && OerConfig.displayUnuseableBlocks) {
            RenderUtils.drawFilledBlock(pos, OerConfig.etherwarpUnuseableBlocks)
        }
    }

    /**
     * Action bar: the overflow mana is merged into the mana count, or taken out for its own HUD.
     * Chat: dying forgets the boss; "ENDER NODE!" clears the nodes near the player.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type == 2.toByte()) {
            if (!OerConfig.mergeExcessMana && !OerConfig.showExcessMana) return
            val text = TextCompat.formattedText(event.message)
            val matcher = OVERFLOW_MANA_PATTERN.matcher(text)
            if (matcher.find()) {
                try {
                    val overflow = matcher.group("value").toInt()
                    if (OerConfig.mergeExcessMana) {
                        val mana = MANA_WITH_OVERFLOW_PATTERN.matcher(text)
                        if (mana.find()) {
                            val merged = "§b" + (mana.group("current").toInt() + overflow) + "/" + mana.group("max") + "✎"
                            event.message = TextCompat.fromLegacy(MANA_WITH_OVERFLOW_PATTERN.matcher(text).replaceAll(merged))
                        }
                    } else {
                        overflowMana = overflow
                        event.message = TextCompat.fromLegacy(OVERFLOW_MANA_PATTERN.matcher(text).replaceAll(""))
                    }
                } catch (_: NumberFormatException) {
                    overflowMana = 0
                }
            } else if (!text.contains("NOT ENOUGH MANA")) {
                overflowMana = 0
            }
            return
        }
        val unformatted = event.message.string
        if (unformatted.contains(":")) return
        if (unformatted.contains("You died")) {
            DelayedTask({
                markedBoss = null
                ownBoss = null
                highlightedEntities.clear()
                hiddenEntities.clear()
                VoidgloomHud.bossActive = false
                MiscFeatures.enderEyeWarningShown = false
                SlayerDropFeatures.lastRngTime = -1L
            }, 20)
        }
        if (unformatted.contains("ENDER NODE!")) {
            val player = Minecraft.getInstance().player ?: return
            val position = legacyBlockPos(player)
            enderNodes.removeIf { it.distSqr(position) < 30.0 }
        }
    }

    /** Max mana jumping by half (above the base 100) is the Final Destination proc. */
    @SubscribeEvent
    fun onChatPacketReceived(event: ChatPacketReceivedEvent) {
        if (event.type != 2.toByte() || !LocationTracker.onSkyblock) return
        val text = TextCompat.formattedText(event.message)
        if (!text.contains("✎")) return
        val matcher = MANA_PATTERN.matcher(text)
        if (!matcher.find()) return
        val totalMana = matcher.group("totalMana").toInt()
        if (OerConfig.showFinalDestinationDisplay && totalMana > lastTotalMana) {
            val ratio = (totalMana - 100).toDouble() / (lastTotalMana - 100)
            if (ratio < 1.51 && ratio > 1.49) checkFinalDestination()
        }
        lastTotalMana = totalMana
    }

    /** Witch particles over obsidian or end stone are ender nodes. */
    @SubscribeEvent
    fun onSpawnParticle(event: SpawnParticleEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.THE_END || !OerConfig.approximateEnderNodes) return
        if (event.type != ParticleTypes.WITCH) return
        val level = Minecraft.getInstance().level ?: return
        var pos = BlockPos.containing(event.x, event.y, event.z).below()
        if (!level.getBlockState(pos.above()).isAir) pos = pos.above()
        val state = level.getBlockState(pos)
        if (state.`is`(Blocks.OBSIDIAN) || state.`is`(Blocks.END_STONE)) enderNodes.add(pos)
    }

    override fun onTick() {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val level = mc.level ?: return
        if (OerConfig.showSoulFlowDisplay || OerConfig.showFinalDestinationDisplay) readInventory(player.inventory.nonEquipmentItems)
        if (OerConfig.showOnlyForOwnBoss && !MiscFeatures.enderEyeWarningShown) {
            val marked = markedBoss
            if (!OerConfig.pickBlockMarkBoss || marked != null && (marked.isRemoved || marked.distanceToSqr(player) > 900.0)) {
                markedBoss = null
                ownBoss = null
                VoidgloomHud.bossActive = false
                highlightedEntities.clear()
                return
            }
        }
        if (!OerConfig.highlightBeaconBlocks && !OerConfig.showVoidgloomInfo && !OerConfig.highlightEndermenStages && !OerConfig.hideBeamAttack) return
        val skulls = HashSet<Entity>()
        val endermen = level.getEntitiesOfClass(
            Enderman::class.java,
            AABB(player.x - 10.0, player.y - 10.0, player.z - 10.0, player.x + 10.0, player.y + 5.0, player.z + 10.0),
        )
        val marked = markedBoss
        val noBoss = if (!OerConfig.showOnlyForOwnBoss || !MiscFeatures.enderEyeWarningShown) {
            if (OerConfig.pickBlockMarkBoss) marked == null || marked.isRemoved || marked.distanceToSqr(player) > 900.0 else endermen.isEmpty()
        } else {
            marked == null && endermen.isEmpty()
        }
        if (noBoss) {
            VoidgloomHud.bossActive = false
            VoidgloomHud.skullsNearby = false
            VoidgloomHud.hitPhase = false
            VoidgloomHud.beaconTimer = ""
            ownBoss = null
            highlightedEntities = skulls
            hiddenEntities.clear()
            return
        }
        if (VoidgloomHud.holdingBeacon) VoidgloomHud.lastBeaconTime = System.currentTimeMillis()
        for (enderman in if (marked != null) listOf(marked) else endermen) {
            val stands = Utils.getArmorStandsAbove(enderman) ?: continue
            for (stand in stands) {
                val name = TextCompat.formattedText(stand.name)
                if (!name.contains("Voidgloom Seraph")) continue
                VoidgloomHud.bossActive = true
                ownBoss = enderman
                VoidgloomHud.bossHealth = name
                VoidgloomHud.hitPhase = name.contains("Hit")
                VoidgloomHud.holdingBeacon = enderman.carriedBlock?.`is`(Blocks.BEACON) == true
            }
        }
        val boss = ownBoss
        if (VoidgloomHud.bossActive && boss != null) {
            val stands = level.getEntitiesOfClass(
                ArmorStand::class.java,
                AABB(boss.x - 16.0, boss.y - 3.0, boss.z - 16.0, boss.x + 16.0, boss.y + 10.0, boss.z + 16.0),
            )
            var found = false
            for (stand in stands) {
                if (EquipmentSlot.entries.any { isBossSkull(stand.getItemBySlot(it)) }) {
                    found = true
                    if (OerConfig.highlightSkullTextures == 2) skulls.add(stand)
                }
                if (OerConfig.highlightSkullTextures != 2 && found) break
            }
            VoidgloomHud.skullsNearby = found
        }
        if (OerConfig.hideBeamAttack && boss != null) {
            hiddenEntities.clear()
            hiddenEntities.addAll(
                level.getEntitiesOfClass(Guardian::class.java, AABB(boss.x - 2.0, boss.y - 4.0, boss.z - 2.0, boss.x + 2.0, boss.y + 4.0, boss.z + 2.0)),
            )
        }
        highlightedEntities = skulls
    }

    private fun isBossSkull(stack: ItemStack) =
        !stack.isEmpty && stack.`is`(Items.PLAYER_HEAD) && Utils.getSkullTexture(stack)?.contains(SKULL_TEXTURE) == true

    /** Soulflow from the Soulflow items' lore (one less is a Final Destination proc) and the active items. */
    private fun readInventory(items: List<ItemStack>) {
        for (stack in items) {
            if (stack.isEmpty) continue
            val id = Utils.getSkyblockId(stack)
            if (id in SoulflowHud.SOULFLOW_ITEMS) {
                for (line in Utils.getLore(stack)) {
                    if (line.contains("Internalized")) {
                        val matcher = SOULFLOW_PATTERN.matcher(Utils.stripFormatting(line))
                        if (!matcher.find()) continue
                        val value = matcher.group("value")
                        if (value != SoulflowHud.soulflow) {
                            try {
                                if (SoulflowHud.soulflow.replace(",", "").toInt() - value.replace(",", "").toInt() == 1) checkFinalDestination()
                            } catch (_: NumberFormatException) {
                            }
                        }
                        SoulflowHud.soulflow = value
                    } else if (line.contains("Enabled")) {
                        SoulflowHud.supercellActive = line.contains("On")
                    }
                }
            }
            if (OerConfig.showSoulFlowDisplay && OerConfig.showActiveItems) {
                when (id) {
                    "POCKET_ESPRESSO_MACHINE" ->
                        Utils.getLore(stack).filter { it.contains("Enabled") }.forEach { SoulflowHud.espressoActive = it.contains("On") }
                    "HANDY_BLOOD_CHALICE" ->
                        Utils.getLore(stack).filter { it.contains("Enabled") }.forEach { SoulflowHud.chaliceActive = it.contains("On") }
                }
            }
        }
    }
}
