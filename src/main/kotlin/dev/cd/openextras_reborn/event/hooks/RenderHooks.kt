package dev.cd.openextras_reborn.event.hooks

import com.mojang.blaze3d.vertex.PoseStack
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.render.OerEntityRenderState
import dev.cd.openextras_reborn.common.tracker.MiningTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.features.ContainerFeatures
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.features.dungeons.F7BossFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.skills.combat.DianaHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.EndFeatures
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.BlazeSlayerHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonMinibossTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.LerpingBossEvent
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.block.FluidModel
import net.minecraft.client.renderer.block.FluidStateModelSet
import net.minecraft.client.renderer.blockentity.state.ChestRenderState
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.tags.FluidTags
import net.minecraft.util.ARGB
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.golem.IronGolem
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.monster.Guardian
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import java.text.NumberFormat
import kotlin.math.abs

/**
 * Entity, block entity, fluid, boss bar and title changes made while the game draws.
 *
 * Ported from OpenExtras render.MixinRendererLivingEntity, MixinModelBlaze, MixinModelIronGolem,
 * MixinRenderBlaze, MixinRender, MixinRenderLightningBolt, MixinLayerCustomHead,
 * MixinLayerArmorBase, MixinRenderGuardian, MixinTileEntityChestRenderer,
 * MixinBlockFluidRenderer, MixinRenderEntityItem, MixinBossStatus, MixinGuiIngameForge,
 * MixinEntityRenderer, MixinEffectRenderer, MixinRenderGlobal and MixinGuiChest.
 */
object RenderHooks {
    private const val SOLVER_RED = 0xFFFF0000.toInt()
    private const val SOLVER_GREEN = 0xFF00FF00.toInt()
    private const val MIMIC_CHEST = 0xFFD311FA.toInt()

    // ---- Entity colours ----

    /**
     * Works out the colour an entity is drawn in and whether its red hurt flash shows.
     *
     * OpenExtras coloured models two ways: a plain colour for the blaze solver and red Gaias,
     * and the colour overlay (`getColorMultiplier`) for the rest. The overlay blended the texture
     * towards the colour by its alpha; here it becomes a multiply of the same strength.
     */
    @JvmStatic
    fun extractLivingEntity(entity: LivingEntity, state: LivingEntityRenderState) {
        var tint = modelColor(entity)
        var hideHurt = false
        var overlay: Int? = null
        if (LocationTracker.onSkyblock) {
            if (LocationTracker.currentIsland == SkyblockIsland.CRIMSON_ISLE && (OerConfig.colorAshfangBlazes || OerConfig.colorBlazeSlayerMobs)) {
                val attunement = BlazeSlayerHelper.entityAttunements[entity]
                if (OerConfig.colorBlazeSlayerMobs && attunement != null) {
                    hideHurt = true
                    overlay = attunement.color or 0x40000000
                } else if (attunement == null && OerConfig.colorAshfangBlazes) {
                    val minion = CrimsonMinibossTracker.ashfangMinions[entity]
                    if (minion != null) {
                        hideHurt = true
                        overlay = minion.color or 0x40000000
                    }
                }
            }
            if (entity is EnderDragon) {
                if (OerConfig.hideEnderDragonHurtEffect) hideHurt = true
                val type = F7BossFeatures.dragonTypes[entity]
                if (OerConfig.ignoreUnneededDragons && type != null && type.complete) {
                    overlay = 0xB0000000.toInt()
                } else if (OerConfig.colorDragonHealth) {
                    if (Utils.getBaseMaxHealth(entity) == 9.0E8f) {
                        val health = entity.health
                        overlay = when {
                            health > 5.0E8f -> -1338581453
                            health > 3.0E8f -> -1329534156
                            health > OerConfig.customDragonHealthColor * 1000000 -> -1326732492
                            else -> -1325465600
                        }
                    }
                } else if (OerConfig.colorDragonElement && type != null) {
                    overlay = type.color or 0xB0000000.toInt()
                }
            }
            if ((OerConfig.hideEndermanHurtEffects || OerConfig.highlightEndermenStages) && entity === EndFeatures.ownBoss) {
                if (OerConfig.hideEndermanHurtEffects) hideHurt = true
                if (OerConfig.highlightEndermenStages) {
                    overlay = when {
                        EndFeatures.hasBeacons() -> -1325465600
                        EndFeatures.isHitPhase() -> -1325413599
                        EndFeatures.areSkullsNearby() -> -1337082927
                        else -> -1337077341
                    }
                }
            }
        }
        if (hideHurt) state.hasRedOverlay = entity.deathTime > 0
        // The red hurt flash took the place of the overlay colour while it showed.
        if (overlay != null && ARGB.alpha(overlay) > 0 && !state.hasRedOverlay) tint = ARGB.multiply(tint, overlayTint(overlay))
        (state as OerEntityRenderState).setOerTint(tint)
    }

