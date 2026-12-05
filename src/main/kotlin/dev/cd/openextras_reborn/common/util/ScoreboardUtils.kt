package dev.cd.openextras_reborn.common.util

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.PlayerTabOverlay
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerScoreEntry
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.Team
import java.util.regex.Pattern

/**
 * Reads the sidebar and the tab list into the 1.8.9-style strings the rest of OpenExtras matches
 * on, and keeps [LocationTracker]'s SkyBlock flag, sub-location and bingo flag current.
 *
 * Ported from OpenExtras common.util.ScoreboardUtils.
 */
object ScoreboardUtils {
    private val EMOJI_PATTERN = Pattern.compile(
        "[🔫🍫💣👽🔮🐍👾🌠🍭⚽🏀👹🎁🎉🎂]+",
    )
    private val PLAYER_COUNT_PATTERN = Pattern.compile("Players \\((?<count>\\d+)\\)")

    private var scoreboardLines: List<String> = ArrayList()
    private var tabPlayerNames: Set<String> = HashSet()
    private var tabListLines: List<String> = ArrayList()

    /** The sidebar lines, top first, without formatting codes. */
    @JvmStatic
    fun getScoreboardLines(): List<String> = scoreboardLines

    @JvmStatic
    fun getTabListLines(): List<String> = tabListLines

    /**
     * 1.8.9 `ScorePlayerTeam.formatPlayerName`: the team's prefix, the name, the team's suffix, as
     * legacy `§` text.
     */
    @JvmStatic
    fun formatPlayerName(team: Team?, name: String): String {
        if (team !is PlayerTeam) return name
        return team.playerPrefix.legacyText + name + team.playerSuffix.legacyText
    }

    /** 1.8.9 `GuiPlayerTabOverlay.getPlayerName`: the tab display name, or the team-formatted name. */
    @JvmStatic
    fun getTabPlayerName(info: PlayerInfo): String {
        val display = info.tabListDisplayName
        return if (display != null) display.formattedText else formatPlayerName(info.team, info.profile.name())
    }

    /** The tab list's entries in the order it shows them (1.8.9 sorted the whole player map). */
    @JvmStatic
    fun getSortedPlayerInfos(): List<PlayerInfo> {
        val connection = Minecraft.getInstance().connection ?: return emptyList()
        return connection.listedOnlinePlayers.sortedWith(PlayerTabOverlay.PLAYER_COMPARATOR)
    }

