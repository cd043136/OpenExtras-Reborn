package dev.cd.openextras_reborn.common.data

import net.minecraft.client.KeyMapping

/** OpenExtras's key bindings, all unbound by default. Ported from OpenExtras common.data.KeyBindings. */
class KeyBindings {
    private var config: KeyMapping? = null
    private var fishingTimer: KeyMapping? = null
    private var waypointToggle: KeyMapping? = null
    private var dwarvenMap: KeyMapping? = null
    private var freezePreviews: KeyMapping? = null
    private var devKey: KeyMapping? = null
    private var warpKey: KeyMapping? = null

    fun register() {
        config = OeKeyBinding("key.openextras-reborn.config")
        fishingTimer = OeKeyBinding("key.openextras-reborn.fishing_timer")
        waypointToggle = OeKeyBinding("key.openextras-reborn.waypoint_toggle")
        dwarvenMap = OeKeyBinding("key.openextras-reborn.dwarven_map")
        freezePreviews = OeKeyBinding("key.openextras-reborn.freeze_previews")
        devKey = OeKeyBinding("key.openextras-reborn.dev")
        warpKey = OeKeyBinding("key.openextras-reborn.warp")
    }

    fun getConfigKey() = config

    fun getFishingTimerKey() = fishingTimer

    fun getWaypointToggleKey() = waypointToggle

    fun getDwarvenMapKey() = dwarvenMap

    fun getFreezePreviewsKey() = freezePreviews

    fun getDevKey() = devKey

    fun getWarpKey() = warpKey
}
