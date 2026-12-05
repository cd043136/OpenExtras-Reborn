package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject

/**
 * End golem kills and drops, saved to `GolemLoot.txt`.
 *
 * Ported from OpenExtras common.tracker.GolemTracker.
 */
object GolemTracker : AbstractTracker() {
    override val name = "GolemLoot.txt"

    var golemsKilled = 0
    var poppies = 0
        private set
    var enchantedEndstone = 0
        private set
    var epicGolems = 0
        private set
    var legendaryGolems = 0
        private set
    var tierBoostCores = 0
        private set
    var crystalFragments = 0
        private set

    /** [drop]: 0 poppy, 1 enchanted end stone, 2 epic pet, 3 legendary pet, 4 tier boost core, 5 crystal fragment. */
    fun addDrop(drop: Int, amount: Int) {
        when (drop) {
            0 -> poppies += amount
            1 -> enchantedEndstone += amount
            2 -> epicGolems += amount
            3 -> legendaryGolems += amount
            4 -> tierBoostCores += amount
            5 -> crystalFragments += amount
        }
        save()
    }

    override fun toJson() = JsonObject().apply {
        addProperty("golemsKilled", golemsKilled)
        addProperty("poppies", poppies)
        addProperty("enchantedEndstone", enchantedEndstone)
        addProperty("epicGolems", epicGolems)
        addProperty("legGolems", legendaryGolems)
        addProperty("tierCores", tierBoostCores)
        addProperty("crystals", crystalFragments)
    }

    override fun fromJson(json: JsonObject) {
        golemsKilled = getInt(json, "golemsKilled")
        poppies = getInt(json, "poppies")
        enchantedEndstone = getInt(json, "enchantedEndstone")
        epicGolems = getInt(json, "epicGolems")
        legendaryGolems = getInt(json, "legGolems")
        tierBoostCores = getInt(json, "tierCores")
        crystalFragments = getInt(json, "crystals")
    }
}
