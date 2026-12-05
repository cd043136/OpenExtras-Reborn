package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.BestiaryMob
import dev.cd.openextras_reborn.common.data.BestiaryProgress
import dev.cd.openextras_reborn.common.data.BestiaryUtils
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.SkillLevel
import dev.cd.openextras_reborn.common.data.SkillType
import dev.cd.openextras_reborn.common.data.SlayerLevel
import dev.cd.openextras_reborn.common.data.SlayerType
import dev.cd.openextras_reborn.common.data.XpTables
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.service.HypixelApi.NUMBER_FORMAT
import java.util.TreeMap

/**
 * Reads a player's stats out of a SkyBlock profile (as [HypixelApi.fetchSelectedProfile] returns
 * it): purse and bank, skills, slayers, dungeons, Crimson Isle, bestiary. A missing part gives the
 * placeholder OpenExtras showed ("0", "??:??.???", "Banking Api Off"...).
 *
 * Ported from OpenExtras service.HypixelApi (profile parsing).
 */
object ProfileStats {
    private fun member(profile: JsonObject, uuid: String): JsonObject = profile.getAsJsonObject("members").getAsJsonObject(uuid)

    fun catacombsJson(profile: JsonObject, uuid: String): JsonObject =
        member(profile, uuid).getAsJsonObject("dungeons").getAsJsonObject("dungeon_types").getAsJsonObject("catacombs")

    /** The bank balance as Java prints a double ("1.2345678E7"). */
    fun bankText(profile: JsonObject?): String {
        profile ?: return "Invalid Player Name or No Profiles!"
        return try {
            profile.getAsJsonObject("banking").get("balance").asDouble.toString()
        } catch (_: Exception) {
            "Banking Api Off"
        }
    }

    /** The purse as Java prints a double, "-1" without a profile. A missing member throws, as in OpenExtras. */
    fun purseText(profile: JsonObject?, uuid: String): String {
        profile ?: return "-1"
        return try {
            member(profile, uuid).get("coin_purse").asDouble.toString()
        } catch (_: StringIndexOutOfBoundsException) {
            "-1"
        }
    }

    /** Kuudra completions per tier (none, hot, burning, fiery, infernal), then each tier's highest wave. */
    fun kuudraCompletions(profile: JsonObject, uuid: String): IntArray {
        val tiers = arrayOf("none", "hot", "burning", "fiery", "infernal")
        val result = IntArray(tiers.size * 2)
        try {
            val json = member(profile, uuid).getAsJsonObject("nether_island_player_data").getAsJsonObject("kuudra_completed_tiers")
            for ((i, tier) in tiers.withIndex()) {
                if (json.has(tier) && !json.get(tier).isJsonNull) result[i] = json.get(tier).asInt
                val wave = "highest_wave_$tier"
                if (json.has(wave) && !json.get(wave).isJsonNull) result[i + tiers.size] = json.get(wave).asInt
            }
        } catch (_: Exception) {
        }
        return result
    }

    /** Points of each Dojo test, in the order the Crimson Isle lists them. */
    fun dojoScores(profile: JsonObject, uuid: String): IntArray {
        val tests = arrayOf("mob_kb", "wall_jump", "archer", "sword_swap", "snake", "fireball", "lock_head")
        val result = IntArray(7)
        try {
            val json = member(profile, uuid).getAsJsonObject("nether_island_player_data").getAsJsonObject("dojo")
            for ((i, test) in tests.withIndex()) {
                val key = "dojo_points_$test"
                if (json.has(key) && !json.get(key).isJsonNull) result[i] = json.get(key).asInt
            }
        } catch (_: Exception) {
        }
        return result
    }

