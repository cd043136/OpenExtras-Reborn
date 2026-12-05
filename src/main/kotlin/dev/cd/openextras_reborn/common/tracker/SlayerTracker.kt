package dev.cd.openextras_reborn.common.tracker

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * Slayer drops per boss type, bosses since the last RNG drop, sven pack mobs and total boss
 * spawn-and-kill times, saved to `SlayerLoot.txt`.
 *
 * Index 0 of the enderman, blaze and vampire arrays (8 for sven and tarantula, 9 for revenant)
 * counts bosses slain. Sven drops are read back from keys that are never written, so they start
 * at 0 each launch, as in OpenExtras.
 *
 * Ported from OpenExtras common.tracker.SlayerTracker.
 */
object SlayerTracker : AbstractTracker() {
    override val name = "SlayerLoot.txt"

    /** Drop name in chat → index in that slayer's drop array, per slayer ("sven", "tar", "rev", "ender", "blaze", "vamp"). */
    val RARE_DROPS: Map<String, Map<String, Int>> = mapOf(
        "sven" to mapOf(
            "Wolf Tooth" to 0, "Hamster Wheel" to 1, "Spirit Rune" to 2, "Enchanted Book" to 3, "Red Claw Egg" to 4,
            "Couture Rune" to 5, "Grizzly Bait" to 6, "Overflux Capacitor" to 7,
        ),
        "tar" to mapOf(
            "Tarantula Web" to 0, "Toxic Arrow Poison" to 1, "Bite Rune" to 2, "Enchanted Book" to 3,
            "Spider Catalyst" to 4, "Tarantula Talisman" to 5, "Fly Swatter" to 6, "Digested Mosquito" to 7,
        ),
        "rev" to mapOf(
            "Revenant Flesh" to 0, "Foul Flesh" to 1, "Pestilence Rune" to 2, "Enchanted Book" to 3,
            "Undead Catalyst" to 4, "Beheaded Horror" to 5, "Revenant Catalyst" to 6, "Snake Rune" to 7,
            "Scythe Blade" to 8, "Revenant Viscera" to 10, "Shard of the Shredded" to 11, "Warden Heart" to 12,
        ),
        "ender" to mapOf(
            "Smarty Pants" to 1, "Mana Steal" to 2, "Twilight Arrow Poison" to 3, "Null Atom" to 4, "End Rune" to 5,
            "Endersnake Rune" to 6, "Sinful Dice" to 7, "Transmission Tuner" to 8, "Summoning Eye" to 9,
            "Etherwarp Merger" to 10, "Enchant Rune" to 11, "Handy Blood Chalice" to 12,
            "Pocket Espresso Machine" to 13, "Void Conqueror" to 14, "Judgement Core" to 15,
            "Exceedingly Rare Ender Artifact" to 16, "Ender Slayer VII" to 17,
        ),
        "blaze" to mapOf(
            "Lavatears Rune" to 1, "Wisp's Ice-Flavored Water" to 2, "Magma Arrows" to 3, "Mana Disintegrator" to 4,
            "Scorched Books" to 5, "Kelvin Inverter" to 6, "Blaze Rod Dist" to 7, "Glowstone Dist" to 8,
            "Magma Cream Dist" to 9, "Nether Wart Dist" to 10, "Gabagool Dist" to 11, "Scorched Power" to 12,
            "Archfiend Dice" to 13, "Fire Aspect III" to 14, "Fiery Burst Rune" to 15, "Flawed Opal Gems" to 16,
            "Duplex I" to 17, "High Class Archfiend" to 18, "Engineering Plans" to 19, "Subzero Inverter" to 20,
        ),
        "vamp" to mapOf(
            "Enchanted Book Bundle" to 1, "Soultwist Rune" to 2, "Bubba Blister" to 3,
            "Fang-tastic Chocolate Chip" to 4, "Guardian Lucky Block" to 5, "McGrubber's Burger" to 6,
            "Unfanged Vampire Part" to 7, "Legendary Book Bundle" to 8,
        ),
    )

    private val REVENANT_KEYS = listOf(
        "Revenant Flesh", "Foul Flesh", "Pestilence Runes", "Smite VII Books", "Undead Catalysts",
        "Beheaded Horrors", "Revenant Catalysts", "Snake Runes", "Scythe Blades", "Revenant Bosses Slain",
        "Revenant Viscera", "Shards", "Warden Hearts",
    )
    private val TARANTULA_KEYS = listOf(
        "Tarantula Webs", "Toxic Arrow Poison", "Bite Runes", "Bane VI Books", "Spider Catalysts",
        "Tarantula Talismans", "Fly Swatters", "Digested Mosquitos", "Tarantula Bosses Slain",
    )
    private val SVEN_KEYS = listOf(
        "Wolf Teeth", "Hamster Wheels", "Spirit Runes", "Critical VI Books", "Red Claw Eggs", "Couture Runes",
        "Grizzly Baits", "Overflux Capacitors", "Sven Bosses Slain",
    )

