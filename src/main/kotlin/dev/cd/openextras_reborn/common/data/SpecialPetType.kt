package dev.cd.openextras_reborn.common.data

/** Pets with their own level curve or perks, by API pet name. Ported from OpenExtras common.data.SpecialPetType. */
enum class SpecialPetType(private val petName: String) {
    ROCK("ROCK"),
    WITHER_SKELETON("WITHER_SKELETON"),
    ENDER_DRAGON("ENDER_DRAGON"),
    GOLEM("GOLEM"),
    MAGMA_CUBE("MAGMA_CUBE"),
    PIGMAN("PIGMAN"),
    TIGER("TIGER"),
    ZOMBIE("ZOMBIE"),
    LION("LION"),
    GDRAG("GOLDEN_DRAGON"),
    ;

    companion object {
        @JvmStatic
        internal fun fromName(text: String): SpecialPetType? = entries.firstOrNull { text == it.petName }
    }
}
