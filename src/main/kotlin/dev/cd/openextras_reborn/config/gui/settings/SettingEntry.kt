package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.annotation.RequiresApiKey
import dev.cd.openextras_reborn.config.annotation.UseAtOwnRisk
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import java.lang.reflect.Field
import kotlin.math.roundToInt

/**
 * One setting in the settings screen: its value, read from and written to its [OerConfig] field,
 * and its control and favourite buttons. Ids start at 100, as the screen tells tab buttons
 * (below 100) from settings (100-999) and favourite stars (1000+) by id.
 *
 * Ported from OpenExtras config.gui.settings.SettingEntry.
 */
class SettingEntry(val option: ConfigOption, val field: Field) {
    val id = nextId++
    val name: String = option.name
    val description: String = option.description
    val type: OptionType = option.type
    val requiresApiKey = field.isAnnotationPresent(RequiresApiKey::class.java)
    val useAtOwnRisk = field.isAnnotationPresent(UseAtOwnRisk::class.java)
    var displayName: String = ""

    var toggleButton: SettingToggleButton? = null
        private set
    var sliderButton: SettingSliderButton? = null
        private set
    lateinit var favoriteButton: SettingFavoriteButton

    var switchValue = false
        private set
    var favorite = false
    var intValue = 0
        private set
    private var min = 0
    private var max = 0

    init {
        when (type) {
            OptionType.SWITCH -> {
                switchValue = field.getBoolean(null)
                if (requiresApiKey) ConfigManager.apiKeyOptionValues[field] = switchValue
            }
            OptionType.SLIDER -> {
                intValue = field.getInt(null)
                max = option.max
                min = option.min
            }
            OptionType.COLOR, OptionType.BUTTON -> switchValue = false
        }
    }

    fun setControlButton(button: LegacyButton) {
        when (button) {
            is SettingToggleButton -> toggleButton = button
            is SettingSliderButton -> sliderButton = button
        }
    }

    fun setVisible(shown: Boolean) {
        val toggle = toggleButton
        if (toggle != null) toggle.shown = shown else sliderButton?.visible = shown
        favoriteButton.shown = shown
    }

    fun setY(y: Int) {
        val toggle = toggleButton
        if (toggle != null) toggle.y = y else sliderButton?.yPosition = y
        favoriteButton.y = y
    }

    private val favoriteKey: String get() = Utils.stripFormatting(name).replace(" ", "_").lowercase()

    fun isFavoriteKeySaved(): Boolean = OerConfig.favorites.contains(favoriteKey)

    fun toggleFavorite() {
        if (OerConfig.favorites.contains(favoriteKey)) {
            OerConfig.favorites.remove(favoriteKey)
            favorite = false
        } else {
            OerConfig.favorites.add(favoriteKey)
            favorite = true
        }
    }

    fun reloadValue() {
        when (type) {
            OptionType.SWITCH -> switchValue = field.getBoolean(null)
            OptionType.SLIDER -> intValue = field.getInt(null)
            else -> {}
        }
    }

    fun toSliderFraction(value: Float): Float =
        if (type == OptionType.SLIDER) (value - min) / (max - min) else 0.0f

    /** Sets the value from a slider position and returns it. */
    fun fromSliderFraction(fraction: Float): Float {
        if (type == OptionType.SLIDER) intValue = (fraction * (max - min) + min).roundToInt()
        return intValue.toFloat()
    }

    fun toggleSwitch() {
        switchValue = !switchValue
        runCatching { field.setBoolean(null, switchValue) }
    }

    fun setSwitchValue(value: Boolean) {
        if (type != OptionType.SWITCH) return
        runCatching {
            field.setBoolean(null, value)
            switchValue = value
        }
    }

    fun saveIntValue() {
        runCatching { field.setInt(null, intValue) }
    }

    private companion object {
        var nextId = 100
    }
}
