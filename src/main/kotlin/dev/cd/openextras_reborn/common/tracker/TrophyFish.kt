package dev.cd.openextras_reborn.common.tracker

import dev.cd.openextras_reborn.common.data.Rarity

/**
 * Crimson Isle trophy fish: catches per tier (bronze, silver, gold, diamond) and which tiers were
 * ever caught. [sortedList] puts the fish with the fewest caught tiers first, then by rarity.
 *
 * Ported from OpenExtras common.tracker.TrophyFish.
 */
enum class TrophyFish(catchName: String?, val rarity: Rarity) {
    BLOBFISH(Rarity.COMMON),
    GUSHER(Rarity.COMMON),
    OBFUSCATED_1(Rarity.COMMON),
    FLYFISH(Rarity.UNCOMMON),
    LAVA_HORSE("Lavahorse", Rarity.UNCOMMON),
    MANA_RAY(Rarity.UNCOMMON),
    VANILLE(Rarity.UNCOMMON),
    VOLCANIC_STONEFISH(Rarity.RARE),
    GOLDEN_FISH(Rarity.RARE),
    SKELETON_FISH(Rarity.EPIC),
    STEAMING_HOT_FLOUNDER("Steaming-Hot Flounder", Rarity.EPIC),
    SULPHUR_SKITTER(Rarity.EPIC),
    OBFUSCATED_2(Rarity.EPIC),
    SOUL_FISH(Rarity.EPIC),
    MOLDFIN(Rarity.LEGENDARY),
    SLUGFISH(Rarity.LEGENDARY),
    OBFUSCATED_3(Rarity.MYTHIC),
    KARATE_FISH(Rarity.MYTHIC),
    ;

    constructor(rarity: Rarity) : this(null, rarity)

    /** The name in the catch message: e.g. "Volcanic Stonefish". */
    val catchName: String = catchName
        ?: name.lowercase().replace("_", " ").split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

    val count = IntArray(4)
    val caught = BooleanArray(4)

    /** The id in the profile API. */
    val apiName: String = when (name) {
        "OBFUSCATED_1" -> "obfuscated_fish_1"
        "OBFUSCATED_2" -> "obfuscated_fish_2"
        "OBFUSCATED_3" -> "obfuscated_fish_3"
        else -> name.lowercase()
    }

    fun addCatch(tier: String) {
        count[tierIndex(tier)]++
    }

    fun markCaught(tier: String) {
        caught[tierIndex(tier)] = true
    }

    /** Bit 0 bronze, 1 silver, 2 gold, 3 diamond. */
    val caughtTierMask: Int
        get() = caught.withIndex().sumOf { (i, c) -> if (c) 1 shl i else 0 }

    override fun toString(): String =
        "EnumTrophyFishes{count=" + count.contentToString() + ", caught=" + caught.contentToString() +
            ", catchName='" + catchName + "', rarity=" + rarity + "} " + name

    companion object {
        val sortedList: MutableList<TrophyFish> = entries.toMutableList()

        fun fromCatchName(text: String): TrophyFish? = entries.firstOrNull { it.catchName == text }

        /** BRONZE 0, SILVER 1, GOLD 2, DIAMOND 3; anything else counts as bronze. */
        fun tierIndex(tier: String): Int = when (tier) {
            "SILVER" -> 1
            "GOLD" -> 2
            "DIAMOND" -> 3
            else -> 0
        }

        fun sortList() {
            sortedList.sortWith { a, b -> (b.caughtTierMask - a.caughtTierMask) * 100 + a.rarity.compareTo(b.rarity) }
        }
    }
}
