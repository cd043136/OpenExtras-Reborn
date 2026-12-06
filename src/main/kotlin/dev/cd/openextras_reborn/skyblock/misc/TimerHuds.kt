package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import dev.cd.openextras_reborn.skyblock.skills.SkillGainTracker
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.regex.Pattern

/**
 * Cookie Timer: the Booster Cookie time left, read from the tab list footer.
 *
 * Ported from OpenExtras skyblock.misc.CookieTimerHud.
 */
class CookieTimerHud : HudElement("Cookie Timer", 0.8f, 0.2f), TickListener {
    private var timerText = "Not Active!"
    private var active = false

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 20
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.showCookieTimer

    override fun render() {
        currentRow = 0
        renderItemStack(ICON)
        drawStyledString((if (active) "§a" else "§c") + timerText, 20, HudManager.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()

    override fun onTick() {
        val footer = mc.gui.hud.tabList.footer ?: return
        val parts = TextCompat.formattedText(footer).split("\n")
        for (i in parts.indices) {
            if (parts[i] != "§r§r§d§lCookie Buff§r" || i + 1 >= parts.size) continue
            val text = parts[i + 1]
            if (text.contains("Not active!")) {
                active = false
                timerText = "Not Active!"
                return
            }
            active = true
            val cleanText = Utils.stripFormatting(text)
            val matcher = DURATION_PATTERN.matcher(cleanText)
            while (matcher.find()) {
                if (matcher.group("val") != "0") {
                    timerText = "> " + matcher.group()
                    return
                }
            }
            timerText = cleanText
            return
        }
    }

    private companion object {
        val ICON: ItemStack by lazy { Utils.withSkyblockId(ItemStack(Items.COOKIE), "BOOSTER_COOKIE") }
        val DURATION_PATTERN: Pattern = Pattern.compile("(?<val>\\d+)[ydhm]")
    }
}

/**
 * Jerry Timer: time until the next Jerry can spawn (6 minutes after the last).
 *
 * Ported from OpenExtras skyblock.misc.JerryTimerHud.
 */
class JerryTimerHud : HudElement("Jerry Timer", 0.95f, 0.2f), TickListener {
    private var timerText = "6:00"

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 20
    override fun getWidth() = 60
    override fun isEnabled() = OerConfig.jerryTimer

    override fun render() {
        renderItemStack(ICON)
        val pose = HudManager.graphics.pose()
        pose.translate(getWidth() / 4.0f, 0.0f)
        drawString(timerText, 0, HudManager.font.lineHeight / 2, 61680)
        pose.translate(-getWidth() / 4.0f, 0.0f)
    }

    override fun renderPreview() = render()

    override fun onTick() {
        timerText = if (lastJerryTime == -1L) "Ready!" else HudRenderable.formatCooldown(lastJerryTime, 360L)
    }

    companion object {
        // 1.8.9 spawn egg damage 120 is the villager egg.
        private val ICON by lazy { ItemStack(Items.VILLAGER_SPAWN_EGG) }
        @JvmField var lastJerryTime = -1L
    }
}

/**
 * Cake Timer: time left on the Century Cake buffs (48 hours).
 *
 * Ported from OpenExtras skyblock.misc.CakeTimerHud.
 */
class CakeTimerHud : HudElement("Cake Timer", 0.1f, 0.1f), TickListener {
    private var timerText = ""

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 18
    override fun getWidth() = 60
    override fun isEnabled() = OerConfig.centuryCakeTimer

    override fun render() {
        if (timerText.isEmpty()) return
        currentRow = 0
        renderItemStack(ICON)
        drawStyledString(timerText, 20, HudManager.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()

    override fun onTick() {
        timerText = HudRenderable.formatCooldown(PersistentValues.lastCenturyCake, 172800L)
    }

    private companion object {
        val ICON by lazy { ItemStack(Items.CAKE) }
    }
}

/**
 * Pelt Display: the Trapper pelts from the tab list, on The Farming Islands.
 *
 * Ported from OpenExtras skyblock.misc.PeltHud.
 */
class PeltHud : HudElement("Pelt Display", 0.8f, 0.3f), SlowTickListener {
    private var peltsText = "§50"

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 20
    override fun getWidth() = 100
    override fun isEnabled() = OerConfig.showTrapperHides
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.FARMING_ISLANDS

    override fun render() {
        currentRow = 0
        renderItemStack(ICON)
        drawStyledString(peltsText, 20, HudManager.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()

    override fun onTick() {
        if (LocationTracker.areaName != "The Farming Islands") return
        for (line in ScoreboardUtils.tabListLines) {
            val matcher = PELTS_PATTERN.matcher(line)
            if (matcher.find()) peltsText = "§5" + matcher.group("pelts")
        }
    }

    private companion object {
        val PELTS_PATTERN: Pattern = Pattern.compile("§r §r§fPelts: §r§5(?<pelts>[\\d,.]+)§r")
        val ICON by lazy { ItemStack(Items.LEATHER) }
    }
}

/**
 * Custom Skill Display: the last skill XP gain for 5 seconds, with the skill's icon.
 *
 * Ported from OpenExtras skyblock.misc.CustomSkillHud.
 */
class CustomSkillHud : HudElement("Custom Skill Display", 0.45f, 0.7f) {
    override fun getHeight() = 20
    override fun getWidth() = 200
    override fun isEnabled() = OerConfig.showCustomSkillDisplay

    override fun render() {
        val lastGain = SkillGainTracker.lastGain
        if (System.currentTimeMillis() - lastGain.time >= 5000L) return
        val text = lastGain.toString()
        val x = getWidth() / 2 - HudManager.font.width(text) / 2 + 9
        drawStyledString("§b$text", x, 5, 0xFFFFFF)
        val pose = HudManager.graphics.pose()
        pose.translate((x - 18).toFloat(), 0.0f)
        renderItemStack(lastGain.skill.createIcon())
        pose.translate((-x + 18).toFloat(), 0.0f)
    }

    override fun renderPreview() {
        currentRow = 0
        val text = "§b+7.4 §a[§649§a] §b(3,674,542/4,000,000)"
        drawStyledString(text, getWidth() / 2 - HudManager.font.width(text) / 2 + 9, 5, 0xFFFFFF)
    }
}

/**
 * A kill counter with a percentage beside an icon (Dolphin pet, Legion), hidden until counted.
 *
 * Ported from OpenExtras skyblock.misc.DolphinPetHud and LegionHud.
 */
class CounterHud(name: String, yRatio: Float, createIcon: () -> ItemStack, private val enabled: () -> Boolean) :
    HudElement(name, 0.0f, yRatio) {
    private val icon by lazy(createIcon)
    var count = 0
    var percentText = "0.00%"

    override fun getHeight() = 20
    override fun getWidth() = 60
    override fun isEnabled() = enabled()

    override fun render() {
        if (!LocationTracker.onSkyblock || count == 0) return
        renderItemStack(icon)
        drawString("§6$count | §a$percentText", 19, 4, 61680)
    }

    override fun renderPreview() {
        renderItemStack(icon)
        drawString("§60 | §a0.00%", 19, 4, 61680)
    }

    companion object {
        fun dolphin() = CounterHud(
            "Dolphin Display", 0.35f,
            { Utils.createSkull("Dolphin Pet", "DOLPHIN", Utils.randomUuid(), "cefe7d803a45aa2af1993df2544a28df849a762663719bfefc58bf389ab7f5") },
        ) { OerConfig.showDolphinPetDisplay }

        fun legion() = CounterHud("Legion Display", 0.3f, { ItemStack(Items.ENCHANTED_BOOK) }) { OerConfig.showLegionCounter }
    }
}
