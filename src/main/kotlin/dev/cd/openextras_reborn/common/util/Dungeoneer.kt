package dev.cd.openextras_reborn.common.util

import java.util.regex.Matcher

/** A dungeon party member: name, class level and class. Ported from OpenExtras common.util.Dungeoneer. */
class Dungeoneer(val name: String, val level: Int, val className: String) {
    /** From a matcher with the groups `name`, `level` (roman) and `class`. */
    constructor(matcher: Matcher) :
        this(matcher.group("name"), Utils.romanToInt(matcher.group("level")), matcher.group("class"))

    override fun toString(): String = "Dungeoneer{name='$name', level=$level, className='$className'}"
}