    val revenantDrops = IntArray(13)
    val tarantulaDrops = IntArray(9)
    val svenDrops = IntArray(9)
    val endermanDrops = IntArray(18)
    val blazeDrops = IntArray(21)
    val vampireDrops = IntArray(9)

    var displayedSlayer = ""

    /** Drops only save while this is set (and counters are kept across restarts). */
    var dirty = false
    var lastRngTime = -1L
        private set
    var bossesSinceRng = 0
        private set
    var svenFollowers = 0
    var alphas = 0
    var beasts = 0
    var mutants = 0
    var champions = 0
    var deformed = 0
    var totalRevenantTime = 0
        private set
    var totalTarantulaTime = 0
        private set
    var totalSvenTime = 0
        private set

    private var canUndo = false
    private var lastAddedTime = 0
    private var lastSlayerType: String? = null

    /** The `/undolastslayer` command: takes the last added boss time back off, once. */
    fun undoLastBossTime() {
        if (!canUndo) {
            ChatUtils.sendInfo("This action has already expired!")
            return
        }
        canUndo = false
        val type = lastSlayerType ?: return
        when {
            "rev" in type -> totalRevenantTime -= lastAddedTime
            "tar" in type -> totalTarantulaTime -= lastAddedTime
            "sven" in type -> totalSvenTime -= lastAddedTime
            else -> return
        }
        ChatUtils.sendInfo("Last time removed")
    }

    private fun resetRngCounter() {
        lastRngTime = System.currentTimeMillis()
        bossesSinceRng = 0
    }

    /**
     * Counts [amount] of drop [index] for [slayer]. A boss kill adds to the bosses since RNG; a rare
     * drop shows its name as a title (if announced) and, for most slayers, resets that counter.
     */
    fun addDrop(slayer: String, index: Int, amount: Int) {
        val rareDrop = when (slayer) {
            "sven" -> {
                svenDrops[index] += amount
                if (index == 8) {
                    // TODO(port-link): MiscFeatures.lastWolfToothDropTime = now
                    bossKilled()
                    null
                } else if (index < 4) null else RareDrop(reset = true)
            }
            "tar" -> {
                tarantulaDrops[index] += amount
                if (index == 8) {
                    // TODO(port-link): MiscFeatures.lastTarantulaWebDropTime = now
                    bossKilled()
                    null
                } else if (index < 5) null else RareDrop(reset = true)
            }
            "rev" -> {
                revenantDrops[index] += amount
                if (index == 9) {
                    // TODO(port-link): MiscFeatures.lastRevenantFleshDropTime = now
                    bossKilled()
                    null
                } else if ((index < 7 && index != 5) || index == 10) null else RareDrop(reset = true)
            }
            "ender" -> {
                endermanDrops[index] += amount
                if (index == 0) {
                    bossKilled()
                    null
                } else if (index < 11) null else RareDrop(reset = true)
            }
            "blaze" -> {
                blazeDrops[index] += amount
                if (index == 0) {
                    bossKilled()
                    null
                } else if (index < 12) null else RareDrop(reset = index >= 17)
            }
            "vamp" -> {
                vampireDrops[index] += amount
                if (index == 0) {
                    bossKilled()
                    null
                } else if (index < 5) null else RareDrop(reset = false)
            }
            else -> null
        }
        if (rareDrop != null) {
            if (OerConfig.announceRareDrops) {
                RARE_DROPS.getValue(slayer).entries.firstOrNull { it.value == index }?.let { showTitle("§a" + it.key, 2) }
            }
            if (rareDrop.reset) resetRngCounter()
        }
        if (!OerConfig.resetCounterOnRestart && dirty) save()
    }

    private class RareDrop(val reset: Boolean)

    private fun bossKilled() {
        // TODO(port-link): MiscFeatures.lastSlayerDropTime = System.currentTimeMillis()
        bossesSinceRng++
    }

    // TODO(port-link): HudManager.showTitle(text, seconds)
    @Suppress("UNUSED_PARAMETER")
    private fun showTitle(text: String, seconds: Int) {
    }

