package dev.cd.openextras_reborn.config.annotation

/** A list stored in the config file under [value]. Ported from OpenExtras config.annotation.CustomList. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class CustomList(val value: String)
