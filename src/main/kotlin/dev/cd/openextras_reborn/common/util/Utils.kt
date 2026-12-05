package dev.cd.openextras_reborn.common.util

import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack

/**
 * General helpers. Ported from OpenExtras common.util.Utils, one function at a time as the code
 * that needs them is ported.
 */
object Utils {
    /**
     * The texture value (base64) of a player head, or null. 1.8.9 read it from the
     * `SkullOwner.Properties.textures[0].Value` tag; 26.3 keeps it in the profile component.
     */
    @JvmStatic
    fun getSkullTexture(stack: ItemStack?): String? {
        if (stack == null || stack.isEmpty) return null
        val profile = stack.get(DataComponents.PROFILE) ?: return null
        return profile.partialProfile().properties().get("textures").firstOrNull()?.value()
    }
}