    /**
     * Reads the spawn and kill times off a slayer quest's completion item ("…: 1m23s"), adds them to
     * that slayer's total and offers a chat click to take them back off. Times of an hour or more,
     * or without minutes, are skipped.
     */
    fun onBossCompletedItem(stack: ItemStack) {
        var boss: String? = null
        var spawnTime: String? = null
        var killTime: String? = null
        for (line in Utils.getLore(stack)) {
            when {
                "Boss" in line -> boss = line
                "spawn" in line -> spawnTime = line
                "kill" in line -> killTime = line
            }
        }
        if (boss == null || spawnTime == null || killTime == null) return
        if ("hour" in spawnTime || "hour" in killTime) return
        if (":" !in spawnTime || ":" !in killTime) return
        val spawn = spawnTime.split(":")[1].trim()
        val kill = killTime.split(":")[1].trim()
        try {
            spawn.replace("m", "").replace("s", "").toInt()
            kill.replace("m", "").replace("s", "").toInt()
        } catch (_: NumberFormatException) {
            return
        }
        if ("m" !in spawn || "m" !in kill) return
        val seconds = minutesSeconds(spawn) + minutesSeconds(kill)
        when {
            "Reve" in boss -> { totalRevenantTime += seconds; lastSlayerType = "rev" }
            "Tar" in boss -> { totalTarantulaTime += seconds; lastSlayerType = "tar" }
            "Sven" in boss -> { totalSvenTime += seconds; lastSlayerType = "sven" }
        }
        lastAddedTime = seconds
        canUndo = true
        ChatUtils.addMessage(
            Component.literal(OpenExtrasReborn.CHAT_PREFIX + "Click here to remove last updated data! §7" + seconds + " seconds")
                .withStyle { it.withClickEvent(ClickEvent.RunCommand("undolastslayer")) },
        )
    }

    /** "12m34s" → 754. */
    private fun minutesSeconds(text: String): Int {
        val parts = text.split("m")
        return parts[0].toInt() * 60 + parts[1].replace("s", "").toInt()
    }

    override fun toJson() = JsonObject().apply {
        REVENANT_KEYS.forEachIndexed { i, key -> addProperty(key, revenantDrops[i]) }
        TARANTULA_KEYS.forEachIndexed { i, key -> addProperty(key, tarantulaDrops[i]) }
        for ((key, i) in RARE_DROPS.getValue("ender")) addProperty(key, endermanDrops[i])
        addProperty("Ender Bosses Slain", endermanDrops[0])
        for ((key, i) in RARE_DROPS.getValue("blaze")) addProperty(key, blazeDrops[i])
        addProperty("Blaze Bosses Slain", blazeDrops[0])
        for ((key, i) in RARE_DROPS.getValue("vamp")) addProperty(key, vampireDrops[i])
        addProperty("Vamp Bosses Slain", vampireDrops[0])
        addProperty("totalRevTime", totalRevenantTime)
        addProperty("totalTarTime", totalTarantulaTime)
        addProperty("totalSvenTime", totalSvenTime)
        addProperty("timeofLastRNG", lastRngTime)
        addProperty("bossesSinceRNG", bossesSinceRng)
        addProperty("svenfollowers", svenFollowers)
        addProperty("alphas", alphas)
        addProperty("beasts", beasts)
        addProperty("mutants", mutants)
        addProperty("champions", champions)
        addProperty("deformed", deformed)
    }

    override fun fromJson(json: JsonObject) {
        REVENANT_KEYS.forEachIndexed { i, key -> revenantDrops[i] = getInt(json, key) }
        TARANTULA_KEYS.forEachIndexed { i, key -> tarantulaDrops[i] = getInt(json, key) }
        SVEN_KEYS.forEachIndexed { i, key -> svenDrops[i] = getInt(json, key) }
        for ((key, i) in RARE_DROPS.getValue("ender")) endermanDrops[i] = getInt(json, key)
        endermanDrops[0] = getInt(json, "Ender Bosses Slain")
        for ((key, i) in RARE_DROPS.getValue("blaze")) blazeDrops[i] = getInt(json, key)
        blazeDrops[0] = getInt(json, "Blaze Bosses Slain")
        for ((key, i) in RARE_DROPS.getValue("vamp")) vampireDrops[i] = getInt(json, key)
        vampireDrops[0] = getInt(json, "Vamp Bosses Slain")
        lastRngTime = getLong(json, "timeofLastRNG")
        bossesSinceRng = getInt(json, "bossesSinceRNG")
        totalRevenantTime = getInt(json, "totalRevTime")
        totalTarantulaTime = getInt(json, "totalTarTime")
        totalSvenTime = getInt(json, "totalSvenTime")
        svenFollowers = getInt(json, "svenfollowers")
        alphas = getInt(json, "alphas")
        beasts = getInt(json, "beasts")
        mutants = getInt(json, "mutants")
        champions = getInt(json, "champions")
        deformed = getInt(json, "deformed")
    }
}
