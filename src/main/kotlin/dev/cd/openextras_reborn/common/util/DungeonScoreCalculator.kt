package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.util.Mth
import net.minecraft.world.item.MapItem
import net.minecraft.world.level.material.MapColor
import java.util.regex.Pattern
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Dungeon score estimate (skill, exploration, speed, bonus) from the tab list, the sidebar's
 * "Cleared" line and the dungeon map, plus the 270/300 notifications and the custom chat splits.
 *
 * The formulas, thresholds and counters are OpenExtras's own, quirks included (for example a
 * split never becomes "best" when no best was stored yet).
 *
 * Ported from OpenExtras common.util.DungeonScoreCalculator.
 */
class DungeonScoreCalculator {
    private var unusedFlag = false
    private var updatingScore = false
    private var clearedPercentChanged = false
    private var roomsChanged = false
    private var totalRoomVotes = IntArray(50)
    private var floor = 1
    private var masterMode = false
    private var unusedInt = 0
    private var deaths = 0
    private var totalRooms = 0
    private var lastIncompletePuzzles = 0
    private var completedRooms = 0
    private var maxScore = 0
    private var lastCompletedRooms = 0
    private var lastTotalScore = 0
    private var lastSkillScore = 0
    private var secretsPercent = 0.0
    private var adjustedSecretsPercent = 0.0
    private var totalSecrets = 100
    private var secretScore = 0
    private var secretsFound = 0
    private var crypts = 0
    private var skillScore = 20
    private var explorationScore = 0
    private var speedScore = 100
    private var bonusScore = 0
    private var totalScore = 0
    private var clearedPercent = 0
    private var unusedInt2 = 0
    private var initialMapRoomPixels = 0
    private var hasMagicalMap = false
    private var mapRoomsDecreased = false
    private var estimateMode = ScoreEstimateMode.APPROX
    private var scoreText = "0"
    private var secretsText = "0%"
    private var secretsNeededText = "§a∞ §c/ §5∞"
    private var sent300Message = false
    private var sent270Message = false
    private var pendingPuzzleRoom = false
    private var incompletePuzzles = 0
    private var completedPuzzles = 0
    private var totalPuzzles = 0
    private var mimicKilled = false
    private var firstDeathSpirit = false
    private var partyMembers: MutableMap<String, Dungeoneer> = HashMap()
    private var deadPlayers: MutableSet<String> = HashSet()
    private var self: Dungeoneer? = null
    private var splitTimes: LongArray
    private var splitReached: BooleanArray
    private var splitTriggers: Array<String?>
    private var splitNames: Array<String?>
    private var splitNameWidth = 0
    private var mapPixelCounts: IntArray? = null
    private var minTotalRooms = 0

    init {
        val messages = OerConfig.customSplitMessages
        val size = messages.size
        splitTimes = LongArray(size)
        splitReached = BooleanArray(size)
        splitTriggers = arrayOfNulls(size)
        splitNames = arrayOfNulls(size)
        for (i in 0 until size) {
            splitTriggers[i] = messages[i].value
            splitNames[i] = messages[i].key
        }
    }

    /** Times each custom split as its chat trigger arrives, and records bests once the last one does. */
    fun onChatForSplits(event: ClientChatReceivedEvent) {
        val cleanText = Utils.stripFormatting(TextCompat.unformattedText(event.message))
        if (splitTriggers.isEmpty()) return
        if (splitReached.isEmpty()) return
        val wasFinished = splitReached[splitTriggers.size - 1]
        for (i in splitTriggers.indices) {
            if (splitReached[i] || !cleanText.contains(splitTriggers[i]!!)) continue
            splitReached[i] = true
            splitTimes[i] = System.currentTimeMillis()
            if (i == splitTriggers.size - 1) continue
            val start = if (i == 0) dungeonStartTime else splitTimes[i - 1]
            val took = splitTimes[i] - start
            if (took > 7200000L) {
                ChatUtils.addMessage("§b" + splitNames[i]!!.replace("&", "§") + " §btook an unknown amount of seconds")
            } else {
                ChatUtils.addMessage(
                    "§b" + splitNames[i]!!.replace("&", "§") + " §btook " + String.format("%,.2f", took / 1000.0) + " seconds",
                )
            }
        }
        if (wasFinished || !splitReached[splitTriggers.size - 1]) return

        val messages = OerConfig.customSplitMessages
        val size = messages.size
        val runTime = (splitTimes[splitTimes.size - 1] - dungeonStartTime) / 1000.0
        val isBestRun = splitBestRunTime == 0.0 || runTime < splitBestRunTime
        var runSum = 0.0
        for (i in 0 until size) {
            val entry = messages[i]
            var elapsed = 0L
            val now = System.currentTimeMillis()
            if (i > 0) {
                if (splitReached[i - 1]) {
                    elapsed = if (splitReached[i]) splitTimes[i] - splitTimes[i - 1] else now - splitTimes[i - 1]
                }
            } else {
                elapsed = if (splitReached[i]) splitTimes[i] - dungeonStartTime else now - dungeonStartTime
            }
            val seconds = elapsed / 1000.0
            ChatUtils.addMessage("§b" + entry.key.replace("&", "§") + " §bin " + String.format("%,.2f", seconds) + " seconds")
            if (isBestRun) {
                splitBestRunSplits[entry.key] = seconds
                runSum += seconds
            }
            val best = splitBestSplits.getOrDefault(entry.key, -1.0)
            if (best == 0.0 || (best != -1.0 && seconds < best)) {
                splitBestSplits[entry.key] = seconds
            }
        }
        if (isBestRun) splitBestRunTime = runSum
        saveDataFiles()
    }