    /** The blaze solver's blazes and red Gaias, in a flat colour. */
    private fun modelColor(entity: LivingEntity): Int {
        if (MiscFeatures.inDungeon && OerConfig.blazeSolver) {
            val solver = DungeonFeatures.blazeSolver
            when {
                solver.highestHpBlaze != null && entity === solver.highestHpBlaze -> return SOLVER_RED
                solver.lowestHpBlaze != null && entity === solver.lowestHpBlaze -> return SOLVER_GREEN
                OerConfig.showNextBlaze && solver.nextBlaze != null && entity === solver.nextBlaze -> return OerConfig.nextBlazeColor
            }
        }
        if (OerConfig.showRedGaias && entity is IronGolem) {
            val stage = DianaHelper.golemStages.getOrDefault(entity, 0)
            if (stage >= 5) {
                val fraction = entity.health / entity.maxHealth
                val red = when {
                    fraction <= 0.33333334f -> stage == 7
                    fraction <= 0.6666667f -> stage == 6
                    else -> stage == 5
                }
                if (red) return SOLVER_RED
            }
        }
        return -1
    }

    // TODO(port): 1.8.9 blended the texture towards the overlay colour; this multiplies by a colour
    //  of the same strength, so dark colours darken rather than recolour.
    private fun overlayTint(color: Int): Int {
        val a = ARGB.alpha(color) / 255f
        fun channel(value: Int) = (1f - a) + a * (value / 255f)
        return ARGB.colorFromFloat(1f, channel(ARGB.red(color)), channel(ARGB.green(color)), channel(ARGB.blue(color)))
    }

    @JvmStatic
    fun modelTint(state: LivingEntityRenderState, tint: Int): Int {
        val extra = (state as OerEntityRenderState).getOerTint()
        return if (extra == -1) tint else ARGB.multiply(tint, extra)
    }

    /** The blaze solver's white blazes, so its colours show on the whole blaze. */
    @JvmStatic
    fun blazeTexture(): Identifier? =
        if (MiscFeatures.inDungeon && OerConfig.blazeSolver && !OerConfig.showVanillaBlazes) GeneratedTextures.blankBlaze() else null

    // ---- Shadows, fire, layers ----

    @JvmStatic
    fun finalizeEntity(entity: Entity, state: EntityRenderState) {
        if (OerConfig.hideWitherBornShadows && entity is WitherBoss && entity.invulnerableTicks == 800) {
            state.shadowRadius = 0f
            state.shadowPieces.clear()
        }
        if (OerConfig.hideFireDisplay && LocationTracker.onSkyblock) state.displayFireAnimation = false
    }

    @JvmStatic
    fun hideLightning(): Boolean = OerConfig.hideLightning && LocationTracker.onSkyblock

    @JvmStatic
    fun hideHeadLayer(state: LivingEntityRenderState): Boolean = OerConfig.hideDisplayedArmor != 0 && state is AvatarRenderState

    @JvmStatic
    fun hideArmorLayer(state: LivingEntityRenderState): Boolean = OerConfig.hideDisplayedArmor == 2 && state is AvatarRenderState

    /** Guardian lasers in the End, except from guardians the mod already hides. */
    @JvmStatic
    fun hideGuardianBeam(guardian: Guardian): Boolean =
        OerConfig.hideBeamAttack && LocationTracker.areaName.contains("End") && guardian !in EndFeatures.hiddenEntities

    // ---- Block entities and fluids ----

    @JvmStatic
    fun chestTint(state: ChestRenderState, tint: Int): Int {
        if (!MiscFeatures.inDungeon) return tint
        var result = tint
        val correct = DungeonFeatures.threeWeirdosSolver.correctChest
        if (correct != null && correct.blockPos == state.blockPos) result = SOLVER_RED
        if (OerConfig.highlightMimicChest && state.material == ChestRenderState.ChestMaterialType.TRAPPED) result = MIMIC_CHEST
        return result
    }

