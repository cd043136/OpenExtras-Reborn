package dev.cd.openextras_reborn.screens.menus.pets

import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.Rarity
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.service.CachedData
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack

/**
 * A pet shown in the pets menu: its item, the chest [slot] it came from (or its place in the pet
 * list, for the favourites bar), and what its name and lore say: level, rarity, XP progress, and
 * whether it is summoned. [missingUuid] marks a pet the profile doesn't know (shown with a "?").
 *
 * Ported from OpenExtras screens.menus.pets.PetEntry.
 */
class PetEntry(val stack: ItemStack?, val slot: Int) {
    /** The head's texture value. */
    var skullOwner = ""
    var missingUuid = false
    var uuid: String? = null
    var level = 1
    var progress = 0.0f
    var favorite = false
    var summoned = false
    var rarity: Rarity? = null
    var hasCustomColor = false
    var customColor = -1

    init {
        if (stack != null) {
            applyCustomSkin()
            val itemUuid = Utils.getItemUuid(stack)
            if (itemUuid.isNotEmpty()) uuid = itemUuid
            var matcher = PetData.PET_NAME_PATTERN.matcher(stack.hoverName.legacyText)
            if (matcher.find()) {
                level = matcher.group("level").toInt()
                Rarity.fromToString("§" + matcher.group("tierColor"))?.let { rarity = it }
            }
            if (OerConfig.favoritedPets.contains(uuid)) favorite = true
            val lore = Utils.getLore(stack)
            for (i in lore.indices.reversed()) {
                var line = lore[i]
                if (line.contains("Click to") && line.contains("despawn")) summoned = true
                line = Utils.stripFormatting(line)
                if (line.contains("MAX LEVEL")) progress = 1.0f
                matcher = PetData.PROGRESS_PATTERN.matcher(line)
                if (matcher.find()) {
                    progress = matcher.group("percent").replace(",", "").toDouble().toFloat() / 100.0f
                }
            }
        }
    }

    /** Sets the UUID and picks up the pet's custom colour (Custom Pet Colors) and favourite mark. */
    fun withUuid(uuid: String): PetEntry {
        this.uuid = uuid
        if (uuid != "") {
            for (entry in OerConfig.customPetColors) {
                if (entry.key == uuid) {
                    customColor = entry.value!!.toInt()
                    hasCustomColor = true
                }
            }
        }
        if (OerConfig.favoritedPets.contains(this.uuid)) favorite = true
        return this
    }

    fun withProgress(progress: Float): PetEntry {
        this.progress = progress
        return this
    }

    /** Custom Pet Skins: a head whose texture has a replacement takes it. */
    fun applyCustomSkin() {
        val stack = stack ?: return
        val texture = stack.skullTexture() ?: return
        skullOwner = texture
        if (OerConfig.customPetSkins && CachedData.customSkullsByName.isNotEmpty()) {
            CachedData.customSkullsByName[texture]?.let { stack.set(DataComponents.PROFILE, it) }
        }
    }
}

/** A head's texture value, or null for an item without a profile. */
internal fun ItemStack.skullTexture(): String? {
    val profile = get(DataComponents.PROFILE) ?: return null
    return profile.partialProfile().properties().get("textures").firstOrNull()?.value() ?: ""
}
