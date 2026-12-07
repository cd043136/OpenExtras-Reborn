package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.WaypointFeatures
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.waypoint.DwarvenMinesLocation
import dev.cd.openextras_reborn.common.data.waypoint.SpiderRelic
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.CustomEntryList
import dev.cd.openextras_reborn.config.annotation.CustomList
import dev.cd.openextras_reborn.config.annotation.EntrySeparator
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.annotation.PersistentValue
import dev.cd.openextras_reborn.config.gui.cosmetics.CosmeticsScreen
import dev.cd.openextras_reborn.config.gui.settings.SettingsScreen
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.service.HypixelPrices
import dev.cd.openextras_reborn.service.MiningData
import dev.cd.openextras_reborn.skyblock.hud.SavedHudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import java.lang.reflect.Field
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.locks.ReentrantLock

/**
 * Loads and saves the settings file `config/openextras-reborn/config.json`: HUD element positions
 * ("gui"), kept values ("values"), loot prices ("prices"), every switch, slider and colour setting
 * ("settings", by lower-case name with underscores), the forge timers ("forge") and the custom
 * lists ("custom"). Saving runs on the mod's thread pool and is skipped while another save runs.
 *
 * Not ported: reading the oldest versions' properties file, and the licence keys OpenExtras kept
 * with the values.
 *
 * Ported from OpenExtras config.core.ConfigManager.
 */
object ConfigManager {
    private val SAVE_LOCK = ReentrantLock()

    /** While the API key is missing, the real values of the settings that need it (shown off). */
    val apiKeyOptionValues: MutableMap<Field, Boolean> = HashMap()
    var apiKeyMissing = false
    var autoSaveEnabled = false

    /** The chat filters OpenExtras ships, added back while "use default chat filters" is on. */
    private val defaultChatFilters: List<KeyValueEntry> = ArrayList(OerConfig.customChatFilters)

    val configFile: Path
        get() = OpenExtrasReborn.dataDir.resolve("config.json")

    @Volatile
    private var dirty = false

    private val settingsFields: List<Field>
        get() = OerConfig::class.java.fields.toList()

    /** Switches, sliders and colours by `name_in_lower_case` (features switched off are left out). */
    /** Makes fresh settings and cosmetics screens. */
    fun openSettingsScreen() {
        OerConfig.settingsScreen = SettingsScreen()
        OerConfig.cosmeticsScreen = CosmeticsScreen()
    }

    fun serializeSettings(): JsonObject {
        val json = JsonObject()
        for (field in settingsFields) {
            val option = field.getAnnotation(ConfigOption::class.java) ?: continue
            if (option.name in OerConfig.disabledFeatures) continue
            try {
                val key = option.name.replace(" ", "_").lowercase()
                when (option.type) {
                    OptionType.SWITCH -> {
                        val value = if (apiKeyMissing && field in apiKeyOptionValues) apiKeyOptionValues[field] else field.getBoolean(null)
                        json.add(key, JsonParser.parseString(value.toString()))
                    }
                    OptionType.SLIDER, OptionType.COLOR -> json.add(key, JsonParser.parseString("" + field.getInt(null)))
                    else -> {}
                }
            } catch (_: Exception) {
            }
        }
        return json
    }

    private fun loadSettings(json: JsonObject) {
        val byKey = HashMap<String, Field>()
        for (field in settingsFields) {
            val option = field.getAnnotation(ConfigOption::class.java) ?: continue
            if (option.name !in OerConfig.disabledFeatures) byKey[Utils.stripFormatting(option.name).replace(" ", "_").lowercase()] = field
        }
        for ((key, value) in json.entrySet()) {
            val field = byKey[Utils.stripFormatting(key)] ?: continue
            try {
                when (field.getAnnotation(ConfigOption::class.java).type) {
                    OptionType.SWITCH -> field.setBoolean(null, value.asBoolean)
                    OptionType.SLIDER, OptionType.COLOR -> field.setInt(null, value.asInt)
                    else -> {}
                }
            } catch (_: IllegalAccessException) {
            }
        }
    }

