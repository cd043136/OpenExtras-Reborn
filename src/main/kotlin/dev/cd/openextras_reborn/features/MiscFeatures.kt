package dev.cd.openextras_reborn.features

import java.text.NumberFormat
import java.util.Locale

/**
 * State OpenExtras's MiscFeatures shares with the rest of the mod: whether the player is in a
 * dungeon and on which floor, the run's stats, the last rare drops, item prices, and the party
 * check the /oe commands start.
 *
 * Ported from OpenExtras features.MiscFeatures.
 */
object MiscFeatures {
    val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

    @JvmField var inDungeon = false

    /** "F1" to "F7", "M1" to "M7", "E" (entrance), or "" outside dungeons. */
    @JvmField var currentFloor = ""
    @JvmField var dungeonStats = IntArray(8)

    @JvmField var lastWolfToothDropTime = -1L
    @JvmField var lastRevenantFleshDropTime = -1L
    @JvmField var lastTarantulaWebDropTime = -1L
    @JvmField var lastSlayerDropTime = -1L
    @JvmField var lastDragonDropTime = -1L
    @JvmField var endstoneProtectorDownTime = -1L
    @JvmField var slayerQuestStartTime = -1L
    @JvmField var summoningEyePlacedTime = -1L

    /** When the lowest BIN prices last downloaded; joining a world or a dungeon refreshes them after a while. */
    @JvmField var lastPriceDownloadTime = 0L

    /** Lowest BIN and bazaar prices by Skyblock id, once loaded. */
    @JvmField var itemPrices: MutableMap<String, Double>? = null

    /** UUIDs of the player's items on the auction house, for marking duplicates. */
    @JvmField var auctionItemUuids: MutableSet<String>? = null

    /** Entities the player hit (cleared on joining a world). */
    @JvmField val attackedEntities: MutableSet<net.minecraft.world.entity.Entity> = HashSet()

    /** Blocks changed nearby (cleared on joining a world). */
    @JvmField val changedBlocks: MutableSet<net.minecraft.core.BlockPos> = HashSet()

    /** Where the treasure hunter's clue points, until the treasure is found. */
    @JvmField var treasureLocation: dev.cd.openextras_reborn.common.data.waypoint.TreasureHunterLocation? = null

    @JvmField var giantKillPending = false

    /** Zealots killed, for the Golem Loot display. */
    @JvmField var zealotKills = 0

    /** Whether the special zealot's eye warning was shown; Show Only For Own Boss then marks a fresh boss nearby. */
    @JvmField var enderEyeWarningShown = false

    /** The tab list's commission lines, for the Mining Utilities display. */
    @JvmField var commissionLines: List<String> = ArrayList()

    /** Time to the next Star Cult ("§aActive!" while one is on), or "". */
    @JvmField var starCultTimerText = ""

    /** Time until the Puzzler can be done again, or "". */
    @JvmField var puzzlerTimerText = ""

    /** The held drill's fuel, or "". */
    @JvmField var fuelDisplayText = ""

    @JvmField var partyCheckRequested = false
    @JvmField var partyCheckRunning = false
    @JvmField var awaitingPartyList = false
    @JvmField var partyListText: String? = null
}
