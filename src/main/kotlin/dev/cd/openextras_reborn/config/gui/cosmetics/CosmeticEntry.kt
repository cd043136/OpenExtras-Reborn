package dev.cd.openextras_reborn.config.gui.cosmetics

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig

/**
 * A cosmetic in the list: its name, an example line, its Buy button and favourite star. Its [id]
 * is the id of its Buy button (the star's is `id + 1000`), handed out from 100 up.
 *
 * Cosmetics were only ever owned through the removed server sync, so every one is offered to buy;
 * the store link is gone too, so Buy does nothing.
 *
 * Ported from OpenExtras config.gui.cosmetics.CosmeticEntry.
 */
class CosmeticEntry(val categoryKey: String, cosmeticId: String) {
    val id = nextId++
    val displayName: String
    val example: String
    var toggleButton: CosmeticToggleButton? = null
    lateinit var favoriteButton: CosmeticFavoriteButton
    var favorite = false

    init {
        val colorName = if (categoryKey == CosmeticsScreen.COLORED_NAMES) COLOR_NAMES[cosmeticId] else null
        if (colorName != null) {
            displayName = colorName
            example = "Ex: §" + cosmeticId + OpenExtrasReborn.username
        } else {
            displayName = cosmeticId
            example = ""
        }
    }

    fun setVisible(shown: Boolean) {
        toggleButton?.shown = shown
        favoriteButton.shown = shown
    }

    fun setY(y: Int) {
        toggleButton?.y = y
        favoriteButton.y = y
    }

    private val favoriteKey: String get() = Utils.stripFormatting(displayName).replace(" ", "_").lowercase()

    fun isFavoriteKeySaved(): Boolean = OerConfig.favoriteCosmetics.contains(favoriteKey)

    fun toggleFavorite() {
        if (OerConfig.favoriteCosmetics.contains(favoriteKey)) {
            OerConfig.favoriteCosmetics.remove(favoriteKey)
            favorite = false
        } else {
            OerConfig.favoriteCosmetics.add(favoriteKey)
            favorite = true
        }
    }

    override fun toString(): String = "$displayName - $id; "

    private companion object {
        var nextId = 100

        /** The name colours by formatting code (4, dark red, and c, red, were not offered). */
        val COLOR_NAMES = mapOf(
            "0" to "Black", "1" to "Dark Blue", "2" to "Dark Green", "3" to "Dark Aqua", "5" to "Dark Purple",
            "6" to "Gold", "7" to "Gray", "8" to "Dark Gray", "9" to "Blue", "a" to "Green", "b" to "Aqua",
            "d" to "Pink", "e" to "Yellow", "f" to "White",
        )
    }
}

/**
 * A cosmetics tab. Its [index] is the id of its tab button, handed out once from a counter shared
 * by every category ever made (Favorites and New Features are remade on every `initGui`, so their
 * indices keep growing, as in OpenExtras).
 *
 * Ported from OpenExtras config.gui.cosmetics.CosmeticCategory.
 */
class CosmeticCategory(val name: String) {
    var index = -1
        private set
    val entries: MutableList<CosmeticEntry> = ArrayList()

    fun assignIndex() {
        if (index != -1) return
        index = nextIndex++
    }

    override fun equals(other: Any?): Boolean = this === other || other is CosmeticCategory && name == other.name

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = "$name:$index {  } "

    private companion object {
        var nextIndex = 0
    }
}
