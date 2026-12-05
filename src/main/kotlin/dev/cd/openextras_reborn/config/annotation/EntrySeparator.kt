package dev.cd.openextras_reborn.config.annotation

/** How a [CustomEntryList] is written. Ported from OpenExtras config.annotation.EntrySeparator. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class EntrySeparator(val keyValueSeparator: String = "", val escapeChar: String = "")