    /** Rereads the sidebar: up to 15 lines, top first, with emoji and formatting codes removed. */
    @JvmStatic
    fun updateScoreboard() {
        var foundSubLocation = false
        val lines = ArrayList<String>()
        var bingo = false
        val level = Minecraft.getInstance().level
        if (level == null) {
            LocationTracker.onSkyblock = false
        } else {
            val scoreboard = level.scoreboard
            val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR)
            if (objective == null) {
                LocationTracker.onSkyblock = false
            } else {
                LocationTracker.onSkyblock = Utils.stripFormatting(objective.displayName.legacyText).contains("SKYBLOCK")
                if (!LocationTracker.onSkyblock) return
                // 1.8.9 sorted by score, lowest first; keep the 15 highest, then show them top down.
                val scores = scoreboard.listPlayerScores(objective)
                    .filter { !it.isHidden }
                    .sortedWith(LEGACY_SCORE_ORDER)
                val shown = scores.drop(maxOf(scores.size - 15, 0)).reversed()
                for (score in shown) {
                    var text = formatPlayerName(scoreboard.getPlayersTeam(score.owner()), score.owner())
                    text = EMOJI_PATTERN.matcher(text).replaceAll("")
                    text = Utils.stripFormatting(text)
                    if (text.indexOf('⏣') >= 0) {
                        foundSubLocation = true
                        LocationTracker.subLocation = text.split("⏣", limit = 2)[1].trim()
                    } else if (Utils.stripFormatting(text).contains("Ⓑ Bingo")) {
                        bingo = true
                    }
                    lines.add(text)
                }
            }
        }
        scoreboardLines = lines
        LocationTracker.bingoProfile = bingo
        if (!foundSubLocation) LocationTracker.subLocation = ""
    }

    /** 1.8.9's score order: points ascending, ties by name, reverse case-insensitive. */
    private val LEGACY_SCORE_ORDER: Comparator<PlayerScoreEntry> = Comparator { a, b ->
        when {
            a.value() > b.value() -> 1
            a.value() < b.value() -> -1
            else -> b.owner().compareTo(a.owner(), ignoreCase = true)
        }
    }

    /** 1.8.9 `StringUtils.stripControlCodes`, then printable ASCII only. */
    @JvmStatic
    fun cleanScoreboardLine(text: String): String {
        val sb = StringBuilder()
        for (c in Utils.stripFormatting(text)) {
            if (c.code in 21..126) sb.append(c)
        }
        return sb.toString()
    }

    /**
     * A team changed (1.8.9 action 2): sidebar lines arrive as team prefix and suffix. From the
     * network thread.
     */
    @JvmStatic
    fun onTeamsPacket(packet: ClientboundSetPlayerTeamPacket) {
        // Method 2 (modify) is the only one with parameters and neither a team nor a player action.
        if (packet.teamAction != null || packet.playerAction != null) return
        val parameters = packet.parameters.orElse(null) ?: return
        val cleanText = Utils.stripFormatting(parameters.playerPrefix().legacyText + parameters.playerSuffix().legacyText)
        // TODO(port-link): DungeonScoreCalculator.onScoreboardLine(cleanText) (via the mod instance)
        // TODO(port-link): BlazeSlayerHelper.onScoreboardLine(cleanText)
        // TODO(port-link): KuudraFeatures.onScoreboardLine(cleanText)
        if (cleanText.contains("The Catacombs") && !cleanText.contains("Queued")) {
            // TODO(port-link): MiscFeatures.inDungeon = true
        }
        if (cleanText.indexOf('⏣') < 0) return
        LocationTracker.subLocation = cleanText.split("⏣", limit = 2)[1].trim()
        // TODO(port-link): CrimsonIsleFeatures.checkMatriarchArea()
    }

    /** Rereads the player names listed under the tab list's "Players (n)" headers. */
    @JvmStatic
    fun updateTabPlayers() {
        val mc = Minecraft.getInstance()
        if (mc.hasSingleplayerServer() || mc.level == null) return
        if (tabListLines.isEmpty()) return
        val infos = getSortedPlayerInfos()
        val names = HashSet<String>()
        for (line in tabListLines) {
            val matcher = PLAYER_COUNT_PATTERN.matcher(Utils.stripFormatting(line))
            if (!matcher.find()) continue
            val count = matcher.group("count").toInt()
            for (i in 1..count) {
                // As in OpenExtras: entries 1..count of the whole list.
                val info = infos.getOrNull(i) ?: break
                val name = Utils.stripFormatting(getTabPlayerName(info))
                    .replace(Regex("\\[.*]"), "")
                    .replace(Regex("[^0-9a-zA-Z_]"), "")
                    .trim()
                names.add(name)
            }
        }
        tabPlayerNames = names
    }

    /** Rereads every tab-list entry's text. */
    @JvmStatic
    fun updateTabList() {
        val mc = Minecraft.getInstance()
        if (mc.hasSingleplayerServer() || mc.level == null) return
        try {
            tabListLines = getSortedPlayerInfos().map { getTabPlayerName(it).trim() }
        } catch (_: Exception) {
        }
    }

    @JvmStatic
    fun isPlayerInTab(name: String): Boolean {
        val mc = Minecraft.getInstance()
        if (mc.hasSingleplayerServer() || mc.level == null) return false
        return try {
            tabPlayerNames.contains(name)
        } catch (_: Exception) {
            false
        }
    }
}