    /** Reads the floor from the sidebar's floor text, then updates the speed score and, when rooms changed, the room estimate. */
    fun updateFloorAndSpeed() {
        try {
            floor = currentFloor.replace(Regex("[^0-9]"), "").toInt()
            masterMode = currentFloor.contains("M")
            if (!OerConfig.showScoreApproximation) return
            updateSpeedScore()
            if (completedRooms == 0) return
            if (!clearedPercentChanged) return
            if (!roomsChanged) return
            voteTotalRooms(completedRooms)
            updateSkillAndExploration()
        } catch (_: Exception) {
        }
    }

    fun updateSkillAndExploration() {
        updateSkillScore()
        updateExplorationScore()
    }

    private fun updateTotalScore() {
        if (updatingScore) return
        updatingScore = true
        totalScore = skillScore + explorationScore + bonusScore + speedScore
        val elapsed = timeElapsedSeconds
        if (elapsed != 0) notifyScore(elapsed)
        val builder = StringBuilder()
        builder.append(totalScore)
        if ((floor == 6 || floor == 7) && secretsPercent != 100.0) {
            if (OerConfig.displayMimicStatus && !mimicKilled) builder.append(" ").append("§a(§6+2?§a)")
        }
        scoreText = builder.toString()
        lastTotalScore = totalScore
        updatingScore = false
    }

    private fun notifyScore(elapsed: Int) {
        if (totalScore >= 270 && OerConfig.score270Notification && !sent270Message) {
            sent270Message = true
            val text = OerConfig.scoreAnnouncement.replace("{score}", "270")
            ChatUtils.sendInfo("270 Score Reached! Time: $elapsed")
            if (OerConfig.send270ScoreMessage) ChatUtils.queueCommand("/pc $text")
            showWarningTitle(text, 2)
            return
        }
        if (totalScore < 300 || !OerConfig.score300Notification || sent300Message) return
        sent300Message = true
        val text = OerConfig.scoreAnnouncement.replace("{score}", "300")
        ChatUtils.sendInfo("300 Score Reached! Time: $elapsed")
        if (OerConfig.send300ScoreMessage) ChatUtils.queueCommand("/pc $text")
        showWarningTitle(text, 2)
    }

    @Suppress("unused") // Unused in OpenExtras too.
    private fun updateSecretsNeeded() {
        val requiredSecretPercent = getRequiredSecretPercent(floor, masterMode)
        var for300 = "∞"
        var for270 = "∞"
        val needed270 = getSecretsNeededFor(270 - skillScore - speedScore - bonusScore - explorationScore, requiredSecretPercent)
        if (needed270 != null) {
            for270 = needed270
            val needed300 = getSecretsNeededFor(300 - skillScore - speedScore - bonusScore - explorationScore, requiredSecretPercent)
            if (needed300 != null) for300 = needed300
        }
        secretsNeededText = "§a$for270 §c/ §6$for300"
    }

