package dev.cd.openextras_reborn.config.annotation

/** A value kept between sessions under [value]. Ported from OpenExtras config.annotation.PersistentValue. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class PersistentValue(val value: String)
