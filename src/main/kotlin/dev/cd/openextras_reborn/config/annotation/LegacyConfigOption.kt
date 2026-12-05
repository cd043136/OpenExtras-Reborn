package dev.cd.openextras_reborn.config.annotation

/** Ported from OpenExtras config.annotation.LegacyConfigOption. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class LegacyConfigOption(
    val name: String,
    val type: LegacyOptionType,
    val description: String = "",
    val category: String,
    val subcategory: String,
    val buttonText: String = "",
    val suffix: String = "",
    val sliderNames: Array<String> = [],
    val min: Int = 0,
    val max: Int = 0,
)