    /** Secrets still to find for [points] more score, "0" if none, null if secrets can't make it up. */
    private fun getSecretsNeededFor(points: Int, requiredSecretPercent: Int): String? {
        if (points <= 0) return "0"
        if (points > 40 - secretScore) return null
        val percent = points / 40.0 * requiredSecretPercent
        val needed = ceil(percent * totalSecrets / 100.0).toInt()
        return if (needed <= totalSecrets) max(needed - secretsFound, 0).toString() else null
    }

    fun updateSkillScore() {
        val effectiveCompletedRooms = getEffectiveCompletedRooms()
        lastIncompletePuzzles = incompletePuzzles
        var deathPenalty = 2 * deaths
        if (firstDeathSpirit) deathPenalty--
        skillScore = floor(
            20.0 + min(min(effectiveCompletedRooms, totalRooms).toDouble() / totalRooms * 80.0, 80.0) - 10 * incompletePuzzles,
        ).toInt()
        skillScore = min(skillScore, 100)
        skillScore -= deathPenalty
        if (lastSkillScore != skillScore) lastSkillScore = skillScore
        skillScore = Mth.clamp(skillScore, 20, 100)
        updateTotalScore()
    }

    /** Completed rooms, counting blood (until 4 s after it is cleared), the boss room and a puzzle room in progress. */
    private fun getEffectiveCompletedRooms(): Int {
        var rooms = completedRooms
        if (bloodOpened) {
            if (!bloodCleared || System.currentTimeMillis() - bloodClearTime - 4000L < 0L) rooms++
            if (!bossEntered) rooms++
        }
        if (pendingPuzzleRoom) rooms++
        return rooms
    }

    private fun updateExplorationScore() {
        val effectiveCompletedRooms = getEffectiveCompletedRooms()
        val requiredSecretPercent = getRequiredSecretPercent(floor, masterMode)
        secretsText = when {
            secretsPercent < 10.0 -> "§c$secretsPercent%"
            secretsPercent < requiredSecretPercent -> "$secretsPercent%"
            else -> "§a$secretsPercent%"
        }
        var percent = secretsPercent
        if (secretsFound > 0 && secretsPercent > 0.0) {
            totalSecrets = floor(100 * secretsFound / secretsPercent + 0.5).toInt()
            percent = (100 * secretsFound).toDouble() / totalSecrets
        }
        adjustedSecretsPercent = percent
        secretScore = floor(40.0 * min(percent / requiredSecretPercent, 1.0)).toInt()
        explorationScore = secretScore
        if (totalRooms != 100) {
            explorationScore += min(floor(60.0 * effectiveCompletedRooms / totalRooms).toInt(), 60)
        }
        explorationScore = Mth.clamp(explorationScore, 0, 100)
        updateTotalScore()
    }

    private fun updateSpeedScore() {
        val timeLimit = getTimeLimitSeconds(floor, masterMode)
        val over = timeElapsedSeconds - timeLimit
        val rate = 600.0 / timeLimit
        speedScore = 0
        speedScore = max(speedScore.toDouble(), ceil(100.0 - over * rate / 12.0)).toInt()
        speedScore = max(speedScore.toDouble(), ceil(95.0 - over * rate / 24.0)).toInt()
        speedScore = if (over < 600) {
            max(speedScore.toDouble(), ceil(89.0 - over * rate / 36.0)).toInt()
        } else {
            max(speedScore.toDouble(), ceil(88.0 - over * rate / 36.0)).toInt()
        }
        speedScore = max(speedScore.toDouble(), ceil(85.0 - over * rate / 42.0)).toInt()
        if (over > 2300) speedScore--
        speedScore = Mth.clamp(speedScore, 0, 100)
        updateTotalScore()
    }

    fun updateBonusScore() {
        bonusScore = crypts
        if (floor >= 6 && mimicKilled) bonusScore += 2
        if (OerConfig.assumePaulBonus) bonusScore += 10
        updateTotalScore()
    }

    /** Reads the puzzle count from the tab list's "Puzzles: (n)" line. */
    fun updatePuzzleCount() {
        val connection = Minecraft.getInstance().connection ?: return
        for (info in connection.onlinePlayers) {
            val name = Utils.stripFormatting(ScoreboardUtils.getTabPlayerName(info)).trim()
            val matcher = PUZZLE_COUNT_PATTERN.matcher(name)
            if (matcher.find()) {
                totalPuzzles = matcher.group("count").toInt()
                incompletePuzzles = totalPuzzles
                return
            }
        }
    }

