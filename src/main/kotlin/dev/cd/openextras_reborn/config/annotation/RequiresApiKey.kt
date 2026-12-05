package dev.cd.openextras_reborn.config.annotation

/** A setting that needs a Hypixel API key. Ported from OpenExtras config.annotation.RequiresApiKey. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class RequiresApiKey
