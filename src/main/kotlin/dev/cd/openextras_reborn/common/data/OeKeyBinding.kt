package dev.cd.openextras_reborn.common.data

import com.mojang.blaze3d.platform.InputConstants
import dev.cd.openextras_reborn.OpenExtrasReborn
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.resources.Identifier

/**
 * An unbound key in the "OpenExtras Reborn" controls category, registered on creation.
 * [translationKey]'s English text is OpenExtras's key name.
 *
 * Ported from OpenExtras common.data's key binding class.
 */
internal class OeKeyBinding(translationKey: String) : KeyMapping(translationKey, InputConstants.UNKNOWN.value, CATEGORY) {
    init {
        KeyMappingHelper.registerKeyMapping(this)
    }

    companion object {
        val CATEGORY: Category = Category.register(Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "main"))
    }
}