    /** Mage and Barbarian reputation, the chosen faction in bold. */
    fun factionReputationText(profile: JsonObject, uuid: String): String {
        val builder = StringBuilder()
        try {
            val json = member(profile, uuid).getAsJsonObject("nether_island_player_data")
            var faction = "None"
            if (json.has("selected_faction") && !json.get("selected_faction").isJsonNull) faction = json.get("selected_faction").asString
            val mages = if (json.has("mages_reputation")) json.get("mages_reputation").asInt else 0
            val barbarians = if (json.has("barbarians_reputation")) json.get("barbarians_reputation").asInt else 0
            builder.append("§5")
            if (faction == "mages") builder.append("§l")
            builder.append(" Mage§r§f: ").append(NUMBER_FORMAT.format(mages.toLong())).append("\n")
            builder.append("§c")
            if (faction == "barbarians") builder.append("§l")
            builder.append(" Barbs§r§f: ").append(NUMBER_FORMAT.format(barbarians.toLong()))
        } catch (_: Exception) {
        }
        return builder.toString()
    }

    fun catacombsXp(profile: JsonObject?, uuid: String): Double {
        profile ?: return 0.0
        return try {
            catacombsJson(profile, uuid).get("experience").asDouble
        } catch (_: Exception) {
            0.0
        }
    }

    fun catacombsLevelText(profile: JsonObject?, uuid: String): String? {
        profile ?: return null
        return XpTables.xpToCatacombsLevel(catacombsXp(profile, uuid)).toString()
    }

    fun catacombsLevel(profile: JsonObject?, uuid: String): SkillLevel? {
        profile ?: return null
        return try {
            SkillLevel(catacombsXp(profile, uuid))
        } catch (_: Exception) {
            SkillLevel()
        }
    }

    /** Archer, healer, mage, berserk, tank; an unreadable class is level 0. */
    fun dungeonClassLevels(profile: JsonObject?, uuid: String): Array<SkillLevel>? {
        profile ?: return null
        return arrayOf("archer", "healer", "mage", "berserk", "tank").map { name ->
            try {
                SkillLevel(
                    member(profile, uuid).getAsJsonObject("dungeons").getAsJsonObject("player_classes")
                        .getAsJsonObject(name).get("experience").asDouble,
                )
            } catch (_: Exception) {
                SkillLevel()
            }
        }.toTypedArray()
    }

    /** Floors 1-7: completions if [completed], otherwise times played. */
    fun floorCompletions(profile: JsonObject?, uuid: String, completed: Boolean): IntArray? =
        floorCounts(profile, uuid, "catacombs", completed)

    fun masterFloorCompletions(profile: JsonObject?, uuid: String, completed: Boolean): IntArray? =
        floorCounts(profile, uuid, "master_catacombs", completed)

