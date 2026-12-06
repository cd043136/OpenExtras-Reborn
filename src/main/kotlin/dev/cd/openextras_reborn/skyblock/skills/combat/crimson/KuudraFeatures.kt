package dev.cd.openextras_reborn.skyblock.skills.combat.crimson

import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderLivingEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Giant
import net.minecraft.world.entity.monster.cubemob.MagmaCube
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock

/**
 * Kuudra: beams over the supply crates, the dropship bomb warning, Kuudra's health, the perk
 * shop coloured by what the tokens buy, and custom splits for Kuudra (floor 10).
 *
 * Ported from OpenExtras skyblock.skills.combat.crimson.KuudraFeatures.
 */
object KuudraFeatures : ChatListener {
    private val COST_PATTERN = Regex("Cost( to unlock)?: (?<cost>\\d+) Tokens")
    private val TOKENS_PATTERN = Regex("Tokens: (?<tokens>\\d+)")
    private val SUPPLY_TEXTURES = setOf(
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDVjNmRjMmJiZjUxYzM2Y2ZjNzcxNDU4NWE2YTU2ODNlZjJiMTRkNDdkOGZmNzE0NjU0YTg5M2Y1ZGE2MjIifX19",
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNWQ3OGE5NWIxYmU1ODU5M2EwM2NmMTQ3MjYzYmRhM2I4YjM0Njg5OWJlMTEwZDMxNDY1ZWQyZmViYzBiZDEwIn19fQ==",
    )

    /** Giants and magma cubes drawn this frame; their extras are drawn with the world. */
    private val drawnEntities = ArrayList<LivingEntity>()
    private var buildPhaseStarted = false
    private var dropshipSeen = false
    private var tokens = 0

    fun init() {
        ChatDispatcher.register(this)
        SlotHighlighter.addBackgroundHighlighter(::perkColor)
    }

    private fun inHollow() = LocationTracker.subLocation.contains("Kuudra's Hollow")

    fun onScoreboardLine(text: String) {
        if (!inHollow() || !OerConfig.colorKuudraShopBackground || !text.contains("Tokens")) return
        TOKENS_PATTERN.find(text)?.let { tokens = it.groups["tokens"]!!.value.toInt() }
    }

    @SubscribeEvent
    fun onRenderLivingPre(event: RenderLivingEvent.Pre) {
        if (!LocationTracker.onSkyblock || !inHollow()) return
        if (event.entity is Giant || event.entity is MagmaCube) drawnEntities.add(event.entity)
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        try {
            if (!LocationTracker.onSkyblock || !inHollow()) return
            for (entity in drawnEntities) {
                when (entity) {
                    is Giant -> renderGiant(entity, event.partialTicks)
                    is MagmaCube -> renderKuudraHealth(entity)
                }
            }
        } finally {
            drawnEntities.clear()
        }
    }

    /** A giant holding a supply crate's head gets a beam; one holding TNT near the ballista warns. */
    private fun renderGiant(giant: Giant, partialTicks: Float) {
        if (!OerConfig.displaySupplyWaypoints && !OerConfig.dropshipWarning) return
        val held = giant.mainHandItem
        if (held.isEmpty) return
        if ((held.item as? BlockItem)?.block is AbstractSkullBlock) {
            if (OerConfig.displaySupplyWaypoints && Utils.getSkullTexture(held) in SUPPLY_TEXTURES) {
                val pos = BlockPos.containing(giant.x, giant.y + 0.5, giant.z).offset(-2, 8, 5)
                RenderUtils.drawBeaconBeam(pos, 1810494059, partialTicks)
            }
        } else if (held.`is`(Items.TNT) && OerConfig.dropshipWarning && (!OerConfig.firstDropshipOnly || !dropshipSeen)) {
            val dx = giant.x - -102.8
            val dz = giant.z - -109.6
            val radius = OerConfig.dropshipWarningRadius
            if (dx * dx + dz * dz < radius * radius) {
                HudManager.showWarningTitle("Bomb Dropping", 1)
                dropshipSeen = true
            }
        }
    }

    /** Kuudra (the size 30 magma cube): its health over it, once above the lava or built. */
    private fun renderKuudraHealth(cube: MagmaCube) {
        if (!OerConfig.displayKuudraHealth) return
        if (cube.y <= 75.0 && !buildPhaseStarted) return
        if (cube.size != 30) return
        val maxHealth = Utils.getBaseMaxHealth(cube)
        if (maxHealth < 100000.0f || maxHealth > 2.0e9f) return
        val health = cube.health
        val fraction = health / maxHealth
        val color = when {
            fraction > 0.7 -> "a"
            fraction > 0.3 -> "e"
            else -> "c"
        }
        RenderUtils.drawWorldText(
            cube.x, cube.y - 3.0 + cube.size / 2.0f, cube.z,
            "§" + color + HudRenderable.formatCompact(health.toDouble()) + "/§a" + HudRenderable.formatCompact(maxHealth.toDouble()) + "§c❤",
            3.0f,
        )
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!inHollow()) return
        if (OerConfig.showCustomSplits && OerConfig.editCustomSplitFloor == 10) {
            DungeonScoreCalculator.onChatForSplits(event)
            if (cleanText == "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!") {
                DungeonFeatures.dungeonStartTime = System.currentTimeMillis()
            }
        }
        if (cleanText == "[NPC] Elle: A fleet of Dropships are approaching! Take them down before it's too late!") {
            dropshipSeen = false
        } else if (cleanText == "[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!") {
            buildPhaseStarted = true
        }
        if (!containsColon && (cleanText.contains("Starting in 4 seconds.") || cleanText.contains("KUUDRA DOWN!"))) {
            tokens = 0
            buildPhaseStarted = false
        }
    }

    /** Perk Menu items: green when the tokens cover the cost, red when not; maxed perks stay plain. */
    private fun perkColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !inHollow() || !chestName.contains("Perk Menu") || !OerConfig.colorKuudraShopBackground) return 0
        val lore = Utils.getLore(stack)
        var costLine = ""
        for (line in lore.asReversed()) {
            if (line.contains("Cost:")) {
                costLine = line
                break
            }
            if (line.contains("MAXED")) break
        }
        if (costLine.isEmpty()) return 0
        val cost = COST_PATTERN.find(Utils.stripFormatting(costLine))?.groups?.get("cost")?.value?.toInt() ?: return 0
        return if (cost <= tokens) ColorUtils.rgbaToInt(0, 255, 0, 127) else ColorUtils.rgbaToInt(255, 0, 0, 127)
    }
}
