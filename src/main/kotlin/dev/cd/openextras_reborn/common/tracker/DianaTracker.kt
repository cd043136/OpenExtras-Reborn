package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.ItemCountChange
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import java.util.regex.Pattern

/**
 * Mythological ritual (Diana) burrow mobs, coins, chat drops and item drops, saved to
 * `MythosLoot.txt`. Values are written as strings. Every chat line passed in saves, matched or not.
 *
 * Ported from OpenExtras common.tracker.DianaTracker.
 */
object DianaTracker : AbstractTracker() {
    override val name = "MythosLoot.txt"

    private val COINS_PATTERN: Pattern = Pattern.compile("You dug out (?<coins>(\\w|,)+) coins!")

    var minosHunters = 0
        private set
    var gaiaConstructs = 0
        private set
    var siameseLynxes = 0
        private set
    var minotaurs = 0
        private set
    var minosChampions = 0
        private set
    var minosInquisitors = 0
        private set
    var griffinFeathers = 0
        private set
    var crownsOfGreed = 0
        private set
    var washedUpSouvenirs = 0
        private set
    var coins = 0
        private set
    var totalMobs = 0
        private set
    var ancientClaws = 0
        private set
    var enchantedGold = 0
        private set
    var enchantedIron = 0
        private set
    var antiqueRemedies = 0
        private set
    var tigerPlushies = 0
        private set
    var turtleShelmets = 0
        private set
    var daedalusSticks = 0
        private set
    var minosRelics = 0
        private set
    var chimeraBooks = 0
        private set

    fun onChatMessage(text: String) {
        val matcher = COINS_PATTERN.matcher(text)
        when {
            matcher.find() -> coins += matcher.group("coins").replace(",", "").toInt()
            text.endsWith("Griffin Feather!") -> griffinFeathers++
            text.endsWith("Crown of Greed!") -> crownsOfGreed++
            text.endsWith("Washed-up Souvenir!") -> washedUpSouvenirs++
            text.endsWith("Minos Hunter!") -> { minosHunters++; totalMobs++ }
            text.endsWith("Siamese Lynxes!") -> { siameseLynxes++; totalMobs++ }
            text.endsWith("Minotaur!") -> { minotaurs++; totalMobs++ }
            text.endsWith("Gaia Construct!") -> { gaiaConstructs++; totalMobs++ }
            text.endsWith("Minos Champion!") -> { minosChampions++; totalMobs++ }
            text.endsWith("Minos Inquisitor!") -> { minosInquisitors++; totalMobs++ }
        }
        save()
    }

    /** An enchanted ancient claw counts as 160 claws. */
    fun onItemGained(change: ItemCountChange) {
        val itemName = change.itemName
        val amount = change.amount
        when {
            "Ancient Claw" in itemName -> ancientClaws += if ("Enchanted" in itemName) 160 * amount else amount
            "Enchanted Gold" in itemName -> enchantedGold += amount
            "Enchanted Iron" in itemName -> enchantedIron += amount
            "Antique Remedies" in itemName -> { antiqueRemedies += amount; notifyRareDrop(itemName) }
            "Tiger Plushie" in itemName -> { tigerPlushies += amount; notifyRareDrop(itemName) }
            "Turtle Shelmet" in itemName -> { turtleShelmets += amount; notifyRareDrop(itemName) }
            "Daedalus Stick" in itemName -> daedalusSticks += amount
            "Minos Relic" in itemName -> { minosRelics += amount; notifyRareDrop(itemName) }
            "Enchanted Book" in itemName -> chimeraBooks += amount
            else -> return
        }
        DataFileManager.saveAll()
    }

    private fun notifyRareDrop(itemName: String) {
        if (!OerConfig.announceMythosLoot) return
        OeSounds.chime()
        ChatUtils.sendInfo("§6§lRARE DROP! $itemName")
    }

    override fun toJson() = JsonObject().apply {
        addProperty("coins", coins.toString())
        addProperty("feathers", griffinFeathers.toString())
        addProperty("cogs", crownsOfGreed.toString())
        addProperty("washed", washedUpSouvenirs.toString())
        addProperty("MINOS_HUNTER", minosHunters.toString())
        addProperty("SIAMESE_LYNXES", siameseLynxes.toString())
        addProperty("MINOTAUR", minotaurs.toString())
        addProperty("GAIA_CONSTRUCT", gaiaConstructs.toString())
        addProperty("MINOS_CHAMP", minosChampions.toString())
        addProperty("MINOS_INQUIS", minosInquisitors.toString())
        addProperty("ANCIENT_CLAWS", ancientClaws.toString())
        addProperty("ENCHANTED_GOLD", enchantedGold.toString())
        addProperty("ENCHANTED_IRON", enchantedIron.toString())
        addProperty("ANTIQUE_REMEDIES", antiqueRemedies.toString())
        addProperty("TIGER_PLUSHIES", tigerPlushies.toString())
        addProperty("SHELMETS", turtleShelmets.toString())
        addProperty("STICKS", daedalusSticks.toString())
        addProperty("RELICS", minosRelics.toString())
        addProperty("CHIMERA", chimeraBooks.toString())
    }

    override fun fromJson(json: JsonObject) {
        coins = getInt(json, "coins")
        griffinFeathers = getInt(json, "feathers")
        crownsOfGreed = getInt(json, "cogs")
        washedUpSouvenirs = getInt(json, "washed")
        minosHunters = getInt(json, "MINOS_HUNTER")
        siameseLynxes = getInt(json, "SIAMESE_LYNXES")
        minotaurs = getInt(json, "MINOTAUR")
        gaiaConstructs = getInt(json, "GAIA_CONSTRUCT")
        minosChampions = getInt(json, "MINOS_CHAMP")
        minosInquisitors = getInt(json, "MINOS_INQUIS")
        totalMobs = minosChampions + siameseLynxes + minotaurs + gaiaConstructs + minosHunters + minosInquisitors
        ancientClaws = getInt(json, "ANCIENT_CLAWS")
        enchantedGold = getInt(json, "ENCHANTED_GOLD")
        enchantedIron = getInt(json, "ENCHANTED_IRON")
        antiqueRemedies = getInt(json, "ANTIQUE_REMEDIES")
        tigerPlushies = getInt(json, "TIGER_PLUSHIES")
        turtleShelmets = getInt(json, "SHELMETS")
        daedalusSticks = getInt(json, "STICKS")
        minosRelics = getInt(json, "RELICS")
        chimeraBooks = getInt(json, "CHIMERA")
    }
}