    /** Adds every [PersistentValue] setting to [json]. */
    fun serializeValues(json: JsonObject): JsonObject {
        for (field in settingsFields) {
            val annotation = field.getAnnotation(PersistentValue::class.java) ?: continue
            val key = annotation.value.replace(" ", "_")
            try {
                when (field.type) {
                    Long::class.javaPrimitiveType -> json.add(key, JsonParser.parseString("" + field.getLong(null)))
                    Int::class.javaPrimitiveType -> json.add(key, JsonParser.parseString("" + field.getInt(null)))
                    String::class.java -> json.addProperty(key, field.get(null).toString())
                    Boolean::class.javaPrimitiveType -> json.add(key, JsonParser.parseString("" + field.getBoolean(null)))
                    Double::class.javaPrimitiveType -> json.add(key, JsonParser.parseString("" + field.getDouble(null)))
                }
            } catch (_: Exception) {
            }
        }
        return json
    }

    fun loadValues(json: JsonObject) {
        for ((key, value) in json.entrySet()) {
            for (field in settingsFields) {
                val annotation = field.getAnnotation(PersistentValue::class.java) ?: continue
                if (annotation.value.replace(" ", "_") != key) continue
                try {
                    when (field.type) {
                        Boolean::class.javaPrimitiveType -> field.setBoolean(null, value.asBoolean)
                        Int::class.javaPrimitiveType -> field.setInt(null, value.asInt)
                        Long::class.javaPrimitiveType -> field.setLong(null, value.asLong)
                        String::class.java -> field.set(null, value.asString)
                        Double::class.javaPrimitiveType -> field.set(null, value.asDouble)
                        else -> continue
                    }
                    break
                } catch (_: IllegalAccessException) {
                }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun serializeCustom(): JsonObject {
        val json = JsonObject()
        for (field in settingsFields) {
            val key = field.getAnnotation(CustomList::class.java)?.value?.replace(" ", "_") ?: continue
            val separator = field.getAnnotation(EntrySeparator::class.java)
            try {
                val collection = field.get(null) as Collection<Any?>
                json.add(
                    key,
                    if (field.isAnnotationPresent(CustomEntryList::class.java)) {
                        val entries = collection as Collection<KeyValueEntry?>
                        if (separator != null) toJsonArrayEscaped(entries, separator.keyValueSeparator, separator.escapeChar) else toJsonArray(entries)
                    } else {
                        val texts = collection as Collection<String>
                        if (separator != null) stringsToJsonArrayEscaped(texts, separator.keyValueSeparator, separator.escapeChar) else stringsToJsonArray(texts)
                    },
                )
            } catch (_: Exception) {
            }
        }
        json.add("mineWaypoints", toJsonArray(PersistentValues.mineWaypoints))
        json.add("spiderWaypoints", toJsonArray(OerConfig.spiderDenWaypoints))
        return json
    }

    private fun loadCustom(json: JsonObject) {
        for ((key, value) in json.entrySet()) {
            for (field in settingsFields) {
                val name = field.getAnnotation(CustomList::class.java)?.value?.replace(" ", "_") ?: continue
                if (name != key) continue
                val separator = field.getAnnotation(EntrySeparator::class.java)
                val isSet = field.type == Set::class.java
                try {
                    val texts = value.asJsonArray.map { element ->
                        if (separator != null) element.asString.replace(separator.keyValueSeparator, separator.escapeChar) else element.asString
                    }
                    val items: Collection<Any?> = if (field.isAnnotationPresent(CustomEntryList::class.java)) {
                        texts.map(KeyValueEntry::parse)
                    } else {
                        texts
                    }
                    field.set(null, if (isSet) HashSet(items) else ArrayList(items))
                } catch (_: Exception) {
                }
            }
        }
        // Older configs hold a default "sc" shortcut to a command that does not exist.
        (OerConfig.commands as MutableList<KeyValueEntry?>).removeAll { it?.key == "sc" && it.value == "oechat" }
        val mineWaypoints = ArrayList<KeyValueEntry?>()
        json.getAsJsonArray("mineWaypoints")?.forEach { mineWaypoints.add(KeyValueEntry.parse(it.asString)) }
        if (mineWaypoints.none { it != null }) DwarvenMinesLocation.entries.forEach { mineWaypoints.add(KeyValueEntry(it)) }
        PersistentValues.mineWaypoints = mineWaypoints
        val spiderWaypoints = ArrayList<KeyValueEntry>()
        json.getAsJsonArray("spiderWaypoints")?.forEach { element -> KeyValueEntry.parse(element.asString)?.let { spiderWaypoints.add(it) } }
        if (spiderWaypoints.isEmpty()) SpiderRelic.entries.forEach { spiderWaypoints.add(KeyValueEntry(it)) }
        OerConfig.spiderDenWaypoints = spiderWaypoints
        WaypointFeatures.reloadAreaWaypoints()
        if (OerConfig.useDefaultChatFilters) {
            for (filter in defaultChatFilters) {
                if (filter !in OerConfig.customChatFilters) OerConfig.customChatFilters.add(filter)
            }
        }
    }

    /** The texts as a JSON array of strings (added as values, so quotes and backslashes are escaped). */
    private fun jsonArrayOf(texts: Iterable<String>): JsonArray {
        val array = JsonArray()
        for (text in texts) array.add(text)
        return array
    }

    /** Entries as `key@-value@:-enabled`; a backslash in an entry is saved as "=", as OpenExtras did. */
    private fun toJsonArray(entries: Collection<KeyValueEntry?>): JsonArray =
        jsonArrayOf(entries.map { it.toString().replace("\\", "=") })

    private fun toJsonArrayEscaped(entries: Collection<KeyValueEntry?>, separator: String, escape: String): JsonArray =
        jsonArrayOf(entries.map { it.toString().replace(escape, separator).replace("/", "") })

    fun stringsToJsonArray(texts: Collection<String>): JsonArray = jsonArrayOf(texts)

    fun stringsToJsonArrayEscaped(texts: Collection<String>, separator: String, escape: String): JsonArray =
        jsonArrayOf(texts.map { it.replace("§", "").replace(escape, separator) })

    /** Forge timers: `endTime@-@item name`, colour codes as `&`. */
    private fun loadForgeTimes(array: JsonArray) {
        MiningData.timers.clear()
        for (element in array) {
            val text = element.asString
            if (!text.contains("@-@")) continue
            val parts = text.split("@-@", limit = 2)
            parts[0].toLongOrNull()?.let { MiningData.timers[it] = parts[1].replace("&", "§") }
        }
    }

    private fun serializeForgeTimes(): JsonArray =
        stringsToJsonArray(MiningData.timers.map { (time, name) -> time.toString() + "@-@" + name.replace("§", "&") })

    /** The features OpenExtras switched off by default (unfinished or against the rules). */
    private fun applyDefaultDisabledFeatures() {
        OerConfig.disabledFeatures.addAll(
            listOf(
                "Show Optimal Hires", "Show Time to Upgrade", "Rabbit Catch Warning", "Hoppity's Hunt Solver",
                "Rabbit Barn Warning", "Lock Slayer Tier", "Lock Slayer Quests", "Lock Slayer Type", "Chocolate Display",
            ),
        )
    }

    /** Loads the settings file, creating it first if there is none, then saves. */
    fun load() {
        applyDefaultDisabledFeatures()
        if (!Files.exists(configFile)) {
            dirty = true
            writeConfig()
        }
        read(configFile, ownValues = true)
    }

    /** Loads a settings profile from [file] (its kept values except the developer key, taming and dates). */
    fun loadFromFile(file: Path) {
        read(file, ownValues = false)
    }

    private fun read(file: Path, ownValues: Boolean) {
        try {
            val text = Files.readAllLines(file, StandardCharsets.UTF_8).joinToString("") { it.trim() }
            val json = JsonParser.parseString(text.replace("\\u00a7", "§")).asJsonObject
            for (element in json.get("gui").asJsonArray) {
                val hud = element.asJsonObject
                val name = hud.get("name").asString
                if (!HudManager.guiElements.containsKey(name)) HudManager.guiElements[name] = SavedHudElement(hud)
            }
            val values = json.get("values").asJsonObject
            if (ownValues) PersistentValues.loadValues(values) else loadValues(values)
            json.get("settings")?.takeUnless(JsonElement::isJsonNull)?.let { loadSettings(it.asJsonObject) }
            json.get("custom")?.takeUnless(JsonElement::isJsonNull)?.let { loadCustom(it.asJsonObject) }
            json.get("forge")?.takeUnless(JsonElement::isJsonNull)?.let { loadForgeTimes(it.asJsonArray) }
            try {
                PersistentValues.loadPrices(json.get("prices").asJsonObject)
            } catch (_: Exception) {
                save()
            }
            CachedData.loadAll()
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.error("Unable to read the settings file $file", e)
            if (ownValues) keepBrokenCopy(file)
            return
        }
        save()
    }

    /** Copies an unreadable settings file next to it (`config-broken-<time>.json`), so saving cannot lose it. */
    private fun keepBrokenCopy(file: Path) {
        val time = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(Date())
        val name = file.fileName.toString()
        val copy = file.resolveSibling(name.substringBeforeLast('.') + "-broken-" + time + "." + name.substringAfterLast('.'))
        try {
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING)
            OpenExtrasReborn.LOGGER.error("Kept a copy of the unreadable settings file as $copy; $name will be rewritten with the settings in use at the next save")
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.error("Unable to copy the unreadable settings file", e)
        }
    }

    fun save() {
        dirty = true
        OpenExtrasReborn.runAsync(::writeConfig)
    }

    fun buildConfigJson(): JsonObject {
        val json = JsonObject()
        val gui = JsonArray()
        for (element in HudManager.guiElements.values) gui.add(element.toJson())
        json.add("values", PersistentValues.toValuesJson())
        json.add("gui", gui)
        json.add("prices", PersistentValues.toPricesJson())
        json.add("settings", serializeSettings())
        json.add("forge", serializeForgeTimes())
        json.add("custom", serializeCustom())
        return json
    }

    /**
     * Writes pending changes unless another save is running. That save writes again after
     * unlocking if a change came in while it wrote, so no request is lost. A failed write stays
     * pending for the next save (or the one on shutdown).
     */
    private fun writeConfig() {
        while (dirty) {
            if (!SAVE_LOCK.tryLock()) return
            val written = try {
                writePending()
            } finally {
                SAVE_LOCK.unlock()
            }
            if (!written) return
        }
    }

    /**
     * When the game closes: waits for a save in progress and writes what is still pending, since
     * the save threads are daemons and would otherwise be cut off mid-write.
     */
    fun saveOnShutdown() {
        SAVE_LOCK.lock()
        try {
            writePending()
        } finally {
            SAVE_LOCK.unlock()
        }
    }

    /** Writes the file if a save is pending; false if the write failed (it is then pending again). */
    private fun writePending(): Boolean {
        if (!dirty) return true
        // Cleared before reading the settings, so a change made during the write marks it dirty again.
        dirty = false
        var written = true
        try {
            Files.createDirectories(configFile.parent)
            Files.writeString(configFile, OpenExtrasReborn.GSON.toJson(buildConfigJson()).replace("§", "\\u00a7") + System.lineSeparator())
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.error("Unable to save the settings file", e)
            dirty = true
            written = false
        }
        CachedData.loadCustomSkulls()
        OerConfig.lastChocolateFactoryUpdate = System.currentTimeMillis()
        return written
    }

    /** Lowest BIN and bazaar prices from the Hypixel API, for the item value features. */
    fun downloadPriceData() {
        var loaded = false
        try {
            val bins = HypixelPrices.fetchLowestBins()
            MiscFeatures.lastPriceDownloadTime = System.currentTimeMillis()
            MiscFeatures.itemPrices = HashMap(bins)
            loaded = true
            OpenExtrasReborn.LOGGER.info("Loaded " + bins.size + " lowest BIN prices from the Hypixel API")
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.info("Unable to download auction prices: " + e.javaClass)
        }
        try {
            val bazaar = HypixelPrices.fetchBazaarPrices()
            (MiscFeatures.itemPrices ?: HashMap<String, Double>().also { MiscFeatures.itemPrices = it }).putAll(bazaar)
            loaded = true
            OpenExtrasReborn.LOGGER.info("Loaded " + bazaar.size + " bazaar prices from the Hypixel API")
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.info("Unable to download bazaar prices: " + e.javaClass)
        }
        if (!loaded) ChatUtils.sendError("Unable to download bin data. This may result in certain features not working!")
    }
}
