package dev.cd.openextras_reborn.common.data

import com.mojang.blaze3d.platform.InputConstants
import dev.cd.openextras_reborn.OpenExtrasReborn
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.resources.Identifier

/**
 * OpenExtras's key bindings, all unbound by default, in the "OpenExtras Reborn" controls category.
 * Each translation key's English text is OpenExtras's key name.
 *
 * Ported from OpenExtras common.data.KeyBindings.
 */
object KeyBindings {
    private val CATEGORY: KeyMapping.Category =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "main"))

    lateinit var config: KeyMapping
        private set
    lateinit var fishingTimer: KeyMapping
        private set
    lateinit var waypointToggle: KeyMapping
        private set
    lateinit var dwarvenMap: KeyMapping
        private set
    lateinit var freezePreviews: KeyMapping
        private set
    lateinit var devKey: KeyMapping
        private set
    lateinit var warpKey: KeyMapping
        private set

    fun register() {
        config = key("config")
        fishingTimer = key("fishing_timer")
        waypointToggle = key("waypoint_toggle")
        dwarvenMap = key("dwarven_map")
        freezePreviews = key("freeze_previews")
        devKey = key("dev")
        warpKey = key("warp")
    }

    private fun key(name: String): KeyMapping = KeyMappingHelper.registerKeyMapping(
        KeyMapping("key.${OpenExtrasReborn.MOD_ID}.$name", InputConstants.UNKNOWN.value, CATEGORY),
    )
}
