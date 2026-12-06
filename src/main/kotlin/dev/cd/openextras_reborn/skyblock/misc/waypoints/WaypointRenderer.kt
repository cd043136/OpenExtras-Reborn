package dev.cd.openextras_reborn.skyblock.misc.waypoints

import dev.cd.openextras_reborn.common.tracker.WaypointStore
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.WaypointFeatures
import net.minecraft.client.Minecraft

/**
 * Draws the waypoints of the active folders for the current area (each in its folder's colour,
 * through walls if the folder says so); a point's name shows close up or when looked at.
 *
 * Ported from OpenExtras skyblock.misc.waypoints.WaypointRenderer.
 */
object WaypointRenderer {
    private var activeWaypoints: Set<Waypoint> = HashSet()

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        if (mc.level == null || !LocationTracker.onSkyblock) return
        val viewer = mc.cameraEntity ?: return
        try {
            val view = WaypointFeatures.MarkerView(viewer, viewer.getPosition(event.partialTicks), event.partialTicks)
            for (w in activeWaypoints) {
                WaypointFeatures.drawMarker(view, w.x, w.y, w.z, "§b" + w.name + " ", w.name.isNotEmpty(), w.color, w.seeThrough)
            }
        } catch (_: Exception) {
        }
    }

    /** The points of the active folders whose location is the current area. */
    fun refreshActiveWaypoints() {
        val points = HashSet<Waypoint>()
        for (group in WaypointStore.WAYPOINT_GROUPS) {
            if (group.active && group.location == LocationTracker.areaName) {
                group.points.forEach { points.add(it.withColor(group.color).withSeeThrough(group.seeThrough)) }
            }
        }
        activeWaypoints = points
    }
}