    @Volatile
    private var waterLava: Triple<FluidModel, FluidModel, FluidModel>? = null

    /** Lava drawn with the water textures (uncoloured, so grey, and as solid as lava). */
    @JvmStatic
    fun fluidModel(models: FluidStateModelSet, fluid: FluidState): FluidModel {
        val model = models.get(fluid)
        if (!fluid.`is`(FluidTags.LAVA) || !LocationTracker.onSkyblock || !OerConfig.changeLavaTexture) return model
        if (OerConfig.changeLavaInCrimson && LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return model
        val water = models.get(Fluids.WATER.defaultFluidState())
        val cached = waterLava
        if (cached != null && cached.first === model && cached.second === water) return cached.third
        val swapped = FluidModel(model.layer(), water.stillMaterial(), water.flowingMaterial(), null, null)
        waterLava = Triple(model, water, swapped)
        return swapped
    }

    // ---- Dropped items ----

    @JvmStatic
    fun extractItemEntity(stack: ItemStack, state: ItemEntityRenderState) {
        (state as OerEntityRenderState).setOerItemScale(bigItemScale(stack))
    }

    private fun bigItemScale(stack: ItemStack): Float {
        if (!OerConfig.bigItems || stack.componentsPatch.isEmpty) return 1f
        var rarity = 4f
        if (OerConfig.scaleWithRarity) {
            for (line in stack.get(DataComponents.LORE)?.lines() ?: emptyList()) {
                val text = TextCompat.formattedText(line)
                when {
                    text.contains("MYTHIC") || text.contains("SPECIAL") -> rarity = 10f
                    text.contains("LEGENDARY") -> rarity = 7f
                    text.contains("EPIC") -> rarity = 3f
                    text.contains("RARE") -> rarity = 1.5f
                    text.contains("UNCOMMON") -> rarity = 1.2f
                }
            }
        }
        return OerConfig.bigItemSize / 100f * rarity
    }

    /**
     * Big Items' scale and lift. As in OpenExtras, only items drawn as 3D models (blocks, heads)
     * change, not flat ones; OpenExtras also lifted them with Big Items off, which is not kept.
     */
    @JvmStatic
    fun transformItemEntity(poseStack: PoseStack, state: ItemEntityRenderState) {
        if (!OerConfig.bigItems || !state.item.usesBlockLight()) return
        val scale = (state as OerEntityRenderState).getOerItemScale()
        if (scale != 1f) poseStack.scale(scale, scale, scale)
        poseStack.translate(0.0f, 0.15f, 0.0f)
    }

    // ---- Boss bars and titles ----

    private fun inFloor7(): Boolean = MiscFeatures.inDungeon && MiscFeatures.currentFloor.contains("7")

    /** Hide Unneeded Boss Bars: the F7 boss fight's Dinnerbone and Ender Dragon bars. */
    @JvmStatic
    fun bossBars(events: Collection<LerpingBossEvent>): Collection<LerpingBossEvent> {
        if (!OerConfig.hideUnneededBossBars || !inFloor7()) return events
        return events.filter {
            val text = TextCompat.formattedText(it.name)
            !text.contains("Dinnerbone") && !text.contains("Ender Dragon")
        }
    }

    /** Show Wither Lord Health: the boss's health after its name. */
    @JvmStatic
    fun bossBarName(event: LerpingBossEvent): Component {
        val name = event.name
        if (!OerConfig.showWitherLordHealth || !inFloor7()) return name
        val text = TextCompat.formattedText(name)
        if (!Utils.containsAnyOf(text, F7BossFeatures.F7_BOSS_NAMES)) return name
        val master = MiscFeatures.currentFloor.contains("M")
        val maxHealth = when {
            text.contains("Maxor") -> if (master) 8.0E8f else 1.0E8f
            text.contains("Storm") -> if (master) 1.0E9f else 4.0E8f
            text.contains("Goldor") -> if (master) 1.2E9f else 7.5E8f
            text.contains("Necron") -> if (master) 1.4E9f else 1.0E9f
            else -> 0f
        }
        val scale = event.progress
        val color = when {
            scale <= 0.7 && scale >= 0.3 -> "§e"
            scale >= 0f -> "§c"
            else -> "§a"
        }
        return TextCompat.fromLegacy(text + " §6(" + color + HudRenderable.formatCompact((scale * maxHealth).toDouble()) + "§6)")
    }

    @JvmStatic
    fun hideTitle(title: Component?): Boolean =
        OerConfig.hideDicerMessages && title != null && TextCompat.formattedText(title).contains("DROP!")

    @JvmStatic
    fun hideHurtCamera(): Boolean = LocationTracker.onSkyblock && OerConfig.hideHurtEffects

    // ---- Blocks ----

    @JvmStatic
    fun hideBlockParticles(): Boolean = OerConfig.hideBlockDestroyParticles

    /** The arrow solver's item frames (arrows on sea lanterns) can't be looked at in F7, so they can't be hit by mistake. */
    @JvmStatic
    fun ignorePick(entity: Entity): Boolean {
        if (!OerConfig.arrowSolver || !MiscFeatures.currentFloor.contains("7")) return false
        if (entity !is ItemFrame || !entity.item.`is`(Items.ARROW)) return false
        val support = Utils.getItemFrameSupportPos(entity) ?: return false
        return entity.level().getBlockState(support).`is`(Blocks.SEA_LANTERN)
    }

    private val STONE_TYPES = setOf(
        Blocks.STONE, Blocks.GRANITE, Blocks.POLISHED_GRANITE, Blocks.DIORITE, Blocks.POLISHED_DIORITE,
        Blocks.ANDESITE, Blocks.POLISHED_ANDESITE,
    )

    /** The last block mined: stone types count as stone, polished diorite (titanium's look) as a barrier. */
    private var lastMined: Block? = null

    /** Titanium tracking from the player's own block breaking. */
    @JvmStatic
    fun onDestroyBlockProgress(id: Int, pos: BlockPos, progress: Int) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        val level = mc.level ?: return
        if (!WaypointFeatures.inMiningArea || id != 0 || progress == -1 || player.mainHandItem.isEmpty) return
        if (pos.distSqr(player.blockPosition()) >= 125.0) return
        val block = level.getBlockState(pos).block
        if (progress in 1..9) {
            lastMined = when (block) {
                Blocks.POLISHED_DIORITE -> Blocks.BARRIER
                in STONE_TYPES -> Blocks.STONE
                else -> block
            }
        } else if (progress == 10 && lastMined != Blocks.BEDROCK) {
            if (block == Blocks.BEDROCK) {
                if (lastMined == Blocks.BARRIER) MiningTracker.addTitanium()
                lastMined = block
            } else if (block in STONE_TYPES && lastMined != Blocks.STONE) {
                lastMined = Blocks.STONE
                if (OerConfig.showTitaniumWarning && block == Blocks.POLISHED_DIORITE) HudManager.showWarningTitle("Titanium!", 3)
            }
        }
    }

