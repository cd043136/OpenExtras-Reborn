package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.OpenExtrasReborn
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Pet data that OpenExtras got from its own server: each pet's skill and its head texture. Here it
 * comes from the public NotEnoughUpdates-REPO (MIT): `constants/pets.json` (`pet_types`) and one
 * item file per pet and rarity (`items/<PET>;<rarity>.json`) for the head. Both are kept in
 * `config/openextras-reborn/neu/`; the skills are refreshed once per start, the heads fetched once
 * when first asked for. Until then pets fall back as OpenExtras did without the data (skill "all",
 * the default head).
 */
object NeuPetRepo {
    private const val REPO_URL = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/"
    private val SKULL_VALUE = Regex("""Value:\\?"([A-Za-z0-9+/=]+)\\?"""")

    private val dir: Path
        get() = OpenExtrasReborn.dataDir.resolve("neu")
    private val petsFile: Path
        get() = dir.resolve("pets.json")
    private val headsFile: Path
        get() = dir.resolve("pet_heads.json")

    /** Skill by pet id ("BEE" → "farming"; "all" for pets that level from every skill). */
    @Volatile
    private var skills: Map<String, String> = emptyMap()

    /** Head texture id (the end of its textures.minecraft.net URL) by "PET;rarity". */
    private val heads = ConcurrentHashMap<String, String>()
    private val headsAsked: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Reads the saved data, then refreshes the pet skills in the background. */
    fun load() {
        try {
            if (Files.exists(petsFile)) skills = readSkills(JsonParser.parseString(Files.readString(petsFile)).asJsonObject)
            if (Files.exists(headsFile)) {
                JsonParser.parseString(Files.readString(headsFile)).asJsonObject.entrySet().forEach { (key, value) -> heads[key] = value.asString }
            }
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.warn("Could not read the saved pet data", e)
        }
        OpenExtrasReborn.runAsync {
            try {
                val response = HypixelApi.get(REPO_URL + "constants/pets.json")
                if (response.statusCode() != 200) return@runAsync
                skills = readSkills(JsonParser.parseString(response.body()).asJsonObject)
                Files.createDirectories(dir)
                Files.writeString(petsFile, response.body())
            } catch (e: Exception) {
                OpenExtrasReborn.LOGGER.warn("Could not fetch the pet data", e)
            }
        }
    }

    private fun readSkills(json: JsonObject): Map<String, String> =
        json.getAsJsonObject("pet_types").entrySet().associate { (id, skill) -> id to skill.asString.lowercase() }

    /** The skill [petId] levels from, or null if the pet isn't known (yet). */
    fun skill(petId: String): String? = skills[petId]

    /** How many pets there are, or null before the data is loaded. */
    val petCount: Int?
        get() = skills.size.takeIf { it > 0 }

    /**
     * The head texture id of [petId] at [tier] (any case), or null; a head not known yet is
     * fetched in the background for the next time.
     */
    fun head(petId: String, tier: String): String? {
        val rarity = when (tier.uppercase()) {
            "COMMON" -> 0
            "UNCOMMON" -> 1
            "RARE" -> 2
            "EPIC" -> 3
            "LEGENDARY" -> 4
            "MYTHIC" -> 5
            else -> return null
        }
        val key = "$petId;$rarity"
        heads[key]?.let { return it }
        if (skills.containsKey(petId) && headsAsked.add(key)) OpenExtrasReborn.runAsync { fetchHead(key) }
        return null
    }

    private fun fetchHead(key: String) {
        try {
            val response = HypixelApi.get(REPO_URL + "items/" + key.replace(";", "%3B") + ".json")
            if (response.statusCode() != 200) return
            val nbt = JsonParser.parseString(response.body()).asJsonObject.get("nbttag").asString
            val value = SKULL_VALUE.find(nbt)?.groupValues?.get(1) ?: return
            val textures = JsonParser.parseString(String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)).asJsonObject
            val url = textures.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").asString
            heads[key] = url.substringAfterLast('/')
            val json = JsonObject()
            heads.toSortedMap().forEach { (k, v) -> json.addProperty(k, v) }
            synchronized(this) {
                Files.createDirectories(dir)
                Files.writeString(headsFile, OpenExtrasReborn.GSON.toJson(json))
            }
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.warn("Could not fetch the head of pet {}", key, e)
        }
    }
}
