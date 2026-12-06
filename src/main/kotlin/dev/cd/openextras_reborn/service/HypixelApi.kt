package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.SkillLevel
import dev.cd.openextras_reborn.common.data.SlayerLevel
import dev.cd.openextras_reborn.common.data.SlayerType
import dev.cd.openextras_reborn.common.data.WeightBreakdown
import dev.cd.openextras_reborn.common.data.XpTables
import dev.cd.openextras_reborn.common.exceptions.HttpResponseCodeException
import dev.cd.openextras_reborn.common.exceptions.InvalidPlayerNameException
import dev.cd.openextras_reborn.common.exceptions.InvalidProfileNameException
import dev.cd.openextras_reborn.common.util.SkyblockItem
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonIsleFeatures
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.text.NumberFormat
import java.util.Locale
import net.minecraft.client.Minecraft

/**
 * Requests to the Hypixel API (`api.hypixel.net/v2`) and to playerdb.co (names and UUIDs).
 * Hypixel requests carry the developer key once one has been validated; without it most of them
 * are refused, and the callers fall back as OpenExtras did (null, "0", -1...).
 *
 * Every request blocks: callers run them off the client thread, as OpenExtras did.
 *
 * Ported from OpenExtras service.HypixelApi (requests); the profile parsing is in [ProfileStats],
 * the lobby rankings in [LobbyRanking].
 */
object HypixelApi {
    private const val API_BASE = "https://api.hypixel.net/v2/"
    private const val PLAYERDB_URL = "https://playerdb.co/api/player/minecraft/"

