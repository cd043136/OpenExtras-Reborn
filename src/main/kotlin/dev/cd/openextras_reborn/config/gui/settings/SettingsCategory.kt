package dev.cd.openextras_reborn.config.gui.settings

/**
 * A settings tab. Its [index] is the id of its tab button; it is handed out once, from a counter
 * shared by every category ever made (the Favorites and New Features tabs are remade on every
 * `initGui`, so their indices keep growing, as in OpenExtras).
 *
 * Ported from OpenExtras config.gui.settings.SettingsCategory.
 */
class SettingsCategory(val name: String) {
    var index = -1
        private set
    val subcategories: MutableList<SettingsSubcategory> = ArrayList()

    fun assignIndex() {
        if (index != -1) return
        index = nextIndex++
    }

    override fun equals(other: Any?): Boolean = this === other || other is SettingsCategory && name == other.name

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = "$name:$index { $subcategories } "

    private companion object {
        var nextIndex = 0
    }
}

/** A heading inside a settings tab. Ported from OpenExtras config.gui.settings.SettingsSubcategory. */
class SettingsSubcategory(val name: String) {
    val entries: MutableList<SettingEntry> = ArrayList()

    override fun equals(other: Any?): Boolean = this === other || other is SettingsSubcategory && name == other.name

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = "$name [ $entries ] "
}