    fun onPuzzleCompleted() {
        completedPuzzles++
        incompletePuzzles = totalPuzzles - completedPuzzles
        updateSkillAndExploration()
    }

    @SubscribeEvent
    fun onTabListUpdate(event: TabListUpdateEvent) {
        if (!inDungeon) return
        if (!OerConfig.showScoreApproximation && !OerConfig.showCryptsCounter && !solversEnabled) return
        var skillChanged = false
        var explorationChanged = false
        var bonusChanged = false
        for (entry in event.entries) {
            val text = Utils.stripFormatting(entry).trim()
            if (solversEnabled) checkPuzzleSolvers(text)
            if (!OerConfig.showScoreApproximation && !OerConfig.showCryptsCounter) continue

            if (PUZZLE_COMPLETED_PATTERN.matcher(text).find()) {
                if (!pendingPuzzleRoom) {
                    completedPuzzles++
                    incompletePuzzles = totalPuzzles - completedPuzzles
                    skillChanged = true
                    continue
                }
                // A puzzle room already counted: fall through to the other lines' checks.
                pendingPuzzleRoom = false
            }

            try {
                val deathsMatcher = TEAM_DEATHS_PATTERN.matcher(text)
                if (deathsMatcher.find()) {
                    deaths = deathsMatcher.group(1).toInt()
                    setDungeonStat(5, deaths)
                    skillChanged = true
                    continue
                }
            } catch (_: Exception) {
            }

            try {
                val roomsMatcher = COMPLETED_ROOMS_PATTERN.matcher(text)
                if (roomsMatcher.find()) {
                    val rooms = roomsMatcher.group(1).toInt()
                    if (rooms - completedRooms == 1 && pendingPuzzleRoom) {
                        completedPuzzles--
                        pendingPuzzleRoom = false
                    }
                    completedRooms = rooms
                    skillChanged = true
                    explorationChanged = true
                    if (completedRooms != 0) roomsChanged = true
                    continue
                }
            } catch (_: Exception) {
            }

            try {
                if (text.contains("Secrets Found:")) {
                    if (text.contains("%")) {
                        val matcher = SECRETS_PERCENT_PATTERN.matcher(text)
                        if (matcher.find()) {
                            secretsPercent = matcher.group(1).toDouble()
                            explorationChanged = true
                            continue
                        }
                    } else {
                        val matcher = SECRETS_COUNT_PATTERN.matcher(text)
                        if (matcher.find()) {
                            secretsFound = matcher.group(1).toInt()
                            explorationChanged = true
                            continue
                        }
                    }
                }
            } catch (_: Exception) {
            }

            try {
                val matcher = CRYPTS_PATTERN.matcher(text)
                if (matcher.find()) {
                    crypts = min(matcher.group(1).toInt(), 5)
                    bonusChanged = true
                }
            } catch (_: Exception) {
            }
        }
        if (!OerConfig.showScoreApproximation) return
        if (skillChanged) updateSkillScore()
        if (explorationChanged) updateExplorationScore()
        if (bonusChanged) updateBonusScore()
    }

    /** Puzzles that turn from ✖/✦ to ✦ reset their solver. */
    private fun checkPuzzleSolvers(text: String) {
        val pending = PUZZLE_PATTERN.matcher(text)
        if (pending.find()) PENDING_PUZZLES.add(pending.group("puzzle"))
        val done = PUZZLE_DONE_PATTERN.matcher(text)
        if (!done.find()) return
        val puzzle = done.group("puzzle")
        if (!PENDING_PUZZLES.contains(puzzle)) return
        PENDING_PUZZLES.remove(puzzle)
        resetPuzzleSolver(puzzle)
    }

    private fun getRequiredSecretPercent(floor: Int, masterMode: Boolean): Int {
        if (masterMode) return 100
        val percents = intArrayOf(0, 30, 40, 50, 60, 70, 85, 100)
        return if (floor in 0..7) percents[floor] else 100
    }

    private fun getTimeLimitSeconds(floor: Int, masterMode: Boolean): Int {
        if (masterMode && floor != 7) return 480
        if (floor == 7) return 840
        return if (floor == 5) 720 else 600
    }

