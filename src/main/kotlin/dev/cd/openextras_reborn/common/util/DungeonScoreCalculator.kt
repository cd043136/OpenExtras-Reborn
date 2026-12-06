package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.tracker.DungeonSplitsTracker
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import java.util.regex.Pattern
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.util.Mth

/**
 * Dungeon score estimate (skill, exploration, speed, bonus) from the tab list and the sidebar's
 * "Cleared" line, plus the 270/300 notifications and the custom chat splits.
 *
 * The formulas, thresholds and counters are OpenExtras's own, quirks included: a split never
 * becomes "best" when no best was stored yet, every Tank counts as dead, and the "secrets
 * needed" text never changes from its start value.
 *
 * Ported from OpenExtras common.util.DungeonScoreCalculator.
 */
object DungeonScoreCalculator {
    var floor = 1
        private set
    var deaths = 0
        private set
    var crypts = 0
        private set
    var skillScore = 20
        private set
    var explorationScore = 0
        private set
    var speedScore = 100
        private set
    var bonusScore = 0
        private set
    var totalScore = 0
        private set
    var lastIncompletePuzzles = 0
        private set
    var scoreText = "0"
        private set
    var secretsText = "0%"
        private set
    val secretsNeededText = "§a∞ §c/ §5∞"
    var mimicKilled = false
    var firstDeathSpirit = false
    var pendingPuzzleRoom = false
    val partyMembers: MutableMap<String, Dungeoneer> = HashMap()
    val deadPlayers: MutableSet<String> = HashSet()
    var self: Dungeoneer? = null
        private set
    var splitTimes = LongArray(0)
        private set
    var splitReached = BooleanArray(0)
        private set
    var splitNames = arrayOfNulls<String>(0)
        private set
    var splitNameWidth = 0
        private set

    private var splitTriggers = arrayOfNulls<String>(0)
    private var masterMode = false
    private var updatingScore = false
    private var clearedPercentChanged = false
    private var roomsChanged = false
    private var totalRoomVotes = IntArray(50)
    private var totalRooms = 0
    private var completedRooms = 0
    private var clearedPercent = 0
    private var secretsPercent = 0.0
    private var secretsFound = 0
    private var sent270Message = false
    private var sent300Message = false
    private var incompletePuzzles = 0
    private var completedPuzzles = 0
    private var totalPuzzles = 0

    init {
        val messages = OerConfig.customSplitMessages
        splitTimes = LongArray(messages.size)
        splitReached = BooleanArray(messages.size)
        splitTriggers = Array(messages.size) { messages[it].value }
        splitNames = Array(messages.size) { messages[it].key }
    }

    /** Times each custom split as its chat trigger arrives, and records bests once the last one does. */
    fun onChatForSplits(event: ClientChatReceivedEvent) {
        val cleanText = Utils.stripFormatting(TextCompat.unformattedText(event.message))
        if (splitTriggers.isEmpty() || splitReached.isEmpty()) return
        val last = splitTriggers.size - 1
        val wasFinished = splitReached[last]
        for (i in splitTriggers.indices) {
            if (splitReached[i] || !cleanText.contains(splitTriggers[i]!!)) continue
            splitReached[i] = true
            splitTimes[i] = System.currentTimeMillis()
            if (i == last) continue
            val start = if (i == 0) dungeonStartTime else splitTimes[i - 1]
            val took = splitTimes[i] - start
            val name = splitNames[i]!!.replace("&", "§")
            if (took > 7200000L) {
                ChatUtils.addMessage("§b$name §btook an unknown amount of seconds")
            } else {
                ChatUtils.addMessage("§b$name §btook " + String.format("%,.2f", took / 1000.0) + " seconds")
            }
        }
        if (wasFinished || !splitReached[last]) return

        val runTime = (splitTimes[splitTimes.size - 1] - dungeonStartTime) / 1000.0
        val isBestRun = DungeonSplitsTracker.bestRunTime == 0.0 || runTime < DungeonSplitsTracker.bestRunTime
        var runSum = 0.0
        OerConfig.customSplitMessages.forEachIndexed { i, entry ->
            val now = System.currentTimeMillis()
            val elapsed = when {
                i == 0 -> if (splitReached[0]) splitTimes[0] - dungeonStartTime else now - dungeonStartTime
                !splitReached[i - 1] -> 0L
                splitReached[i] -> splitTimes[i] - splitTimes[i - 1]
                else -> now - splitTimes[i - 1]
            }
            val seconds = elapsed / 1000.0
            ChatUtils.addMessage("§b" + entry.key.replace("&", "§") + " §bin " + String.format("%,.2f", seconds) + " seconds")
            if (isBestRun) {
                DungeonSplitsTracker.bestRunSplits[entry.key] = seconds
                runSum += seconds
            }
            // A stored 0 is always beaten; a missing best (-1) is never filled in.
            val best = DungeonSplitsTracker.bestSplits.getOrDefault(entry.key, -1.0)
            if (best == 0.0 || (best != -1.0 && seconds < best)) DungeonSplitsTracker.bestSplits[entry.key] = seconds
        }
        if (isBestRun) DungeonSplitsTracker.bestRunTime = runSum
        DataFileManager.saveAll()
    }

