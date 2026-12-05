package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket
import net.minecraft.world.scores.DisplaySlot

/**
 * Where the player is: on SkyBlock or not, the tab list's area and the island it names.
 *
 * Ported from OpenExtras common.util.LocationTracker. ScoreboardUtils (not ported yet) also sets
 * [onSkyblock], [subLocation] and [bingoProfile] from the sidebar.
 */
object LocationTracker {
    private val AREA_PATTERN = Regex("Area: (?<loc>.+)")

    var onSkyblock: Boolean = false
    var areaName: String = ""
    var bingoProfile: Boolean = false
    var subLocation: String = ""
    var currentIsland: SkyblockIsland = SkyblockIsland.UNKNOWN

    /** The sidebar objective changed: SkyBlock's is called "SBScoreboard". From the network thread. */
    fun onDisplayScoreboardPacket(packet: ClientboundSetDisplayObjectivePacket) {
        if (packet.slot != DisplaySlot.SIDEBAR) return
        onSkyblock = packet.objectiveName == "SBScoreboard"
    }

    @SubscribeEvent
    fun onTabListUpdate(event: TabListUpdateEvent) {
        if (!onSkyblock) return
        for (entry in event.entries) {
            if (entry.contains("Area")) {
                val match = AREA_PATTERN.find(Utils.stripFormatting(entry)) ?: continue
                areaName = match.groups["loc"]!!.value
                currentIsland = SkyblockIsland.fromName(areaName) ?: SkyblockIsland.UNKNOWN
                // TODO(port): WaypointRenderer.refreshActiveWaypoints() once waypoints are ported.
            } else if (entry.contains("Dungeon:")) {
                currentIsland = SkyblockIsland.UNKNOWN
                // TODO(port): WaypointRenderer.refreshActiveWaypoints() once waypoints are ported.
            }
        }
    }
}
