package dev.cd.openextras_reborn.skyblock.skills.fishing

import dev.cd.openextras_reborn.common.tracker.SeaCreatureTracker
import dev.cd.openextras_reborn.common.tracker.TrophyFish
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * Fishing Utilities: the Spider's Den rain timer, the fishing timer (with a ping when it runs
 * out) and, on the Crimson Isle, the Golden Fish's spawn and cast timers.
 *
 * Ported from OpenExtras skyblock.skills.fishing.FishingUtilitiesHud.
 */
class FishingUtilitiesHud : HudElement("Fishing Utilities", 0.689f, 0.344f), TickListener {
    private var tickCounter = 0

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = 45
    override fun getWidth() = 65
    override fun isEnabled() = OerConfig.spidersDenRainTimer || OerConfig.fishingTimer || OerConfig.showGoldenFishTimer
    override fun shouldRenderHere() = LocationTracker.onSkyblock

    override fun render() {
        currentRow = 0
        val pose = HudManager.graphics.pose()
        val lineHeight = mc.font.lineHeight
        val quarter = getWidth() / 4.0f
        if (OerConfig.spidersDenRainTimer) {
            renderItemStack(rainIcon ?: ItemStack(Items.BUCKET).also { rainIcon = it })
            pose.translate(quarter, 0.0f)
            drawString(rainTimerText, 0, lineHeight / 2, 61680)
            pose.translate(-quarter, 0.0f)
        }
        if (lastCatchTime != 0L) {
            pose.translate(quarter, 0.0f)
            pose.translate(0.0f, (lineHeight * 2).toFloat())
            drawString(fishingTimerText, 0, lineHeight / 2, 61680)
            pose.translate(-quarter, 0.0f)
            renderItemStack(CLOCK_ICON)
            pose.translate(0.0f, (-lineHeight * 2).toFloat())
        }
        if (OerConfig.showGoldenFishTimer && LocationTracker.currentIsland == SkyblockIsland.CRIMSON_ISLE) {
            pose.translate(quarter, 0.0f)
            pose.translate(0.0f, (lineHeight * 4).toFloat())
            drawString(goldenFishSpawnText, 3, lineHeight / 2, 16749586)
            drawString(goldenFishCastText, 3, 3 * lineHeight / 2, 16749586)
            pose.translate(-quarter, 4.0f)
            renderItemStack(GOLDEN_FISH_ICON)
            pose.translate(0.0f, (-lineHeight * 4 - 4).toFloat())
        }
    }

    override fun renderPreview() {
        currentRow = 1
        drawRow(61680, "Rain Timer", "")
        drawRow(61680, "Fishing Timer", "")
        drawRow(16749586, "Golden Fish:", "2m00s")
    }

    override fun onTick() {
        if (!OerConfig.spidersDenRainTimer && !OerConfig.fishingTimer && !OerConfig.showGoldenFishTimer) return
        rainIcon = ItemStack(if (rainTimerText.contains("b")) Items.WATER_BUCKET else Items.BUCKET)
        if (OerConfig.spidersDenRainTimer || OerConfig.fishingTimer) updateTimers()
        if (OerConfig.showGoldenFishTimer) updateGoldenFish()
    }

