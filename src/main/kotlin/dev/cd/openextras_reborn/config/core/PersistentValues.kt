package dev.cd.openextras_reborn.config.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.KeyValueEntry

/**
 * Values the mod keeps between sessions besides the settings: the Hypixel developer key, the
 * taming level and Beastmaster Crest bonus (pet XP), Century Cake and Puzzler dates, the slayer
 * and dragon loot prices used for profit, and the Dwarven Mines waypoints. Saved by
 * [ConfigManager] under "values" and "prices".
 *
 * Ported from OpenExtras config.core.PersistentValues (with DefaultSlayerPrices).
 */
object PersistentValues {
    /** The Hypixel API developer key; sent only once [keysLoaded] (the key was checked). */
    var apiKey: String? = ""
    var keysLoaded = false

    var lastCenturyCake = -1L
    var lastPuzzler = -1L
    var firstUsed = true
    var mineWaypoints: MutableList<KeyValueEntry?> = ArrayList()
    var tamingLevel = 0
    var crestBonus = 0.0
    var tamingMultiplier = 1.0 + tamingLevel / 100.0

    var bane6BookPrice = 10000
    var spiderCatPrice = 15000
    var tarantulaTalismanPrice = 5500000
    var flySwatterPrice = 500000
    var mosquitoPrice = 3400000
    var fleshPrice = 0.5
    var foulFleshPrice = 25000
    var pestRunePrice = 20000
    var smite6BookPrice = 50000
    var undeadCatPrice = 4500
    var beheadedHorrorPrice = 80000
    var revCatPrice = 10000
    var snakeRunePrice = 200000
    var scytheBladePrice = 2400000
    var wolfTeethPrice = 68
    var hamsterWheelPrice = 20000
    var spiritPrice = 25000
    var crit6Price = 260000
    var redClawPrice = 290000
    var couturePrice = 280000
    var grizzlyPrice = 900000
    var overfluxPrice = 35000000
    var webPrice = 2
    var poisonPrice = 2000
    var biteRunePrice = 20000

    /**
     * Superior, strong, unstable, wise, young, protector and old fragments, Aspect of the Dragons,
     * the two Ender Dragon pets and the Summoning Eye.
     */
    var dragonPrices = intArrayOf(265000, 15600, 2800, 10000, 11111, 2500, 2500, 3200000, 200000000, 450000000, 625000)

    /** The saved prices; keeps its order and the values it last wrote. */
    private val slayerPriceMap: HashMap<String, String> = hashMapOf(
        "wolfTeethPrice" to "68",
        "hamsterWheelPrice" to "20000",
        "spiritPrice" to "25000",
        "crit6Price" to "260000",
        "redClawPrice" to "290000",
        "couturePrice" to "280000",
        "grizzlyPrice" to "900000",
        "overfluxPrice" to "35000000",
        "webPrice" to "2",
        "poisonPrice" to "2000",
        "biteRune" to "20000",
        "bane6Book" to "10000",
        "spiderCat" to "15000",
        "tarTali" to "5500000",
        "flySwatter" to "500000",
        "mosquito" to "3400000",
        "fleshPrice" to "0.5",
        "foulFleshPrice" to "25000",
        "pestRune" to "20000",
        "smite6Book" to "50000",
        "undeadCat" to "4500",
        "beheadedHorror" to "80000",
        "revCat" to "10000",
        "snakeRune" to "200000",
        "scytheBlade" to "2400000",
        "superiorFragPrice" to "265000",
        "strongFragPrice" to "15600",
        "unstableFragPrice" to "2800",
        "wiseFragPrice" to "10000",
        "youngFragPrice" to "11111",
        "protectorFragPrice" to "2500",
        "oldFragPrice" to "2500",
        "AOTDPrice" to "3200000",
        "epicDragPetPrice" to "200000000",
        "legDragPetPrice" to "450000000",
        "eyePrice" to "625000",
    )

    fun toValuesJson(): JsonObject {
        val json = JsonObject()
        json.addProperty("apiKey", apiKey)
        json.addProperty("crestBonus", crestBonus)
        json.addProperty("tamingLevel", tamingLevel)
        json.addProperty("firstUsed", firstUsed)
        json.addProperty("lastCenturyCake", lastCenturyCake)
        json.addProperty("lastPuzzler", lastPuzzler)
        return ConfigManager.serializeValues(json)
    }

