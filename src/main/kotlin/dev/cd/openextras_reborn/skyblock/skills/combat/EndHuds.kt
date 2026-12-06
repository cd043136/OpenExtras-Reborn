package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.tracker.DragonTracker
import dev.cd.openextras_reborn.common.tracker.GolemTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.StatLine
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * Voidgloom Display: the boss's health, hit phase, beacon and skulls; a placed beacon replaces it
 * with a large warning and the time until it explodes.
 *
 * Ported from OpenExtras skyblock.skills.combat.VoidgloomHud.
 */
class VoidgloomHud : HudElement("Voidgloom Display", 0.4f, 0.4f) {
    override fun getHeight() = 50
    override fun getWidth() = mc.font.width("Voidgloom Seraph 50 Hits  ")
    override fun isEnabled() = OerConfig.showVoidgloomInfo || OerConfig.showBeaconWarning

    override fun render() {
        currentRow = 0
        if (!(OerConfig.pickBlockMarkBoss && EndFeatures.markedBoss != null || !OerConfig.showOnlyForOwnBoss || MiscFeatures.enderEyeWarningShown)) return
        if (!bossActive) return
        if (OerConfig.showBeaconWarning && EndFeatures.hasBeacons()) {
            val pose = HudManager.graphics.pose()
            pose.scale(2.0f, 2.0f)
            drawStyledString("Beacon Placed!!!", (getWidth() / 4.0f - mc.font.width("Beacon Placed!!!") / 2.0f).toInt(), 0, 16711680)
            val seconds = ((beaconExplodeTime - System.currentTimeMillis()).toFloat() / 1000.0f).coerceAtLeast(0.0f)
            beaconTimer = "§5" + Utils.truncateOrPadZeros(seconds.toString(), 5) + "s"
            drawStyledString(beaconTimer, (getWidth() / 4.0f - mc.font.width(beaconTimer) / 2.0f).toInt(), 10, 16711680)
            pose.scale(0.5f, 0.5f)
            return
        }
        if (OerConfig.showBeaconWarning) beaconTimer = ""
        if (OerConfig.showVoidgloomInfo) {
            drawRow(12879387, bossHealth, "")
            drawRow(16711680, "Hit Phase: " + if (hitPhase) "§6YES" else "§cNO", "")
            drawRow(65280, "Holding Beacon: " + if (holdingBeacon) "§6YES" else "§cNO", "")
            drawRow(65280, "Beacon Placed: " + if (EndFeatures.hasBeacons()) "§6YES" else "§cNO", "")
            drawRow(261247, "Skulls Nearby: " + if (skullsNearby) "§6YES" else "§cNO", "")
        }
    }

    override fun renderPreview() {
        currentRow = 0
        drawStyledString("Voidgloom Seraph HP", 0, 0, 12879387)
        currentRow++
        drawRow(16711680, "Hit Phase:", "§cNO")
        drawRow(65280, "Holding Beacon:", "§cNO")
        drawRow(65280, "Beacon Placed:", "§cNO")
        drawRow(261247, "Skulls Nearby:", "§cNO")
    }

    companion object {
        var bossHealth = ""
        var beaconTimer = ""
        var beaconExplodeTime = -1L
        var bossActive = false
        var hitPhase = false
        var holdingBeacon = false
        var lastBeaconTime = -1L
        var skullsNearby = false
    }
}

/**
 * Soul Flow Display: the internalized Soulflow and, with Show Active Items, which of the Chalice,
 * Espresso Machine and Supercell are on.
 *
 * Ported from OpenExtras skyblock.skills.combat.SoulflowHud.
 */
class SoulflowHud : HudElement("Soul Flow Display", 0.7f, 0.7f, 2.0f) {
    override fun getHeight(): Int {
        if (!OerConfig.showActiveItems) return 20
        return 20 + listOf(espressoActive, chaliceActive, supercellActive).count { it } * 20
    }

    override fun getWidth() = 40
    override fun isEnabled() = LocationTracker.onSkyblock && OerConfig.showSoulFlowDisplay

    override fun render() {
        currentRow = 0
        val pose = HudManager.graphics.pose()
        renderItemStack(SOULFLOW_ICON)
        pose.translate(15.0f, 0.0f)
        drawString("§3⸎$soulflow", 0, 4, 61680)
        pose.translate(-15.0f, 0.0f)
        if (!OerConfig.showActiveItems) return
        var y = 20
        for ((active, icon) in listOf(chaliceActive to CHALICE_ICON, espressoActive to ESPRESSO_ICON, supercellActive to SUPERCELL_ICON)) {
            if (!active) continue
            pose.translate(0.0f, y.toFloat())
            renderItemStack(icon)
            drawString("§c Active", 15, 4, 61680)
            pose.translate(0.0f, -y.toFloat())
            y += 20
        }
    }

    override fun renderPreview() = render()

