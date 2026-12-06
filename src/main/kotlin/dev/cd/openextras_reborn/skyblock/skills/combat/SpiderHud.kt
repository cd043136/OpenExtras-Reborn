package dev.cd.openextras_reborn.skyblock.skills.combat

import dev.cd.openextras_reborn.common.tracker.TarantulaTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * Spider Tracker: Arachne's health tag and the Arachne kills, souls, pets and soul string, in the
 * Spider's Den.
 *
 * Ported from OpenExtras skyblock.skills.combat.SpiderHud (SpiderFeatures only created it; its
 * kill combo count was never read).
 */
class SpiderHud : HudElement("Spider Tracker", 0.4f, 0.2f), TickListener {
    private var bossStatus = ""

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = (if (OerConfig.showArachneHp) 10 else 0) + if (OerConfig.showArachneCounter) 50 else 0
    override fun getWidth() = mc.font.width("[Lvl500] Arachne 3.5m   ")
    override fun isEnabled() = OerConfig.showArachneCounter || OerConfig.showArachneHp
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.SPIDERS_DEN

    override fun render() {
        currentRow = 0
        if (OerConfig.showArachneHp) drawRow(16777215, bossStatus, "")
        if (OerConfig.showArachneCounter) {
            drawCountRow(10893547, "Kills:", TarantulaTracker.kills)
            drawCountRow(3699179, "Souls:", TarantulaTracker.souls)
            drawCountRow(15445816, "Leg Pets:", TarantulaTracker.legendaryPets)
            drawCountRow(15415504, "Epic Pets:", TarantulaTracker.epicPets)
            drawCountRow(2269875, "Soul String:", TarantulaTracker.string)
        }
    }

    override fun renderPreview() = render()

    /** The last level 300 or 500 Arachne tag in the world; cleared when there are no armor stands. */
    override fun onTick() {
        if (LocationTracker.currentIsland != SkyblockIsland.SPIDERS_DEN || !OerConfig.showArachneHp) return
        val level = mc.level ?: return
        val stands = level.entitiesForRendering().filterIsInstance<ArmorStand>()
        if (stands.isEmpty()) {
            bossStatus = ""
            return
        }
        for (stand in stands) {
            val name = TextCompat.formattedText(stand.name)
            if (name.contains("Arachne") && (name.contains("Lv500") || name.contains("Lv300"))) bossStatus = name
        }
    }
}
