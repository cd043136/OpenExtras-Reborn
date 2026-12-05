package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.NamedEnum

/** A bestiary mob family: its API id and its place in the sort. Ported from OpenExtras common.data.BestiaryEntry. */
interface BestiaryEntry : NamedEnum {
    fun getApiId(): String

    fun getSortWeight(): Double
}