    companion object {
        private val SOULFLOW_ICON by lazy {
            Utils.createSkull("Soul Stack", "RAW_SOULFLOW", Utils.randomUuid(), "813ff0fbc8171a3062b6bd5cacf7aa2efdfe8de399462b2e030c9dc9c60")
        }
        private val ESPRESSO_ICON by lazy {
            Utils.createSkull("Espresso Stack", "POCKET_ESPRESSO_MACHINE", Utils.randomUuid(), "666070ce03a545ee4d263bcf27f36338d249d7cb7a2376f92c1673ae134e04b6")
        }
        private val CHALICE_ICON by lazy {
            Utils.createSkull("Chalice Stack", "HANDY_BLOOD_CHALICE", Utils.randomUuid(), "431cd7ed4e4bf07c3dfd9ba498708e730e69d807335affabc12d87ff542f6a88")
        }
        private val SUPERCELL_ICON by lazy {
            Utils.createSkull("Soulflow Stack", "SOULFLOW_SUPERCELL", Utils.randomUuid(), "468c1fa4a21ba4f27dcb30ab3bfab0dc22a1e4fcf9ed12c1d7a70feb07f8d7ae")
        }
        val SOULFLOW_ITEMS = setOf("SOULFLOW_SUPERCELL", "SOULFLOW_BATTERY", "SOULFLOW_PILE")

        /** The Soulflow value as the lore shows it, with its commas. */
        @JvmField var soulflow = "0"
        var espressoActive = false
        var chaliceActive = false
        var supercellActive = false
    }
}

/**
 * Dragon Loot: the last four dragons, dragons since each rare drop and eyes placed.
 *
 * Ported from OpenExtras skyblock.skills.combat.DragonHud.
 */
class DragonHud : HudElement("Dragon Loot", 0.575f, 0.536f) {
    override fun getHeight() = lineHeightsOf(DragonTracker.recentDragons.size + LINES.size + 4)
    override fun getWidth() = charWidthsOf("Recent Drags:   ".length)
    override fun isEnabled() = OerConfig.showDragonCounter
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.THE_END

    override fun render() {
        currentRow = 0
        drawRow(16733525, "Recent Drags:", "")
        for (dragon in DragonTracker.recentDragons) drawRow(dragonColor(dragon), "§c●§r $dragon", "")
        currentRow++
        drawRow(5592575, "§lDrags Since:", "")
        drawStatLines(LINES, DragonTracker.dropsSince)
        drawCountRow(11141290, "§lEyes Placed:", DragonTracker.totalPlacements)
    }

    override fun renderPreview() = render()

    private companion object {
        val LINES: Array<StatLine> =
            HudRenderable.parseStatLineArray("§9●§r§l Superior:`0`ffcd03", "§9●§r§l AOTD:`1`E32CC1", "§9●§r§l Drag Pet:`2`FFAA00")

        fun dragonColor(dragon: String): Int {
            val name = dragon.lowercase()
            return when {
                name.contains("superior") -> 16764163
                name.contains("strong") -> 16748035
                name.contains("unstable") -> 11141290
                name.contains("wise") -> 5636095
                name.contains("young") -> 16777215
                name.contains("protector") -> 11184810
                name.contains("old") -> 5592405
                else -> 16755200
            }
        }
    }
}

/**
 * Golem Loot: Endstone Protector kills and drops, and zealots killed.
 *
 * Ported from OpenExtras skyblock.skills.combat.GolemLootHud.
 */
class GolemLootHud : HudElement("Golem Loot", 0.565f, 0.395f) {
    override fun getHeight() = 80
    override fun getWidth() = mc.font.width("§lGolems Killed: §l100")
    override fun isEnabled() = OerConfig.showGolemCounter

    override fun render() {
        currentRow = 0
        drawRow(16755200, "§lGolems Killed:", "§l" + GolemTracker.golemsKilled)
        drawCountRow(16733525, "Poppies:", GolemTracker.poppies)
        drawCountRow(16777045, "Ench Endstone:", GolemTracker.enchantedEndstone)
        drawCountRow(16733695, "Crystal Frags:", GolemTracker.crystalFragments)
        drawCountRow(11141290, "Epic Golems:", GolemTracker.epicGolems)
        drawCountRow(16755200, "Leg Golems:", GolemTracker.legendaryGolems)
        drawCountRow(16764163, "Golem Cores:", GolemTracker.tierBoostCores)
        drawRow(16777045, "§lZealots:", "§l" + MiscFeatures.zealotKills)
    }

    override fun renderPreview() = render()
}

/**
 * Overflow Mana Display: the overflow mana taken out of the action bar.
 *
 * Ported from OpenExtras skyblock.skills.combat.OverflowManaHud.
 */
class OverflowManaHud : HudElement("Overflow Mana Display", 0.6f, 0.9f) {
    override fun getHeight() = 20
    override fun getWidth() = 35
    override fun isEnabled() = LocationTracker.onSkyblock && OerConfig.showExcessMana && !OerConfig.mergeExcessMana
    override fun render() = drawString("§3+ ʬ" + EndFeatures.overflowMana, 0, 5, 61680)
    override fun renderPreview() = render()
}

/**
 * Final Destination Display: whether the armor's ability procced in the last 5 seconds.
 *
 * Ported from OpenExtras skyblock.skills.combat.FinalDestinationHud.
 */
class FinalDestinationHud : HudElement("Final Destination Display", 0.7f, 0.8f, 1.0f) {
    override fun getHeight() = 20
    override fun getWidth() = 100
    override fun isEnabled() = LocationTracker.onSkyblock && OerConfig.showFinalDestinationDisplay
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.THE_END

    override fun render() {
        currentRow = 0
        val pose = HudManager.graphics.pose()
        renderItemStack(ICON)
        pose.translate(15.0f, 0.0f)
        val active = System.currentTimeMillis() - EndFeatures.finalDestinationProcTime < 5000L
        drawString("§3FD: " + if (active) "§aActive" else "§cInactive!", 0, 4, 61680)
        pose.translate(-15.0f, 0.0f)
    }

    override fun renderPreview() = render()

    private companion object {
        val ICON by lazy { ItemStack(Items.NETHER_STAR) }
    }
}
