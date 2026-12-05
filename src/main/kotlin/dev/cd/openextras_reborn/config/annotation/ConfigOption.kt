package dev.cd.openextras_reborn.config.annotation

/**
 * A setting shown in the settings screen. Ported from OpenExtras config.annotation.ConfigOption.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class ConfigOption(
    val name: String,
    val type: OptionType,
    val description: String = "",
    val category: String,
    val subcategory: String,
    val buttonText: String = "",
    val suffix: String = "",
    val sliderNames: Array<String> = [],
    val min: Int = 0,
    val max: Int = 0,
)