    /**
     * Pixel counts on the Magical Map in hotbar slot 9: green (start room), white, red and dark
     * grey (13, 13, 13). Null without the map.
     */
    @Suppress("unused") // Unused in OpenExtras too.
    private fun countMapPixels(): IntArray? {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return null
        val level = mc.level ?: return null
        val stack = player.inventory.getItem(8)
        hasMagicalMap = false
        if (stack.isEmpty || stack.item !is MapItem) return null
        if (!stack.has(DataComponents.CUSTOM_NAME)) return null
        if (!stack.hoverName.legacyText.contains("Magical")) return null
        val mapData = MapItem.getSavedData(stack, level)
        hasMagicalMap = true
        mapData ?: return null
        var green = 0
        var white = 0
        var red = 0
        var grey = 0
        for (i in 0 until 16384) {
            val packed = mapData.colors[i].toInt() and 255
            // 1.8.9 drew colour 0 as a translucent checkerboard; its RGB is black either way.
            val rgb = if (packed / 4 == 0) 0 else MapColor.getColorFromPackedId(packed)
            val r = rgb shr 16 and 255
            val g = rgb shr 8 and 255
            val b = rgb and 255
            when {
                r == 0 && g == 124 && b == 0 -> green++
                r == 255 && g == 255 && b == 255 -> white++
                r == 255 && g == 0 && b == 0 -> red++
                r == 13 && g == 13 && b == 13 -> grey++
            }
        }
        return intArrayOf(green, white, red, grey)
    }

    fun reset() {
        lastIncompletePuzzles = 0
        incompletePuzzles = 0
        totalPuzzles = 0
        completedPuzzles = 0
        minTotalRooms = 0
        DEAD_PLAYERS.clear()
        PENDING_PUZZLES.clear()
        deaths = 0
        secretScore = 0
        completedRooms = 0
        lastCompletedRooms = 0
        secretsPercent = 0.0
        adjustedSecretsPercent = 0.0
        maxScore = 100
        totalRooms = 36
        totalSecrets = 50
        clearedPercent = 0
        secretsFound = 0
        crypts = 0
        lastTotalScore = 0
        bonusScore = if (OerConfig.assumePaulBonus) 10 else 0
        skillScore = 20
        lastSkillScore = 20
        explorationScore = 0
        speedScore = 100
        totalScore = 120
        sent300Message = false
        sent270Message = false
        updatingScore = false
        clearedPercentChanged = false
        roomsChanged = false
        pendingPuzzleRoom = false
        totalRoomVotes = IntArray(50)
        mimicKilled = false
        firstDeathSpirit = false
        bossEntered = false
        initialMapRoomPixels = 0
        mapRoomsDecreased = false
        estimateMode = ScoreEstimateMode.APPROX
        mapPixelCounts = null
        updatePuzzleCount()
    }

    /** Reads the party from the tab list ("name (Class level)"); retries every 10 ticks in a dungeon until found. */
    fun updatePartyMembers() {
        val mc = Minecraft.getInstance()
        val connection = mc.connection ?: return
        for (info in connection.onlinePlayers) {
            val matcher = PARTY_MEMBER_PATTERN.matcher(Utils.stripFormatting(ScoreboardUtils.getTabPlayerName(info)))
            if (matcher.find()) partyMembers[matcher.group("name")] = Dungeoneer(matcher)
        }
        if (partyMembers.isEmpty()) {
            if (inDungeon) DelayedTask(Runnable { updatePartyMembers() }, 10)
            return
        }
        // As OpenExtras: every Tank is put on the dead-players list.
        partyMembers.forEach { (name, member) -> if (member.getClassName() == "Tank") deadPlayers.add(name) }
        self = partyMembers.getOrDefault(mc.player?.gameProfile?.name() ?: "", null)
    }

    /** Whether the map's red (unopened room) pixels went down since first seen above 200. */
    @Suppress("unused") // Unused in OpenExtras too.
    private fun checkMapRooms(counts: IntArray?): Boolean {
        if (counts == null) return false
        if (counts[2] <= 200) return false
        if (initialMapRoomPixels == 0) {
            initialMapRoomPixels = counts[2]
            return true
        }
        if (counts[2] < initialMapRoomPixels) mapRoomsDecreased = true
        return mapRoomsDecreased
    }

    @Suppress("unused") // Unused in OpenExtras too.
    private fun estimateRoomsFromMap(counts: IntArray?): Int {
        if (counts == null) return 99
        return counts[3] / 9
    }