    val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)

    private val client: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()

    private fun profilesUrl(uuid: String?) = API_BASE + "skyblock/profiles?uuid=" + uuid

    fun playerUrl(uuid: String) = API_BASE + "player?uuid=" + uuid

    fun guildUrl(uuid: String) = API_BASE + "guild?player=" + uuid

    /** A blocking GET. */
    fun get(url: String, headers: Map<String, String> = emptyMap()): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create(url)).GET()
        headers.forEach(request::header)
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    /** The reply's text, or null if it is empty. Throws [HttpResponseCodeException] outside 200-299. */
    fun hypixelGet(url: String): String? {
        val key = PersistentValues.apiKey
        val headers = if (PersistentValues.keysLoaded && key != null) mapOf("API-Key" to key) else emptyMap()
        val response = get(url, headers)
        if (response.statusCode() !in 200..299) throw HttpResponseCodeException(response.statusCode())
        return response.body().ifEmpty { null }
    }

    /** OpenExtras read only the first line of each reply. */
    private fun hypixelFirstLine(url: String): String? = hypixelGet(url)?.lineSequence()?.first()

    private fun playerDbGet(name: String): HttpResponse<String> = get(PLAYERDB_URL + name, mapOf("User-Agent" to Minecraft.getInstance().user.name))

    /** The player's selected SkyBlock profile, or null. Dashes in [uuid] are removed for the request. */
    fun fetchSelectedProfile(uuid: String?): JsonObject? = selectActiveProfile(fetchProfiles(uuid?.replace("-", "")))

    /** Every SkyBlock profile of the player, or null if the request or the reply fails. */
    fun fetchProfiles(uuid: String?): List<JsonObject>? {
        val profiles = ArrayList<JsonObject>()
        try {
            if (uuid == null) return null
            val line = hypixelFirstLine(profilesUrl(uuid)) ?: return profiles
            val json = JsonParser.parseString(line).asJsonObject
            if (!json.get("success").asBoolean || json.get("profiles").isJsonNull) return null
            try {
                json.getAsJsonArray("profiles").forEach { profiles.add(it.asJsonObject) }
            } catch (_: Exception) {
                return null
            }
        } catch (_: Exception) {
            return null
        }
        return profiles
    }

    /** The profile named [profileName] (any case); anything wrong is an [InvalidProfileNameException]. */
    fun fetchProfileByName(uuid: String?, profileName: String): JsonObject {
        val byName = HashMap<String, JsonObject>()
        try {
            if (uuid == null) throw InvalidProfileNameException()
            val id = uuid.replace("-", "")
            val line = hypixelFirstLine(profilesUrl(id))
            if (line != null) {
                val json = JsonParser.parseString(line).asJsonObject
                if (!json.get("success").asBoolean) throw InvalidProfileNameException()
                for (profile in json.getAsJsonArray("profiles")) {
                    byName[profile.asJsonObject.get("cute_name").asString.lowercase()] = profile.asJsonObject
                }
            }
        } catch (_: Exception) {
            throw InvalidProfileNameException()
        }
        return byName[profileName.lowercase()] ?: throw InvalidProfileNameException()
    }

    fun selectActiveProfile(profiles: List<JsonObject>?): JsonObject? {
        profiles ?: return null
        for (profile in profiles) {
            try {
                if (profile.get("selected").asBoolean) return profile
            } catch (_: Exception) {
            }
        }
        return null
    }

    /** Skill, slayer and dungeon weight; OpenExtras's own server computed it, so it is always empty now. */
    @Suppress("UNUSED_PARAMETER")
    fun calculateWeight(profile: JsonObject?, uuid: String, skills: Array<SkillLevel?>, slayers: Array<SlayerLevel>?, catacombsXp: Double) =
        WeightBreakdown()

    fun fetchCatacombsXp(uuid: String): Double {
        val profile = fetchSelectedProfile(uuid) ?: return 0.0
        return try {
            ProfileStats.catacombsJson(profile, uuid).get("experience").asDouble
        } catch (_: Exception) {
            0.0
        }
    }

    /** The Catacombs level as text ("23.415"), "0.0" without data, null without a profile. */
    fun fetchCatacombsLevelText(uuid: String): String? {
        val profile = fetchSelectedProfile(uuid) ?: return null
        var level = 0.0
        try {
            level = XpTables.xpToCatacombsLevel(ProfileStats.catacombsJson(profile, uuid).get("experience").asDouble)
        } catch (_: Exception) {
        }
        return level.toString()
    }

    /** The Treasure Hunter achievement count (formatted), "0" on any failure. */
    fun fetchSecretsFound(uuid: String): String {
        try {
            val line = hypixelFirstLine(playerUrl(uuid.replace("-", ""))) ?: return "0"
            val json = JsonParser.parseString(line).asJsonObject
            if (json.get("success").asBoolean) {
                return NUMBER_FORMAT.format(
                    json.getAsJsonObject("player").getAsJsonObject("achievements").get("skyblock_treasure_hunter").asInt.toLong(),
                )
            }
        } catch (_: Exception) {
            return "0"
        }
        return "0"
    }

    /**
     * One slayer (0 revenant, 1 tarantula, 2 sven, anything else enderman) of the player's selected
     * profile. OpenExtras hands the whole `slayer_bosses` object, not the boss's own, to the level.
     */
    fun fetchSlayer(uuid: String, slayer: Int): SlayerLevel? {
        val profile = fetchSelectedProfile(uuid) ?: return null
        val bosses = profile.getAsJsonObject("members").getAsJsonObject(uuid).getAsJsonObject("slayer_bosses")
        val type = when (slayer) {
            0 -> SlayerType.REVENANT
            1 -> SlayerType.TARANTULA
            2 -> SlayerType.SVEN
            else -> SlayerType.ENDERMAN
        }
        return SlayerLevel(type, bosses)
    }

    /**
     * A skill achievement of the player (0 minion lover, 1-8 farming to taming): -1 if the request
     * was not successful, -2 without achievements, 0 if missing. A refused request or an unreadable
     * reply throws, as in OpenExtras.
     */
    fun fetchSkillAchievement(uuid: String, skill: Int): Int {
        val result = 0
        try {
            val line = hypixelFirstLine(playerUrl(uuid.replace("-", "")))
            var achievements: JsonObject? = null
            if (line != null) {
                val json = JsonParser.parseString(line).asJsonObject
                try {
                    if (!json.get("success").asBoolean) return -1
                    achievements = try {
                        json.getAsJsonObject("player").getAsJsonObject("achievements")
                    } catch (_: Exception) {
                        return -2
                    }
                } catch (_: Exception) {
                }
            }
            val key = when (skill) {
                0 -> "skyblock_minion_lover"
                1 -> "skyblock_harvester"
                2 -> "skyblock_excavator"
                3 -> "skyblock_combat"
                4 -> "skyblock_gatherer"
                5 -> "skyblock_angler"
                6 -> "skyblock_augmentation"
                7 -> "skyblock_concoctor"
                8 -> "skyblock_domesticator"
                else -> null
            }
            return try {
                achievements!!.get(key).asInt
            } catch (_: Exception) {
                result
            }
        } catch (_: IOException) {
            return result
        } catch (_: NumberFormatException) {
            return 0
        }
    }

    /**
     * The coins of the player's unclaimed auctions (highest bids). The API sends `auctions` as an
     * array, which OpenExtras read as an object, so this stays 0.
     */
    fun fetchAuctionStats(name: String): Int {
        var total = 0
        try {
            val line = hypixelFirstLine(API_BASE + "skyblock/auction?player=" + name) ?: return total
            val json = JsonParser.parseString(line).asJsonObject
            try {
                if (json.get("success").asBoolean) {
                    val auctions = json.getAsJsonObject("auctions")
                    for ((key, _) in auctions.entrySet()) {
                        val auction = auctions.get(key).asJsonObject
                        if (!auction.get("claimed").asBoolean) total += auction.get("highest_bid_amount").asInt
                    }
                }
            } catch (_: Exception) {
            }
        } catch (_: IOException) {
        } catch (_: NumberFormatException) {
            return 0
        }
        return total
    }

    /** The undashed UUID of [name]. Throws [InvalidPlayerNameException], or a RuntimeException on other errors. */
    fun fetchUuid(name: String): String {
        try {
            val response = playerDbGet(name)
            if (response.statusCode() != 200) throw InvalidPlayerNameException()
            val body = response.body().lines().joinToString("")
            if (body.isEmpty()) throw InvalidPlayerNameException()
            return JsonParser.parseString(body).asJsonObject
                .getAsJsonObject("data").getAsJsonObject("player").get("raw_id").asString
        } catch (_: InvalidPlayerNameException) {
            throw InvalidPlayerNameException()
        } catch (_: Exception) {
            throw RuntimeException("An exception occurred.")
        }
    }

    /**
     * The name of the player with [uuid], or "" on any failure. OpenExtras removed spaces, not
     * dashes, from a dashed UUID.
     */
    fun fetchUsername(uuid: String): String {
        val id = if (uuid.contains("-")) uuid.replace(" ", "") else uuid
        return try {
            val response = playerDbGet(id)
            if (response.statusCode() !in 200..299) throw HttpResponseCodeException(response.statusCode())
            val body = response.body().lines().joinToString("") { it.trim() }
            JsonParser.parseString(body).asJsonObject
                .getAsJsonObject("data").getAsJsonObject("player").get("username").asString
        } catch (_: Exception) {
            ""
        }
    }

    /** The undashed UUID of the logged-in account. */
    val playerUuid: String
        get() = Minecraft.getInstance().user.profileId.toString().replace("-", "")

    /** The reply's lines, trimmed and joined; "" if the request fails. Throws [HttpResponseCodeException] outside 200-299. */
    fun fetchText(url: String): String = try {
        hypixelGet(url)?.lines()?.joinToString("") { it.trim() } ?: ""
    } catch (_: IOException) {
        ""
    }

    /** Formatted ranks ("§b[MVP§c+§b] Name") by undashed UUID, with the time they were fetched. */
    private val rankCache = HashMap<String, Pair<String, Long>>()

    /**
     * The player's rank and name as Hypixel shows them, cached for 15 minutes; "" if the lookup
     * fails (also cached). A player without any rank is "§7Name", which is not cached.
     */
    fun fetchFormattedRank(uuid: String): String {
        val id = uuid.replace("-", "")
        rankCache[id]?.let { (rank, time) -> if (System.currentTimeMillis() - time < 900000L) return rank }
        var formattedRank = ""
        try {
            val line = hypixelFirstLine(playerUrl(id))
            if (line != null) {
                val json = JsonParser.parseString(line).asJsonObject
                try {
                    if (json.get("success").asBoolean) {
                        val player = json.getAsJsonObject("player")
                        val displayName = player.get("displayname").asString
                        val rank = try {
                            when (val staffRank = player.get("rank").asString) {
                                "GAME_MASTER" -> "§2[GM]"
                                "MODERATOR" -> "§2[MOD]"
                                "HELPER" -> "§9[HELPER]"
                                "ADMIN" -> "§c[ADMIN]"
                                "YOUTUBER" -> "§c[§fYOUTUBE§c]"
                                "NORMAL" -> throw IllegalStateException()
                                else -> staffRank
                            }
                        } catch (_: Exception) {
                            val packageRank = try {
                                player.get("newPackageRank").asString
                            } catch (_: Exception) {
                                try {
                                    player.get("packageRank").asString
                                } catch (_: Exception) {
                                    return "§7$displayName"
                                }
                            }
                            packageRankText(player, packageRank)
                        }
                        formattedRank = "$rank $displayName"
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        rankCache[id] = formattedRank to System.currentTimeMillis()
        return formattedRank
    }

    /**
     * The prefix of a bought rank. MVP++ is gold unless its rank colour is set to something else;
     * an MVP+ the API sends no monthly rank for shows a gold plus whatever its plus colour.
     */
    private fun packageRankText(player: JsonObject, packageRank: String): String {
        fun plusColor() = colorNameToCode(player.get("rankPlusColor").asString)
        return when (packageRank) {
            "VIP" -> "§a[VIP]"
            "MVP" -> "§b[MVP]"
            "VIP_PLUS" -> "§a[VIP§6+§a]"
            "MVP_PLUS" -> try {
                if (player.get("monthlyPackageRank").asString.equals("superstar", ignoreCase = true)) {
                    try {
                        if (player.get("monthlyRankColor").asString == "GOLD") "§6[MVP${plusColor()}++§6]" else "§b[MVP${plusColor()}++§b]"
                    } catch (_: Exception) {
                        "§6[MVP${plusColor()}++§6]"
                    }
                } else {
                    try {
                        "§b[MVP${plusColor()}+§b]"
                    } catch (_: Exception) {
                        "§b[MVP§6+§b]"
                    }
                }
            } catch (_: Exception) {
                "§b[MVP§6+§b]"
            }
            else -> "§8"
        }
    }

    /** The colour code of a Hypixel colour name; gold, grey and dark blue are not known and show red. */
    private fun colorNameToCode(name: String): String = "§" + when (name) {
        "DARK_GREEN" -> "2"
        "LIGHT_PURPLE" -> "d"
        "WHITE" -> "f"
        "YELLOW" -> "e"
        "BLUE" -> "9"
        "DARK_PURPLE" -> "5"
        "DARK_RED" -> "4"
        "GREEN" -> "a"
        "RED" -> "c"
        "BLACK" -> "0"
        "DARK_AQUA" -> "3"
        "AQUA" -> "b"
        else -> "c"
    }

    /** The guild of the player with [uuid], or null. */
    fun fetchGuild(uuid: String): JsonObject? {
        try {
            val line = hypixelFirstLine(guildUrl(uuid.replace("-", ""))) ?: return null
            val guild = JsonParser.parseString(line).asJsonObject
            try {
                if (guild.get("success").asBoolean) return guild
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
        return null
    }

    /** Whether Minecraft's texture server has the skin texture [texture] (a hash). */
    fun isUrlReachable(texture: String): Boolean = try {
        get("http://textures.minecraft.net/texture/$texture").statusCode() == 200
    } catch (_: Exception) {
        false
    }

    /** Sets the Hypixel Language setting from the player's language on Hypixel, and saves. */
    fun fetchUserLanguage(uuid: String) {
        try {
            val json = JsonParser.parseString(hypixelGet(playerUrl(uuid))?.lines()?.joinToString("") { it.trim() } ?: "").asJsonObject
            if (!json.get("success").asBoolean) return
            OerConfig.hypixelLanguage = when (json.getAsJsonObject("player").get("userLanguage").asString) {
                "PIRATE" -> 1
                "GERMAN" -> 2
                "SPANISH" -> 3
                "FRENCH" -> 4
                else -> 0
            }
            ConfigManager.save()
        } catch (_: Exception) {
        }
    }

    /**
     * The Matriarch's pearls on the player's selected profile: with all 3 collected, the time of
     * the last attempt; otherwise how many were collected.
     */
    fun updateMatriarchPearls(uuid: String) {
        val profile = fetchSelectedProfile(uuid) ?: return
        try {
            val matriarch = profile.getAsJsonObject("members").getAsJsonObject(uuid)
                .getAsJsonObject("nether_island_player_data").getAsJsonObject("matriarch")
            val pearlsCollected = matriarch.get("pearls_collected").asInt
            if (pearlsCollected == 3) {
                OerConfig.lastMatriarch = matriarch.get("last_attempt").asLong
                return
            }
            CrimsonIsleFeatures.matriarchAttempts = pearlsCollected
        } catch (_: Exception) {
        }
    }

    /** Reloads Hypixel's SkyBlock item list when it has changed since the last load. */
    fun fetchItemsResource() {
        try {
            val json = JsonParser.parseString(fetchText("https://api.hypixel.net/resources/skyblock/items")).asJsonObject
            if (!json.get("success").asBoolean) return
            val lastUpdated = json.get("lastUpdated").asLong
            if (SkyblockItem.lastFetchTime == lastUpdated) return
            SkyblockItem.lastFetchTime = lastUpdated
            json.get("items").asJsonArray.forEach { SkyblockItem(it.asJsonObject) }
        } catch (_: Exception) {
        }
    }

    // TODO(port): the key checks below ask the old v1 player endpoint, as OpenExtras did; check it still answers.
    private const val KEY_CHECK_URL = "https://api.hypixel.net/player?uuid="

    /** On start: with Use Developer Key on, sends Hypixel requests with [apiKey] once it is accepted. */
    fun validateDeveloperKey(apiKey: String?) {
        if (!OerConfig.useDeveloperKey || apiKey.isNullOrEmpty()) return
        try {
            val code = get(KEY_CHECK_URL + playerUuid, mapOf("API-Key" to apiKey)).statusCode()
            PersistentValues.apiKey = apiKey
            if (code != 200) return
            PersistentValues.keysLoaded = true
            ChatUtils.sendInfo("Developer Key Validated. API Requests will be routed to Hypixel's API.")
        } catch (_: Exception) {
        }
    }

    /** The key command: checks [apiKey] and saves it if Hypixel accepts it. */
    fun setDeveloperApiKey(apiKey: String) {
        if (!OerConfig.useDeveloperKey) {
            ChatUtils.sendError(
                "OpenExtras Reborn no longer requires a HYPIXEL API key. If you are a developer and want to utilize your own " +
                    "application key, please toggle the setting §a'Use Developer Key' §cin settings.",
            )
            return
        }
        try {
            val code = get(KEY_CHECK_URL + playerUuid, mapOf("API-Key" to apiKey)).statusCode()
            if (code == 200) {
                PersistentValues.apiKey = apiKey
                PersistentValues.keysLoaded = true
                ChatUtils.sendInfo("The Hypixel API Developer key has been saved!")
                ChatUtils.sendInfo("API Requests will be routed to Hypixel's Own API.")
                ConfigManager.save()
                return
            }
            ChatUtils.sendError(
                "If you are an application developer, please contact OE support for help. Otherwise, OpenExtras Reborn " +
                    "will work fine even without a key.",
            )
        } catch (_: Exception) {
        }
    }

}