    /** The rain cycle (4850 s: 3850 dry, 1000 raining, from a fixed start) and the fishing timer. */
    private fun updateTimers() {
        val now = System.currentTimeMillis()
        val catchTime = lastCatchTime
        val secondsLeft = OerConfig.fishingDelay + catchTime / 1000L - now / 1000L
        var cycle = ((now - 1600133000000L) / 1000L % 4850L).toInt()
        val rain = StringBuilder()
        if (cycle < 3850) {
            cycle = 3850 - cycle
            if (cycle > 3600) {
                rain.append("01:")
                cycle -= 3600
            }
            rain.insert(0, "§c")
        } else {
            cycle = 4850 - cycle
            rain.insert(0, "§b")
        }
        val seconds = cycle % 60
        cycle -= seconds
        if (cycle / 60 < 10) rain.append(0)
        rain.append(cycle / 60).append(":")
        if (seconds < 10) rain.append(0)
        rain.append(seconds)
        if (catchTime != 0L) {
            if (secondsLeft <= 0L) {
                fishingTimerText = "§c00:00"
                if (tickCounter++ % 12 == 0) mc.player?.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 10.0f, 2.0f)
                if (secondsLeft < -30L) lastCatchTime = if (OerConfig.autoRestartFishingTimer) System.currentTimeMillis() else 0L
            } else {
                val minutes = secondsLeft.toInt() / 60
                val rest = (secondsLeft % 60L).toInt()
                val text = StringBuilder("0").append(minutes).append(":")
                if (rest < 10) text.append("0")
                if (minutes == 0) text.insert(0, "§6")
                text.append(rest)
                fishingTimerText = text.toString()
            }
        }
        rainTimerText = rain.toString()
    }

    /** 15 minutes of fishing to a spawn; the rod must be recast every 4.5 minutes (5 lets it lapse). */
    private fun updateGoldenFish() {
        if (!goldenFishActive) {
            goldenFishSpawnText = "Next Spawn: 15m00s"
            goldenFishCastText = "Cast Before: 4m30s"
            return
        }
        val now = System.currentTimeMillis()
        val untilSpawn = nextGoldenFishSpawn - now
        goldenFishSpawnText = if (untilSpawn < 0L) "Spawnable Now" else "Next Spawn: " + HudRenderable.formatDurationSeconds(untilSpawn / 1000L)
        val untilCast = lastRodCastTime + 270000L - now
        when {
            now - lastRodCastTime > 300000L -> goldenFishActive = false
            untilCast < 0L -> {
                goldenFishCastText = "§c§lCast rod NOW!"
                if (!castWarned && OerConfig.goldenFishNotification) {
                    castWarned = true
                    HudManager.showWarningTitle("Cast rod!", 2)
                }
            }
            else -> goldenFishCastText = "Cast Before: " + HudRenderable.formatDurationSeconds(untilCast / 1000L)
        }
    }

    companion object {
        private val CLOCK_ICON by lazy { ItemStack(Items.CLOCK) }
        private val GOLDEN_FISH_ICON by lazy { ItemStack(Items.GOLD_INGOT) }

        /** When the fishing timer started (the keybind), or 0 when it is off. */
        @JvmField var lastCatchTime = 0L
        private var rainIcon: ItemStack? = null
        private var fishingTimerText = "04:20"
        private var rainTimerText = "3:14:15"
        private var goldenFishSpawnText = "Spawn: 15m00s"
        private var goldenFishCastText = "4m30s"
        var lastRodCastTime = 0L
        var nextGoldenFishSpawn = -1L
        var goldenFishActive = false
        var castWarned = false
    }
}

/**
 * Fishing Counter: sea creatures caught by group, and the time and catches since each group's
 * rare creature.
 *
 * Ported from OpenExtras skyblock.skills.fishing.FishingCounterHud.
 */
class FishingCounterHud : HudElement("Fishing Counter", 0.402f, 0.528f), SlowTickListener {
    private var height = WATER_LINES.size
    private var width = 0
    private val sinceLastCatch = Array(6) { "" }

    init {
        TickDispatcher.register(this)
    }

    override fun getHeight() = height
    override fun getWidth() = width
    override fun isEnabled() = OerConfig.showFishingCounter