    /** Rereads the split triggers and names from the settings and clears the timings. */
    fun reloadSplits() {
        val messages = OerConfig.customSplitMessages
        val size = messages.size
        val triggers = arrayOfNulls<String>(size)
        val names = arrayOfNulls<String>(size)
        var width = 0
        val font = Minecraft.getInstance().font
        for (i in 0 until size) {
            val entry = messages[i]
            width = max(width, font.width(TextCompat.fromLegacy(entry.key.replace("&", "§"))))
            triggers[i] = entry.value
            names[i] = entry.key
        }
        splitTriggers = triggers
        splitNames = names
        splitNameWidth = width
        splitTimes = LongArray(size)
        splitReached = BooleanArray(size)
        dungeonStartTime = 0L
    }

    /** The sidebar's "Cleared: n% (score)" line. */
    fun onScoreboardLine(text: String) {
        if (!inDungeon) return
        if (!OerConfig.showScoreApproximation) return
        val matcher = CLEARED_PATTERN.matcher(text)
        if (!matcher.find()) return
        val percent = matcher.group("percent").toInt()
        if (percent != 0) {
            if (percent != clearedPercent) clearedPercentChanged = true
            clearedPercent = percent
        }
        if (completedRooms == 0) return
        if (!roomsChanged) return
        updateSkillScore()
        updateExplorationScore()
    }

    /** Votes for the room total that [completed] rooms at the cleared percentage imply; the most voted wins. */
    private fun voteTotalRooms(completed: Int) {
        val implied = Math.round((100 * completed).toDouble() / clearedPercent).toInt()
        val vote = if (clearedPercent == 0) 36 else max(minTotalRooms, implied)
        totalRoomVotes[vote]++
        totalRooms = getMostVotedTotalRooms()
        roomsChanged = false
        clearedPercentChanged = false
        lastCompletedRooms = completed
    }

    private fun getMostVotedTotalRooms(): Int {
        var best = 1
        var bestVotes = 0
        for (i in 1 until totalRoomVotes.size) {
            if (totalRoomVotes[i] > bestVotes) {
                bestVotes = totalRoomVotes[i]
                best = i
            }
        }
        return best
    }

    @Suppress("unused") // Unused in OpenExtras too.
    private fun closestRoomCount(rooms: Int, completed: Double, percent: Double): Int {
        var best = rooms
        var bestError = Math.abs(100.0 * (completed / rooms) - percent)
        val errorAbove = Math.abs(100.0 * (completed / (rooms + 1)) - percent)
        if (errorAbove < bestError) {
            best = rooms + 1
            bestError = errorAbove
        }
        val errorBelow = Math.abs(100.0 * (completed / (rooms - 1)) - percent)
        if (errorBelow < bestError) best = rooms - 1
        return best
    }

    // ---------------------------------------------------------------- getters and setters