    private fun floorCounts(profile: JsonObject?, uuid: String, type: String, completed: Boolean): IntArray? {
        profile ?: return null
        val counts = IntArray(7)
        try {
            val json = member(profile, uuid).getAsJsonObject("dungeons").getAsJsonObject("dungeon_types").getAsJsonObject(type)
            for (floor in 1..7) {
                try {
                    counts[floor - 1] = json.getAsJsonObject(if (completed) "tier_completions" else "times_played").get(floor.toString()).asInt
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return counts
    }

    /** One "Name : level" line per essence perk. */
    fun essencePerksText(profile: JsonObject, uuid: String): StringBuilder {
        val builder = StringBuilder()
        try {
            val perks = member(profile, uuid).getAsJsonObject("perks")
            for ((key, value) in perks.entrySet()) {
                builder.append("§3").append(Utils.capitalizeWords(key.replace("_", " "))).append(" §f: ")
                    .append("§a").append(value.asInt).append("\n")
            }
            if (perks.entrySet().isNotEmpty()) builder.setLength(builder.length - 1)
        } catch (_: Exception) {
        }
        return builder
    }

    /** Fastest time per floor; [rank] 1 is S, 2 is S+, anything else any score. */
    fun fastestFloorTimes(profile: JsonObject?, uuid: String, rank: Int, master: Boolean): Array<String>? {
        profile ?: return null
        val times = Array(7) { "??:??.???" }
        val key = when (rank) {
            1 -> "fastest_time_s"
            2 -> "fastest_time_s_plus"
            else -> "fastest_time"
        }
        try {
            val json = member(profile, uuid).getAsJsonObject("dungeons").getAsJsonObject("dungeon_types")
                .getAsJsonObject(if (master) "master_catacombs" else "catacombs")
            for (floor in 1..7) {
                try {
                    times[floor - 1] = Utils.formatDuration(json.getAsJsonObject(key).get(floor.toString()).asInt)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return times
    }

    /** Revenant, tarantula, sven, enderman, blaze, vampire. A missing member throws, as in OpenExtras. */
    fun slayers(profile: JsonObject?, uuid: String): Array<SlayerLevel>? {
        profile ?: return null
        val bosses = member(profile, uuid).getAsJsonObject("slayer_bosses")
        return arrayOf(
            SlayerLevel(SlayerType.REVENANT, bosses.getAsJsonObject("zombie")),
            SlayerLevel(SlayerType.TARANTULA, bosses.getAsJsonObject("spider")),
            SlayerLevel(SlayerType.SVEN, bosses.getAsJsonObject("wolf")),
            SlayerLevel(SlayerType.ENDERMAN, bosses.getAsJsonObject("enderman")),
            SlayerLevel(SlayerType.BLAZE, bosses.getAsJsonObject("blaze")),
            SlayerLevel(SlayerType.VAMPIRE, bosses.getAsJsonObject("vampire")),
        )
    }

    /**
     * Farming, mining, combat, foraging, fishing, enchanting, alchemy, taming, carpentry. Without
     * skill XP in the profile (skills API off) the levels come from the player's achievements
     * (whole levels only). On any failure the first entry is null.
     */
    fun skills(profile: JsonObject?, uuid: String): Array<SkillLevel?> {
        val levels = arrayOfNulls<SkillLevel>(9)
        try {
            val member = member(profile!!, uuid)
            if (member.has("experience_skill_farming")) {
                var farmingCap = 0
                if (member.has("jacob2") && member.get("jacob2").asJsonObject.has("perks")) {
                    val perks = member.getAsJsonObject("jacob2").getAsJsonObject("perks")
                    if (perks.has("farming_level_cap")) farmingCap = perks.get("farming_level_cap").asInt
                }
                levels[0] = SkillLevel(SkillType.FARMING, member.get("experience_skill_farming"), farmingCap)
                levels[1] = SkillLevel(SkillType.MINING, member.get("experience_skill_mining"), false)
                levels[2] = SkillLevel(SkillType.COMBAT, member.get("experience_skill_combat"), false)
                levels[3] = SkillLevel(SkillType.FORAGING, member.get("experience_skill_foraging"), false)
                levels[4] = SkillLevel(SkillType.FISHING, member.get("experience_skill_fishing"), false)
                levels[5] = SkillLevel(SkillType.ENCHANTING, member.get("experience_skill_enchanting"), false)
                levels[6] = SkillLevel(SkillType.ALCHEMY, member.get("experience_skill_alchemy"), false)
                levels[7] = SkillLevel(SkillType.TAMING, member.get("experience_skill_taming"), false)
                levels[8] = SkillLevel(SkillType.CARPENTRY, member.get("experience_skill_carpentry"), false)
                return levels
            }
            val line = HypixelApi.hypixelGet(HypixelApi.playerUrl(uuid))?.lineSequence()?.first()
            if (line != null) {
                val json = JsonParser.parseString(line).asJsonObject
                if (json.has("success") && json.get("success").asBoolean && json.has("player") &&
                    json.get("player").asJsonObject.has("achievements")
                ) {
                    val achievements = json.getAsJsonObject("player").getAsJsonObject("achievements")
                    levels[0] = SkillLevel(SkillType.FARMING, achievements.get("skyblock_harvester"), true)
                    levels[1] = SkillLevel(SkillType.MINING, achievements.get("skyblock_excavator"), true)
                    levels[2] = SkillLevel(SkillType.COMBAT, achievements.get("skyblock_combat"), true)
                    levels[3] = SkillLevel(SkillType.FORAGING, achievements.get("skyblock_gatherer"), true)
                    levels[4] = SkillLevel(SkillType.FISHING, achievements.get("skyblock_angler"), true)
                    levels[5] = SkillLevel(SkillType.ENCHANTING, achievements.get("skyblock_augmentation"), true)
                    levels[6] = SkillLevel(SkillType.ALCHEMY, achievements.get("skyblock_concoctor"), true)
                    levels[7] = SkillLevel(SkillType.TAMING, achievements.get("skyblock_domesticator"), true)
                    levels[8] = SkillLevel(SkillType.CARPENTRY, null, false)
                }
            }
            return levels
        } catch (_: Exception) {
            levels[0] = null
            return levels
        }
    }

    /**
     * The slayer and coin summary rows (18 slots, only 10-17 used): 10 total slayer XP, 11-13
     * zombie/spider/wolf XP, 14 empty, 15 purse, 16 bank, 17 enderman XP.
     */
    fun slayerAndCoinSummary(profile: JsonObject?, uuid: String): Array<String?>? {
        profile ?: return null
        val texts = arrayOfNulls<String>(18)
        var total = 0
        try {
            val bosses = member(profile, uuid).getAsJsonObject("slayer_bosses")
            fun xp(index: Int, boss: String) {
                texts[index] = try {
                    bosses.getAsJsonObject(boss).get("xp").asString
                } catch (_: Exception) {
                    "0"
                }
            }
            xp(11, "zombie")
            xp(12, "spider")
            xp(13, "wolf")
            xp(17, "enderman")
            for (i in intArrayOf(11, 12, 13, 17)) {
                total += texts[i]!!.toInt()
                texts[i] = try {
                    NUMBER_FORMAT.format(texts[i]!!.toInt().toLong())
                } catch (_: NumberFormatException) {
                    "0"
                }
            }
        } catch (_: Exception) {
            texts[11] = "-1"
        }
        texts[10] = NUMBER_FORMAT.format(total.toLong())
        texts[14] = ""
        texts[15] = try {
            NUMBER_FORMAT.format(member(profile, uuid).get("coin_purse").asDouble)
        } catch (_: Exception) {
            "0"
        }
        texts[16] = try {
            NUMBER_FORMAT.format(profile.getAsJsonObject("banking").get("balance").asDouble)
        } catch (_: Exception) {
            "Banking Api Off"
        }
        return texts
    }

    /** SkyBlock level XP (100 per level). A missing member throws, as in OpenExtras. */
    fun skyblockLevelXp(profile: JsonObject, uuid: String): Int {
        val member = member(profile, uuid)
        if (!member.has("leveling")) return 0
        val leveling = member.getAsJsonObject("leveling")
        return if (leveling.has("experience")) leveling.get("experience").asInt else 0
    }

    /** Kills per bestiary mob (tiers of the same mob added up), from a migrated bestiary. */
    private fun bestiaryKills(bestiary: JsonObject): Map<BestiaryMob, Int> {
        val kills = HashMap<BestiaryMob, Int>()
        for ((key, value) in bestiary.getAsJsonObject("kills").entrySet()) {
            val matcher = BestiaryUtils.BESTIARY_LINE_PATTERN.matcher(key)
            if (!matcher.find()) continue
            val mob = BestiaryMob.fromApiId(matcher.group("family"), matcher.group("level").toInt()) ?: continue
            kills[mob] = value.asInt + kills.getOrDefault(mob, 0)
        }
        return kills
    }

    /**
     * Fills the tracked bestiary families from the profile and stores the total bestiary level in
     * [BestiaryUtils.lastProfile] ("0" for an unmigrated bestiary).
     */
    fun updateBestiary(profile: JsonObject?, uuid: String, trackerEnabled: Boolean) {
        if (!trackerEnabled || profile == null) return
        var total = 0
        val bestiary = member(profile, uuid).getAsJsonObject("bestiary")
        if (bestiary.has("migration") && bestiary.get("migration").asBoolean) {
            for ((mob, kills) in bestiaryKills(bestiary)) {
                val progress = BestiaryUtils.fromKills(mob, kills)
                total += progress.level
                BestiaryUtils.PROGRESS_BY_MOB[mob.apiId]?.copyFrom(progress)
            }
        }
        BestiaryUtils.lastProfile = total.toString()
    }

    /** Every bestiary mob's progress, sorted, with its name. Empty for an unmigrated bestiary. */
    fun bestiaryLevels(profile: JsonObject?, uuid: String): Map<BestiaryProgress, String> {
        val levels = TreeMap<BestiaryProgress, String>()
        profile ?: return levels
        val bestiary = member(profile, uuid).getAsJsonObject("bestiary")
        if (!bestiary.has("migration") || !bestiary.get("migration").asBoolean) return levels
        for ((mob, kills) in bestiaryKills(bestiary)) {
            levels[BestiaryUtils.fromKills(mob, kills)] = Utils.capitalizeWords(mob.displayName)
        }
        return levels
    }

    /**
     * The pet milestone lines (ores mined, sea creatures killed). For the player's own profile the
     * counts are also kept in [CachedData].
     */
    fun petMilestones(profile: JsonObject?, uuid: String): List<String>? {
        return try {
            profile ?: return null
            val stats = member(profile, uuid).getAsJsonObject("stats")
            val ores = try {
                stats.get("pet_milestone_ores_mined").asInt
            } catch (_: Exception) {
                0
            }
            val seaCreatures = try {
                stats.get("pet_milestone_sea_creatures_killed").asInt
            } catch (_: Exception) {
                0
            }
            val lines = arrayListOf(
                "Ores Mined: " + NUMBER_FORMAT.format(ores.toDouble()),
                "Sea Creatures Killed: " + NUMBER_FORMAT.format(seaCreatures.toDouble()),
            )
            if (uuid == HypixelApi.playerUuid) {
                CachedData.oresMined = ores
                CachedData.seaCreaturesKilled = seaCreatures
            }
            lines
        } catch (_: Exception) {
            null
        }
    }

    /** The player's `mining_core` (Heart of the Mountain), or null. */
    fun miningCore(profile: JsonObject?, uuid: String): JsonObject? {
        profile ?: return null
        return try {
            member(profile, uuid).getAsJsonObject("mining_core")
        } catch (_: Exception) {
            null
        }
    }

    /** Heart of the Mountain perk levels by display name ("Mining Speed"; Peak of the Mountain for `special_0`). */
    fun hotmNodes(miningCore: JsonObject): Map<String, Int> {
        val nodes = HashMap<String, Int>()
        val json = miningCore.getAsJsonObject("nodes")
        try {
            for ((key, value) in json.entrySet()) {
                val name = if (key == "special_0") "Peak of the Mountain" else key
                nodes[Utils.capitalizeWords(name.replace("_", " "))] = value.asInt
            }
        } catch (_: Exception) {
        }
        return nodes
    }

    /** "§6Level §d3§6 - [§a1,200§6/§a25,000§6]", or "...§6 - §6Maxed!" at level 7. */
    fun hotmLevelText(miningCore: JsonObject): String {
        var experience = miningCore.get("experience").asInt
        var level = 0
        while (experience >= 0 && level != 7 && experience - XpTables.HOTM[level] >= 0) {
            experience -= XpTables.HOTM[level]
            level++
        }
        val progress = if (level == 7) {
            "§6Maxed!"
        } else {
            "[§a" + NUMBER_FORMAT.format(experience.toLong()) + "§6/§a" + NUMBER_FORMAT.format(XpTables.HOTM[level].toLong()) + "§6]"
        }
        return "§6Level §d$level§6 - $progress"
    }

    private val RARITY_SCORES = mapOf("Mythic" to 6, "Legendary" to 5, "Epic" to 4, "Rare" to 3, "Uncommon" to 2, "Common" to 1)

    /**
     * One line per pet ("Legendary Bee (100)", the active one marked with its XP, the held item
     * after a "*"), then the pet score with its Magic Find bonus and the unique pet count; sorted
     * by rarity, then level. Null without a profile.
     */
    fun petSummary(profile: JsonObject?, uuid: String): ArrayList<String>? {
        val summary = ArrayList<String>()
        val bestByType = HashMap<String, Int>()
        profile ?: return null
        try {
            val table = XpTables.PET
            for (element in member(profile, uuid).getAsJsonArray("pets")) {
                val pet = element.asJsonObject
                val type = Utils.capitalizeWords(pet.get("type").asString.replace("_", " ").lowercase())
                val active = pet.get("active").asBoolean
                var tier = Utils.capitalizeWords(pet.get("tier").asString.lowercase())
                val heldItem = pet.get("heldItem")
                if (!heldItem.isJsonNull) {
                    if (heldItem.asString == "PET_ITEM_TIER_BOOST") {
                        tier = when {
                            tier.equals("COMMON", ignoreCase = true) -> "UNCOMMON"
                            tier.equals("UNCOMMON", ignoreCase = true) -> "RARE"
                            tier.equals("RARE", ignoreCase = true) -> "EPIC"
                            tier.equals("EPIC", ignoreCase = true) -> "LEGENDARY"
                            else -> tier
                        }
                    }
                    tier = Utils.capitalizeWords(tier.lowercase())
                }
                bestByType.merge(type, RARITY_SCORES.getValue(tier), ::maxOf)
                val exp = pet.get("exp").asDouble
                val offset = PetData.rarityOffset(tier)
                val maxLevel = if (pet.get("type").asString == "GOLDEN_DRAGON") 200 else 100
                val level = minOf(PetData.levelFor(exp, offset, maxLevel), maxLevel)
                var line = "$tier $type ($level)"
                if (active) {
                    line = if (level < maxLevel) {
                        ">>> " + line + " - Active " +
                            NUMBER_FORMAT.format((exp.toInt() - table[level + offset - 1] + table[offset]).toLong()) + "/" +
                            NUMBER_FORMAT.format((table[level + offset] - table[level + offset - 1]).toLong()) + " <<<"
                    } else {
                        ">>> $line - Active MAX LEVEL <<<"
                    }
                }
                if (!heldItem.isJsonNull) {
                    var itemName = Utils.capitalizeWords(heldItem.asString.replace("_", " ").lowercase())
                    itemName = when {
                        itemName.contains("Epic") -> "§5$itemName"
                        itemName.contains("Rare") -> "§9$itemName"
                        itemName.contains("Uncommon") -> "§a$itemName"
                        itemName.contains("Common") -> "§f$itemName"
                        else -> itemName
                    }
                    line += "*$itemName"
                }
                summary.add(line)
            }
            val petScore = bestByType.values.sum()
            val magicFind = when {
                petScore >= 175 -> 7
                petScore >= 130 -> 6
                petScore >= 100 -> 5
                petScore >= 75 -> 4
                petScore >= 50 -> 3
                petScore >= 25 -> 2
                petScore >= 10 -> 1
                else -> 0
            }
            summary.add("§7Pet Score: §f$petScore §b(+$magicFind MF)")
            // OpenExtras counted the pets in its server's pet data; without that data the line is left out.
            val petCount = NeuPetRepo.petCount ?: return sortByRarity(summary)
            summary.add("§7Unique Pets: §f" + bestByType.size + " / " + petCount)
        } catch (_: Exception) {
        }
        return sortByRarity(summary)
    }

    /** Mythic to common lines (each by level, highest first), then the rest in order. */
    private fun sortByRarity(lines: List<String>): ArrayList<String> {
        val buckets = List(7) { ArrayList<String>() }
        for (line in lines) {
            val lower = line.lowercase()
            val bucket = when {
                lower.contains("mythic") -> 0
                lower.contains("legendary") -> 1
                lower.contains("epic") -> 2
                lower.contains("rare") -> 3
                lower.contains("uncommon") -> 4
                lower.contains("common") -> 5
                else -> 6
            }
            buckets[bucket].add(line)
        }
        val sorted = ArrayList<String>()
        for (i in 0 until 6) sorted.addAll(sortByLevel(buckets[i]))
        sorted.addAll(buckets[6])
        return sorted
    }

    /** Selection sort on the number in the first brackets, highest first (ties keep OpenExtras's order). */
    private fun sortByLevel(lines: List<String>): List<String> {
        val texts = lines.toTypedArray()
        fun level(text: String) = text.substring(text.indexOf("(") + 1, text.indexOf(")")).toInt()
        for (i in 0 until texts.size - 1) {
            var best = i
            for (j in i + 1 until texts.size) {
                if (level(texts[j]) > level(texts[best])) best = j
            }
            val swap = texts[best]
            texts[best] = texts[i]
            texts[i] = swap
        }
        return texts.toList()
    }
}