    override fun render() {
        currentRow = 0
        val counts = SeaCreatureTracker.catchCounts
        if (OerConfig.showGeneralCounter || OerConfig.showFishingCounter && !anyCounterEnabled()) {
            drawCountRow(16755200, "Creatures Caught:", SeaCreatureTracker.creaturesCaught)
            drawStatLines(WATER_LINES, counts)
        }
        if (OerConfig.toggleWinterCounter) drawStatLines(WINTER_LINES, counts)
        if (OerConfig.toggleSharkCounter) drawStatLines(SHARK_LINES, counts)
        if (OerConfig.toggleSpookyCounter) drawStatLines(SPOOKY_LINES, counts)
        if (OerConfig.toggleMiningFishingCounter) drawStatLines(MINING_LINES, counts)
        if (OerConfig.toggleCrimsonFishingCounter) drawStatLines(CRIMSON_LINES, counts)
        // The winter block follows the winter counter, not "show winter stats", as in OpenExtras.
        if (OerConfig.showGeneralStats) drawSince("Time Since Emp:", 0, "SC Since Emperor:")
        if (OerConfig.toggleWinterCounter) drawSince("Time Since RNG:", 1, "Winter SC Since RNG:")
        if (OerConfig.showSharkStats) drawSince("Time Since GW:", 2, "Sharks Since GW:")
        if (OerConfig.showSpookyStats) drawSince("Time Since Reaper:", 3, "SC Since Reaper:")
        if (OerConfig.showMiningFishingStats) drawSince("Time Since Miner:", 4, "SC Since Miner:")
        if (OerConfig.showCrimsonFishingStats) drawSince("Time Since RNG:", 5, "SC Since RNG:")
    }

    private fun drawSince(timeLabel: String, group: Int, countLabel: String) {
        drawRow(16755200, "-------------------", "")
        drawRow(5636095, timeLabel, sinceLastCatch[group])
        drawCountRow(5636095, countLabel, SeaCreatureTracker.catchCounts[42 + group])
    }

    override fun renderPreview() {
        currentRow = 0
        drawRow(16755200, "Creatures Caught:", "0")
        drawRow(11184810, "Mob Type 1:", "0")
        drawRow(43520, "Mob Type 2:", "0")
        drawRow(11141290, "Mob Type 3:", "0")
        drawRow(16755200, "Mob Type 4:", "0")
    }

    override fun onTick() {
        for (i in 0..5) sinceLastCatch[i] = formatTimeSince(SeaCreatureTracker.lastCatchTimes[i])
        var lines = 1
        if (OerConfig.showGeneralCounter ||
            OerConfig.showFishingCounter && !OerConfig.toggleWinterCounter && !OerConfig.toggleSpookyCounter && !OerConfig.toggleSharkCounter
        ) {
            lines += WATER_LINES.size
        }
        if (OerConfig.toggleWinterCounter) lines += WINTER_LINES.size
        if (OerConfig.toggleSharkCounter) lines += SHARK_LINES.size
        if (OerConfig.toggleSpookyCounter) lines += SPOOKY_LINES.size
        if (OerConfig.toggleMiningFishingCounter) lines += MINING_LINES.size
        if (OerConfig.toggleCrimsonFishingCounter) lines += CRIMSON_LINES.size
        for (shown in arrayOf(
            OerConfig.showSharkStats, OerConfig.showGeneralStats, OerConfig.showSpookyStats,
            OerConfig.showWinterStats, OerConfig.showMiningFishingStats, OerConfig.showCrimsonFishingStats,
        )) {
            if (shown) lines += 3
        }
        height = lineHeightsOf(lines)
        width = mc.font.width("Creatures Caught: " + SeaCreatureTracker.creaturesCaught)
    }