    /**
     * The prices as OpenExtras saved them: the hamster wheel price is never updated, the zombie
     * prices from flesh to scythe blade are all written as the wolf teeth price, and the two
     * dragon pet prices are written the other way round from how they are read.
     */
    fun toPricesJson(): JsonObject {
        slayerPriceMap.replace("wolfTeethPrice", wolfTeethPrice.toString())
        slayerPriceMap.replace("spiritPrice", spiritPrice.toString())
        slayerPriceMap.replace("crit6Price", crit6Price.toString())
        slayerPriceMap.replace("redClawPrice", redClawPrice.toString())
        slayerPriceMap.replace("couturePrice", couturePrice.toString())
        slayerPriceMap.replace("grizzlyPrice", grizzlyPrice.toString())
        slayerPriceMap.replace("overfluxPrice", overfluxPrice.toString())
        slayerPriceMap.replace("webPrice", webPrice.toString())
        slayerPriceMap.replace("poisonPrice", poisonPrice.toString())
        slayerPriceMap.replace("biteRune", biteRunePrice.toString())
        slayerPriceMap.replace("bane6Book", bane6BookPrice.toString())
        slayerPriceMap.replace("spiderCat", spiderCatPrice.toString())
        slayerPriceMap.replace("tarTali", tarantulaTalismanPrice.toString())
        slayerPriceMap.replace("flySwatter", flySwatterPrice.toString())
        slayerPriceMap.replace("mosquito", mosquitoPrice.toString())
        for (key in listOf("fleshPrice", "foulFleshPrice", "pestRune", "smite6Book", "undeadCat", "beheadedHorror", "revCat", "snakeRune", "scytheBlade")) {
            slayerPriceMap.replace(key, wolfTeethPrice.toString())
        }
        val dragonKeys = listOf(
            "superiorFragPrice", "strongFragPrice", "unstableFragPrice", "wiseFragPrice", "youngFragPrice", "protectorFragPrice",
            "oldFragPrice", "AOTDPrice", "epicDragPetPrice", "legDragPetPrice", "eyePrice",
        )
        dragonKeys.forEachIndexed { i, key -> slayerPriceMap.replace(key, dragonPrices[i].toString()) }
        val json = JsonObject()
        for ((key, value) in slayerPriceMap) json.add(key, JsonParser.parseString(value))
        return json
    }

    fun loadPrices(json: JsonObject) {
        wolfTeethPrice = json.get("wolfTeethPrice").asInt
        hamsterWheelPrice = json.get("hamsterWheelPrice").asInt
        spiritPrice = json.get("spiritPrice").asInt
        crit6Price = json.get("crit6Price").asInt
        redClawPrice = json.get("redClawPrice").asInt
        couturePrice = json.get("couturePrice").asInt
        grizzlyPrice = json.get("grizzlyPrice").asInt
        overfluxPrice = json.get("overfluxPrice").asInt
        webPrice = json.get("webPrice").asInt
        poisonPrice = json.get("poisonPrice").asInt
        biteRunePrice = json.get("biteRune").asInt
        bane6BookPrice = json.get("bane6Book").asInt
        spiderCatPrice = json.get("spiderCat").asInt
        tarantulaTalismanPrice = json.get("tarTali").asInt
        flySwatterPrice = json.get("flySwatter").asInt
        mosquitoPrice = json.get("mosquito").asInt
        fleshPrice = json.get("fleshPrice").asDouble
        foulFleshPrice = json.get("foulFleshPrice").asInt
        pestRunePrice = json.get("pestRune").asInt
        smite6BookPrice = json.get("smite6Book").asInt
        undeadCatPrice = json.get("undeadCat").asInt
        beheadedHorrorPrice = json.get("beheadedHorror").asInt
        revCatPrice = json.get("revCat").asInt
        snakeRunePrice = json.get("snakeRune").asInt
        scytheBladePrice = json.get("scytheBlade").asInt
        dragonPrices = listOf(
            "superiorFragPrice", "strongFragPrice", "unstableFragPrice", "wiseFragPrice", "youngFragPrice", "protectorFragPrice",
            "oldFragPrice", "AOTDPrice", "legDragPetPrice", "epicDragPetPrice", "eyePrice",
        ).map { json.get(it).asInt }.toIntArray()
    }

    /** The developer key, taming level (and its multiplier), crest bonus and dates, then the settings' own values. */
    fun loadValues(json: JsonObject) {
        if (json.has("apiKey") && !json.get("apiKey").isJsonNull) apiKey = json.get("apiKey").asString
        if (json.has("tamingLevel") && !json.get("tamingLevel").isJsonNull) {
            tamingLevel = json.get("tamingLevel").asInt
            tamingMultiplier = 1.0 + tamingLevel / 100.0
        }
        if (json.has("crestBonus") && !json.get("crestBonus").isJsonNull) crestBonus = json.get("crestBonus").asDouble
        if (json.has("firstUsed") && !json.get("firstUsed").isJsonNull) firstUsed = json.get("firstUsed").asBoolean
        if (json.has("lastCenturyCake") && !json.get("lastCenturyCake").isJsonNull) lastCenturyCake = json.get("lastCenturyCake").asLong
        if (json.has("lastPuzzler") && !json.get("lastPuzzler").isJsonNull) lastPuzzler = json.get("lastPuzzler").asLong
        ConfigManager.loadValues(json)
    }

}