    fun isUnusedFlag() = unusedFlag
    fun setUnusedFlag(value: Boolean) { unusedFlag = value }
    fun isUpdatingScore() = updatingScore
    fun setUpdatingScore(value: Boolean) { updatingScore = value }
    fun isClearedPercentChanged() = clearedPercentChanged
    fun setClearedPercentChanged(value: Boolean) { clearedPercentChanged = value }
    fun isRoomsChanged() = roomsChanged
    fun setRoomsChanged(value: Boolean) { roomsChanged = value }
    fun getTotalRoomVotes() = totalRoomVotes
    fun setTotalRoomVotes(value: IntArray) { totalRoomVotes = value }
    fun getFloor() = floor
    fun setFloor(value: Int) { floor = value }
    fun isMasterMode() = masterMode
    fun setMasterMode(value: Boolean) { masterMode = value }
    fun getUnusedInt() = unusedInt
    fun setUnusedInt(value: Int) { unusedInt = value }
    fun getDeaths() = deaths
    fun setDeaths(value: Int) { deaths = value }
    fun getTotalRooms() = totalRooms
    fun setTotalRooms(value: Int) { totalRooms = value }
    fun getLastIncompletePuzzles() = lastIncompletePuzzles
    fun setLastIncompletePuzzles(value: Int) { lastIncompletePuzzles = value }
    fun getCompletedRooms() = completedRooms
    fun setCompletedRooms(value: Int) { completedRooms = value }
    fun getMaxScore() = maxScore
    fun setMaxScore(value: Int) { maxScore = value }
    fun getLastCompletedRooms() = lastCompletedRooms
    fun setLastCompletedRooms(value: Int) { lastCompletedRooms = value }
    fun getLastTotalScore() = lastTotalScore
    fun setLastTotalScore(value: Int) { lastTotalScore = value }
    fun getLastSkillScore() = lastSkillScore
    fun setLastSkillScore(value: Int) { lastSkillScore = value }
    fun getSecretsPercent() = secretsPercent
    fun setSecretsPercent(value: Double) { secretsPercent = value }
    fun getAdjustedSecretsPercent() = adjustedSecretsPercent
    fun setAdjustedSecretsPercent(value: Double) { adjustedSecretsPercent = value }
    fun getTotalSecrets() = totalSecrets
    fun setTotalSecrets(value: Int) { totalSecrets = value }
    fun getSecretScore() = secretScore
    fun setSecretScore(value: Int) { secretScore = value }
    fun getSecretsFound() = secretsFound
    fun setSecretsFound(value: Int) { secretsFound = value }
    fun getCrypts() = crypts
    fun setCrypts(value: Int) { crypts = value }
    fun getSkillScore() = skillScore
    fun setSkillScore(value: Int) { skillScore = value }
    fun getExplorationScore() = explorationScore
    fun setExplorationScore(value: Int) { explorationScore = value }
    fun getSpeedScore() = speedScore
    fun setSpeedScore(value: Int) { speedScore = value }
    fun getBonusScore() = bonusScore
    fun setBonusScore(value: Int) { bonusScore = value }
    fun getTotalScore() = totalScore
    fun setTotalScore(value: Int) { totalScore = value }
    fun getClearedPercent() = clearedPercent
    fun setClearedPercent(value: Int) { clearedPercent = value }
    fun getUnusedInt2() = unusedInt2
    fun setUnusedInt2(value: Int) { unusedInt2 = value }
    fun getInitialMapRoomPixels() = initialMapRoomPixels
    fun setInitialMapRoomPixels(value: Int) { initialMapRoomPixels = value }
    fun hasMagicalMap() = hasMagicalMap
    fun setHasMagicalMap(value: Boolean) { hasMagicalMap = value }
    fun isMapRoomsDecreased() = mapRoomsDecreased
    fun setMapRoomsDecreased(value: Boolean) { mapRoomsDecreased = value }
    internal fun getEstimateMode() = estimateMode
    internal fun setEstimateMode(value: ScoreEstimateMode) { estimateMode = value }
    fun getScoreText() = scoreText
    fun setScoreText(value: String) { scoreText = value }
    fun getSecretsText() = secretsText
    fun setSecretsText(value: String) { secretsText = value }
    fun getSecretsNeededText() = secretsNeededText
    fun setSecretsNeededText(value: String) { secretsNeededText = value }
    fun isSent300Message() = sent300Message
    fun setSent300Message(value: Boolean) { sent300Message = value }
    fun isSent270Message() = sent270Message
    fun setSent270Message(value: Boolean) { sent270Message = value }
    fun isPendingPuzzleRoom() = pendingPuzzleRoom
    fun setPendingPuzzleRoom(value: Boolean) { pendingPuzzleRoom = value }
    fun getIncompletePuzzles() = incompletePuzzles
    fun setIncompletePuzzles(value: Int) { incompletePuzzles = value }
    fun getCompletedPuzzles() = completedPuzzles
    fun setCompletedPuzzles(value: Int) { completedPuzzles = value }
    fun getTotalPuzzles() = totalPuzzles
    fun setTotalPuzzles(value: Int) { totalPuzzles = value }
    fun isMimicKilled() = mimicKilled
    fun setMimicKilled(value: Boolean) { mimicKilled = value }
    fun isFirstDeathSpirit() = firstDeathSpirit
    fun setFirstDeathSpirit(value: Boolean) { firstDeathSpirit = value }
    fun getPartyMembers() = partyMembers
    fun setPartyMembers(value: MutableMap<String, Dungeoneer>) { partyMembers = value }
    fun getDeadPlayers() = deadPlayers
    fun setDeadPlayers(value: MutableSet<String>) { deadPlayers = value }
    fun getSelf() = self
    fun setSelf(value: Dungeoneer?) { self = value }
    fun getSplitTimes() = splitTimes
    fun setSplitTimes(value: LongArray) { splitTimes = value }
    fun getSplitReached() = splitReached
    fun setSplitReached(value: BooleanArray) { splitReached = value }
    fun getSplitTriggers() = splitTriggers
    fun setSplitTriggers(value: Array<String?>) { splitTriggers = value }
    fun getSplitNames() = splitNames
    fun setSplitNames(value: Array<String?>) { splitNames = value }
    fun getSplitNameWidth() = splitNameWidth
    fun setSplitNameWidth(value: Int) { splitNameWidth = value }
    fun getMapPixelCounts() = mapPixelCounts
    fun setMapPixelCounts(value: IntArray?) { mapPixelCounts = value }
    fun getMinTotalRooms() = minTotalRooms
    fun setMinTotalRooms(value: Int) { minTotalRooms = value }