    companion object {
        private val WATER_LINES = parseStatLines(
            "Squid:`0`AAAAAA\nSea Walker:`1`AAAAAA\nSea Guardian:`2`AAAAAA\nSea Witch:`3`00AA00\nSea Archer:`4`00AA00\n" +
                "RoTD:`5`00AA00\nCatfish:`6`5555FF\nSea Leech:`7`5555FF\nDefender:`8`AA00AA\nProtector:`9`AA00AA\n" +
                "Hydra:`10`FFAA00\nEmperor:`11`FFAA00",
        )
        private val WINTER_LINES = parseStatLines(
            "Frozen Steve:`16`AAAAAA\nFrosty:`17`AAAAAA\nGrinch:`18`00AA00\nYeti:`19`FFAA00\nNutcracker`40`1286C9\nReindrake:`41`9C0000",
        )
        private val SHARK_LINES = parseStatLines("Nurse Shark:`12`BAF5E1\nBlue Shark:`13`2391EB\nTiger Shark:`14`C7B8AD\nGreat White:`15`D4D4D4")
        private val SPOOKY_LINES = parseStatLines(
            "Scarecrow:`20`C98144\nNightmare:`21`2B821D\nWerewolf:`22`6F6D70\nPhantom Fisher:`23`7100BD\nGrim Reaper:`24`B03E40",
        )
        private val MINING_LINES = parseStatLineArray(
            "Water Worm:`25`50C7C7", "Poisoned Worm:`26`9b42f5", "Flaming Worm:`27`E3873B",
            "Lava Blaze:`28`E3683B", "Lava Pigman:`29`E3683B", "Zombie Miner:`30`FFAA00",
        )
        private val CRIMSON_LINES = parseStatLineArray(
            "Magma Slug:`31`E3873B", "Moogma:`32`E3873B", "Lava Leech:`33`E3683B", "Pyro Worm:`34`E3683B",
            "Lava Flame:`35`E3683B", "Fire Eel:`36`b34219", "Taurus:`37`5ac8ed", "Thunder:`38`37c9fa", "Jawbus:`39`ff1c4d",
        )

        private fun anyCounterEnabled() = OerConfig.toggleWinterCounter || OerConfig.toggleSpookyCounter ||
            OerConfig.toggleSharkCounter || OerConfig.toggleMiningFishingCounter || OerConfig.toggleCrimsonFishingCounter
    }
}

/**
 * Pet Milestones: ores mined and sea creatures killed, from the profile.
 *
 * Ported from OpenExtras skyblock.skills.fishing.PetMilestonesHud.
 */
class PetMilestonesHud : HudElement("Pet Milestones", 0.289f, 0.344f) {
    override fun getHeight() = 20
    override fun getWidth() = mc.font.width("Sea Creatures Killed: 25,000")
    override fun isEnabled() = OerConfig.showMilestones

    override fun render() {
        currentRow = 0
        drawCountRow(16733525, "Ores Mined:", CachedData.oresMined)
        drawCountRow(5636095, "Sea Creatures Killed:", CachedData.seaCreaturesKilled)
    }

    override fun renderPreview() = render()
}

/**
 * Trophy Fish: each fish's catches per tier, or icons for the tiers found.
 *
 * Ported from OpenExtras skyblock.skills.fishing.TrophyFishHud.
 */
class TrophyFishHud : HudElement("Trophy Fish", 0.04f, 0.2f) {
    override fun getHeight() = 180
    override fun getWidth() = 190
    override fun isEnabled() = OerConfig.trophyFishingTracker
    override fun isVisibleOnIsland(island: SkyblockIsland) = island == SkyblockIsland.CRIMSON_ISLE

    override fun render() {
        currentRow = 0
        val pose = HudManager.graphics.pose()
        for (fish in TrophyFish.sortedList) {
            if (OerConfig.trophyFishingCount) {
                val c = fish.count
                drawRow(fish.rarity.rgb, fish.catchName, "§8${c[0]}§f-§7${c[1]}§f-§6${c[2]}§f-§b${c[3]}")
                continue
            }
            drawStyledString(fish.catchName, 0, currentRow * 10, fish.rarity.rgb)
            pose.pushMatrix()
            pose.translate(120.0f, (currentRow * 10).toFloat())
            pose.scale(0.5f, 0.5f)
            for (i in 0..3) {
                pose.translate((i * 20).toFloat(), 0.0f)
                renderItemStack(if (fish.caught[i]) TIER_ICONS[i] else GRAY_DYE_ICON)
                pose.translate((-i * 20).toFloat(), 0.0f)
            }
            pose.popMatrix()
            currentRow++
        }
    }

    override fun renderPreview() = render()

    private companion object {
        val GRAY_DYE_ICON by lazy { ItemStack(Items.DYE.gray()) }
        val TIER_ICONS by lazy { arrayOf(ItemStack(Items.BRICK), ItemStack(Items.IRON_INGOT), ItemStack(Items.GOLD_INGOT), ItemStack(Items.DIAMOND)) }
    }
}