    // ---- Reward chest ----

    private val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance()

    /** Dungeon reward chests: the chest's profit in its title, drawn over the usual labels. */
    @JvmStatic
    fun onContainerLabels(screen: AbstractContainerScreen<*>, g: GuiGraphicsExtractor, inventoryTitle: Component, imageHeight: Int) {
        val menu = screen.menu as? ChestMenu ?: return
        if (menu.container !== ContainerFeatures.rewardChestInventory) return
        val name = screen.title.string
        val profit = ContainerFeatures.rewardChestProfit
        if (profit == ContainerFeatures.UNKNOWN_PROFIT) {
            LegacyGui.drawStringNoShadow(g, "$name: No Data Found", 8, 6, 0)
        } else {
            var text = "Profit: "
            var color = 0
            if (profit < 0) {
                color = 16730171
            } else if (profit > 0 && profit < 100000) {
                text += "+"
                color = 16580411
            } else if (profit >= 100000 && profit < 1000000) {
                text += "+"
                color = 691985
            } else if (profit >= 1000000) {
                text += "+"
                color = 3140361
            }
            LegacyGui.drawStringNoShadow(g, "$name $text${formatProfit(profit)}", 8, 6, color)
        }
        LegacyGui.drawStringNoShadow(g, inventoryTitle.string, 8, imageHeight - 96 + 2, 4210752)
    }

    private fun formatProfit(value: Int): String =
        if (abs(value) / 1000000 > 1) "${value / 100000 / 10.0}M" else NUMBER_FORMAT.format(value.toLong())
}
