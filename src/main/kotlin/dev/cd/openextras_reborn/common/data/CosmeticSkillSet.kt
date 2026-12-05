package dev.cd.openextras_reborn.common.data

/** The skills that give no stats: Carpentry, Runecrafting, Social. Ported from OpenExtras common.data.CosmeticSkillSet. */
internal class CosmeticSkillSet : HashSet<String>() {
    init {
        add("Carpentry")
        add("Runecrafting")
        add("Social")
    }
}
