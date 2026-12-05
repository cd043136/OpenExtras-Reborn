package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject

/**
 * Crystal Hollows / Dwarven Mines totals, saved to `MiningLoot.txt`. Mined blocks save once more
 * than 10 have been added since the last save that counted them.
 *
 * Ported from OpenExtras common.tracker.MiningTracker.
 */
object MiningTracker : AbstractTracker() {
    override val name = "MiningLoot.txt"

    var titaniums = 0
        private set
    var commissions = 0
        private set
    var blocksMined = 0
        private set
    var monoliths = 0
        private set
    var mithrilPowder = 0
        private set
    var gemstonePowder = 0
        private set
    var chestsOpened = 0
        private set
    var chestsFound = 0
        private set
    private var lastSavedBlocksMined = 0

    fun addCommission() {
        commissions++
        lastSavedBlocksMined = blocksMined
        save()
    }

    fun addBlocksMined(amount: Int) {
        blocksMined += amount
        if (blocksMined - lastSavedBlocksMined <= 10) return
        lastSavedBlocksMined = blocksMined
        save()
    }

    fun addMonolith() {
        monoliths++
        save()
    }

    fun addTitanium() {
        titaniums++
        lastSavedBlocksMined = blocksMined
        save()
    }

    fun addPowder(mithril: Boolean, amount: Int) {
        if (mithril) mithrilPowder += amount else gemstonePowder += amount
        save()
    }

    fun addChestFound() {
        chestsFound++
        save()
    }

    fun addChestOpened() {
        chestsOpened++
        save()
    }

    override fun toJson() = JsonObject().apply {
        addProperty("titaniums", titaniums)
        addProperty("comms", commissions)
        addProperty("blocksMined", blocksMined)
        addProperty("monoliths", monoliths)
        addProperty("mithril", mithrilPowder)
        addProperty("gemstone", gemstonePowder)
        addProperty("chestsFound", chestsFound)
        addProperty("chestsOpened", chestsOpened)
    }

    override fun fromJson(json: JsonObject) {
        titaniums = getInt(json, "titaniums")
        commissions = getInt(json, "comms")
        blocksMined = getInt(json, "blocksMined")
        monoliths = getInt(json, "monoliths")
        mithrilPowder = getInt(json, "mithril")
        gemstonePowder = getInt(json, "gemstone")
        chestsFound = getInt(json, "chestsFound")
        chestsOpened = getInt(json, "chestsOpened")
    }
}
