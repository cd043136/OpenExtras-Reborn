package dev.cd.openextras_reborn.common.util

import java.util.regex.Matcher

/** A dungeon party member: name, class level and class. Ported from OpenExtras common.util.Dungeoneer. */
class Dungeoneer private constructor(
    private val name: String,
    private val level: Int,
    private val className: String,
) {
    /** From a matcher with the groups `name`, `level` (roman) and `class`. */
    internal constructor(matcher: Matcher) :
        this(matcher.group("name"), Utils.romanToInt(matcher.group("level")), matcher.group("class"))

    override fun toString(): String = "Dungeoneer{name='$name', level=$level, className='$className'}"

    fun getName(): String = name

    fun getLevel(): Int = level

    fun getClassName(): String = className
}