    // ---------------------------------------------------------------- links to classes not ported yet

    // TODO(port-link): MiscFeatures.currentFloor
    private val currentFloor: String get() = ""

    // TODO(port-link): MiscFeatures.inDungeon
    private val inDungeon: Boolean get() = false

    // TODO(port-link): MiscFeatures.dungeonStats[index] = value
    @Suppress("UNUSED_PARAMETER")
    private fun setDungeonStat(index: Int, value: Int) {
    }

    // TODO(port-link): DungeonFeatures.getTimeElapsedSeconds()
    private val timeElapsedSeconds: Int get() = 0

    // TODO(port-link): DungeonFeatures.dungeonStartTime
    private var dungeonStartTime: Long = 0L

    // TODO(port-link): DungeonFeatures.bloodOpened / bloodCleared / bloodClearTime / bossEntered
    private val bloodOpened: Boolean get() = false
    private val bloodCleared: Boolean get() = false
    private val bloodClearTime: Long get() = 0L
    private var bossEntered: Boolean = false

    // TODO(port-link): the mod's DungeonFeatures.isSolversEnabled()
    private val solversEnabled: Boolean get() = false

    // TODO(port-link): the first of the mod's DungeonFeatures.getSolvers() named [puzzle] gets reset()
    @Suppress("UNUSED_PARAMETER")
    private fun resetPuzzleSolver(puzzle: String) {
    }

    // TODO(port-link): HudManager.showWarningTitle(text, seconds)
    @Suppress("UNUSED_PARAMETER")
    private fun showWarningTitle(text: String, seconds: Int) {
    }

    // TODO(port-link): the mod's DataFileManager.getSplitTimings() (common.tracker.DungeonSplitsTracker):
    // getBestRunTime/setBestRunTime, getBestRunSplits, getBestSplits; and DataFileManager.saveAll().
    private var splitBestRunTime: Double = 0.0
    private val splitBestRunSplits: MutableMap<String, Double> = HashMap()
    private val splitBestSplits: MutableMap<String, Double> = HashMap()
    private fun saveDataFiles() {
    }

    companion object {
        @JvmField
        val DEAD_PLAYERS: MutableList<String> = ArrayList()

        private val PARTY_MEMBER_PATTERN = Pattern.compile("(?<name>\\w+) \\((?<class>Berserk|Mage|Tank|Healer|Archer) (?<level>\\w+)\\)")
        private val CLEARED_PATTERN = Pattern.compile("^Cleared: (?<percent>\\d+)% \\((?<score>\\d+)\\)")
        private val TEAM_DEATHS_PATTERN = Pattern.compile("Team Deaths: (\\d+)")

        @Suppress("unused")
        private val OPENED_ROOMS_PATTERN = Pattern.compile("Opened Rooms: (\\d+)")
        private val COMPLETED_ROOMS_PATTERN = Pattern.compile("Completed Rooms: (\\d+)")
        private val SECRETS_PERCENT_PATTERN = Pattern.compile("Secrets Found: ([\\d.]+)%")
        private val SECRETS_COUNT_PATTERN = Pattern.compile("Secrets Found: ([\\d.]+)")
        private val CRYPTS_PATTERN = Pattern.compile("Crypts: (\\d+)")
        private val PUZZLE_COUNT_PATTERN = Pattern.compile("Puzzles: \\((?<count>\\d)\\)")
        private val PUZZLE_PATTERN = Pattern.compile("(?<puzzle>[\\w|\\s]+): \\[[✦✖]]")
        private val PUZZLE_DONE_PATTERN = Pattern.compile("(?<puzzle>[\\w|\\s]+): \\[✦]")
        private val PUZZLE_COMPLETED_PATTERN = Pattern.compile("(\\w|\\s)+: \\[✔]")
        private val PENDING_PUZZLES: MutableSet<String> = HashSet()
    }
}