    /** Reads the floor from the sidebar's floor text, then updates the speed score and, when rooms changed, the room estimate. */
    fun updateFloorAndSpeed() {
        try {
            floor = currentFloor.replace(Regex("[^0-9]"), "").toInt()
            masterMode = currentFloor.contains("M")
            if (!OerConfig.showScoreApproximation) return
            updateSpeedScore()
            if (completedRooms == 0 || !clearedPercentChanged || !roomsChanged) return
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
        val builder = StringBuilder().append(totalScore)
        if ((floor == 6 || floor == 7) && secretsPercent != 100.0 && OerConfig.displayMimicStatus && !mimicKilled) {
            builder.append(" ").append("§a(§6+2?§a)")
        }
        scoreText = builder.toString()
        updatingScore = false
    }

    private fun notifyScore(elapsed: Int) {
        if (totalScore >= 270 && OerConfig.score270Notification && !sent270Message) {
            sent270Message = true
            val text = OerConfig.scoreAnnouncement.replace("{score}", "270")
            ChatUtils.sendInfo("270 Score Reached! Time: $elapsed")
            if (OerConfig.send270ScoreMessage) ChatUtils.queueCommand("/pc $text")
            HudManager.showWarningTitle(text, 2)
            return
        }
        if (totalScore < 300 || !OerConfig.score300Notification || sent300Message) return
        sent300Message = true
        val text = OerConfig.scoreAnnouncement.replace("{score}", "300")
        ChatUtils.sendInfo("300 Score Reached! Time: $elapsed")
        if (OerConfig.send300ScoreMessage) ChatUtils.queueCommand("/pc $text")
        HudManager.showWarningTitle(text, 2)
    }

    fun updateSkillScore() {
        val effectiveCompletedRooms = getEffectiveCompletedRooms()
        lastIncompletePuzzles = incompletePuzzles
        var deathPenalty = 2 * deaths
        if (firstDeathSpirit) deathPenalty--
        val roomPart = min(min(effectiveCompletedRooms, totalRooms).toDouble() / totalRooms * 80.0, 80.0)
        skillScore = min(floor(20.0 + roomPart - 10 * incompletePuzzles).toInt(), 100) - deathPenalty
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
            val totalSecrets = floor(100 * secretsFound / secretsPercent + 0.5).toInt()
            percent = (100 * secretsFound).toDouble() / totalSecrets
        }
        explorationScore = floor(40.0 * min(percent / requiredSecretPercent, 1.0)).toInt()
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
        fun atLeast(value: Double) {
            speedScore = max(speedScore.toDouble(), ceil(value)).toInt()
        }
        speedScore = 0
        atLeast(100.0 - over * rate / 12.0)
        atLeast(95.0 - over * rate / 24.0)
        atLeast((if (over < 600) 89.0 else 88.0) - over * rate / 36.0)
        atLeast(85.0 - over * rate / 42.0)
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
    private fun updatePuzzleCount() {
        val connection = Minecraft.getInstance().connection ?: return
        for (info in connection.onlinePlayers) {
            val matcher = PUZZLE_COUNT_PATTERN.matcher(Utils.stripFormatting(ScoreboardUtils.getTabPlayerName(info)).trim())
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
                // A puzzle room already counted: the line still goes through the checks below.
                pendingPuzzleRoom = false
            }

            try {
                val matcher = TEAM_DEATHS_PATTERN.matcher(text)
                if (matcher.find()) {
                    deaths = matcher.group(1).toInt()
                    setDungeonStat(5, deaths)
                    skillChanged = true
                    continue
                }
            } catch (_: Exception) {
            }

            try {
                val matcher = COMPLETED_ROOMS_PATTERN.matcher(text)
                if (matcher.find()) {
                    val rooms = matcher.group(1).toInt()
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
                    val matcher = (if (text.contains("%")) SECRETS_PERCENT_PATTERN else SECRETS_COUNT_PATTERN).matcher(text)
                    if (matcher.find()) {
                        if (text.contains("%")) secretsPercent = matcher.group(1).toDouble() else secretsFound = matcher.group(1).toInt()
                        explorationChanged = true
                        continue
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
        if (PENDING_PUZZLES.remove(puzzle)) resetPuzzleSolver(puzzle)
    }

    private fun getRequiredSecretPercent(floor: Int, masterMode: Boolean): Int {
        if (masterMode) return 100
        return if (floor in 0..7) intArrayOf(0, 30, 40, 50, 60, 70, 85, 100)[floor] else 100
    }

    private fun getTimeLimitSeconds(floor: Int, masterMode: Boolean): Int = when {
        masterMode && floor != 7 -> 480
        floor == 7 -> 840
        floor == 5 -> 720
        else -> 600
    }

    fun reset() {
        lastIncompletePuzzles = 0
        incompletePuzzles = 0
        totalPuzzles = 0
        completedPuzzles = 0
        PENDING_PUZZLES.clear()
        deaths = 0
        completedRooms = 0
        secretsPercent = 0.0
        totalRooms = 36
        clearedPercent = 0
        secretsFound = 0
        crypts = 0
        bonusScore = if (OerConfig.assumePaulBonus) 10 else 0
        skillScore = 20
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
        partyMembers.forEach { (name, member) -> if (member.className == "Tank") deadPlayers.add(name) }
        self = partyMembers[mc.player?.gameProfile?.name()]
    }

    /** Rereads the split triggers and names from the settings and clears the timings. */
    fun reloadSplits() {
        val messages = OerConfig.customSplitMessages
        val font = Minecraft.getInstance().font
        splitTriggers = Array(messages.size) { messages[it].value }
        splitNames = Array(messages.size) { messages[it].key }
        splitNameWidth = messages.maxOfOrNull { font.width(TextCompat.fromLegacy(it.key.replace("&", "§"))) } ?: 0
        splitTimes = LongArray(messages.size)
        splitReached = BooleanArray(messages.size)
        dungeonStartTime = 0L
    }

    /** The sidebar's "Cleared: n% (score)" line. */
    fun onScoreboardLine(text: String) {
        if (!inDungeon || !OerConfig.showScoreApproximation) return
        val matcher = CLEARED_PATTERN.matcher(text)
        if (!matcher.find()) return
        val percent = matcher.group("percent").toInt()
        if (percent != 0) {
            if (percent != clearedPercent) clearedPercentChanged = true
            clearedPercent = percent
        }
        if (completedRooms == 0 || !roomsChanged) return
        updateSkillScore()
        updateExplorationScore()
    }

    /** Votes for the room total that [completed] rooms at the cleared percentage imply; the most voted wins. */
    private fun voteTotalRooms(completed: Int) {
        val vote = if (clearedPercent == 0) 36 else Math.round((100 * completed).toDouble() / clearedPercent).toInt()
        totalRoomVotes[vote]++
        totalRooms = getMostVotedTotalRooms()
        roomsChanged = false
        clearedPercentChanged = false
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

    // ---------------------------------------------------------------- state kept by other features

    private val currentFloor: String get() = MiscFeatures.currentFloor

    private val inDungeon: Boolean get() = MiscFeatures.inDungeon

    private fun setDungeonStat(index: Int, value: Int) {
        MiscFeatures.dungeonStats[index] = value
    }

    private val timeElapsedSeconds: Int get() = DungeonFeatures.getTimeElapsedSeconds()

    private var dungeonStartTime: Long
        get() = DungeonFeatures.dungeonStartTime
        set(value) {
            DungeonFeatures.dungeonStartTime = value
        }

    private val bloodOpened: Boolean get() = DungeonFeatures.bloodOpened
    private val bloodCleared: Boolean get() = DungeonFeatures.bloodCleared
    private val bloodClearTime: Long get() = DungeonFeatures.bloodClearTime

    private var bossEntered: Boolean
        get() = DungeonFeatures.bossEntered
        set(value) {
            DungeonFeatures.bossEntered = value
        }

    private val solversEnabled: Boolean get() = DungeonFeatures.solversEnabled

    /** The first solver named [puzzle] starts over. */
    private fun resetPuzzleSolver(puzzle: String) {
        DungeonFeatures.solvers.firstOrNull { it.name == puzzle }?.reset()
    }

    private val PARTY_MEMBER_PATTERN: Pattern = Pattern.compile("(?<name>\\w+) \\((?<class>Berserk|Mage|Tank|Healer|Archer) (?<level>\\w+)\\)")
    private val CLEARED_PATTERN: Pattern = Pattern.compile("^Cleared: (?<percent>\\d+)% \\((?<score>\\d+)\\)")
    private val TEAM_DEATHS_PATTERN: Pattern = Pattern.compile("Team Deaths: (\\d+)")
    private val COMPLETED_ROOMS_PATTERN: Pattern = Pattern.compile("Completed Rooms: (\\d+)")
    private val SECRETS_PERCENT_PATTERN: Pattern = Pattern.compile("Secrets Found: ([\\d.]+)%")
    private val SECRETS_COUNT_PATTERN: Pattern = Pattern.compile("Secrets Found: ([\\d.]+)")
    private val CRYPTS_PATTERN: Pattern = Pattern.compile("Crypts: (\\d+)")
    private val PUZZLE_COUNT_PATTERN: Pattern = Pattern.compile("Puzzles: \\((?<count>\\d)\\)")
    private val PUZZLE_PATTERN: Pattern = Pattern.compile("(?<puzzle>[\\w|\\s]+): \\[[✦✖]]")
    private val PUZZLE_DONE_PATTERN: Pattern = Pattern.compile("(?<puzzle>[\\w|\\s]+): \\[✦]")
    private val PUZZLE_COMPLETED_PATTERN: Pattern = Pattern.compile("(\\w|\\s)+: \\[✔]")
    private val PENDING_PUZZLES: MutableSet<String> = HashSet()
}
