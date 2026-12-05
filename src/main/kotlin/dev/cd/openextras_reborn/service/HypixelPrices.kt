package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.data.XpTables
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64

/**
 * Item prices from the public Hypixel API, keyed like [dev.cd.openextras_reborn.common.util.ItemValueUtils.getPriceId]:
 * the SkyBlock item id, `ENCHANTMENT_<NAME>_<LEVEL>` for single-enchantment books and
 * `LVL_<level>_<TIER>_<TYPE>` for pets. Auction prices are the lowest BIN per item (per item for
 * stacks); bazaar prices are the instant-buy price. Neither endpoint needs a key.
 *
 * Ported from OpenExtras service.HypixelPrices.
 */
object HypixelPrices {
    private const val AUCTIONS_URL = "https://api.hypixel.net/v2/skyblock/auctions?page="
    private const val BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar"
    private const val MAX_PAGES = 200

    private val client: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    /** The lowest BIN per price key over every auction page. Throws if the first page can't be read. */
    fun fetchLowestBins(): Map<String, Double> {
        val prices = HashMap<String, Double>()
        var totalPages = 1
        var page = 0
        while (page < totalPages && page < MAX_PAGES) {
            val json = try {
                getJson(AUCTIONS_URL + page)
            } catch (e: IOException) {
                if (page == 0) throw e
                break
            }
            if (!json.has("success") || !json.get("success").asBoolean) {
                if (page == 0) throw IOException("Hypixel auctions request was not successful")
                break
            }
            totalPages = json.get("totalPages").asInt
            for (element in json.getAsJsonArray("auctions")) {
                val auction = element.asJsonObject
                if (!auction.has("bin") || !auction.get("bin").asBoolean) continue
                // One unreadable auction doesn't stop the rest.
                try {
                    val item = decodeItem(auction.get("item_bytes").asString) ?: continue
                    val key = priceKey(item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes")) ?: continue
                    val count = maxOf(1, item.getByteOr("Count", 0).toInt())
                    val price = auction.get("starting_bid").asDouble / count
                    val previous = prices[key]
                    if (previous == null || price < previous) prices[key] = price
                } catch (_: Exception) {
                }
            }
            page++
        }
        return prices
    }

    /** The bazaar instant-buy price per product id. */
    fun fetchBazaarPrices(): Map<String, Double> {
        val prices = HashMap<String, Double>()
        val json = getJson(BAZAAR_URL)
        if (!json.has("success") || !json.get("success").asBoolean) throw IOException("Hypixel bazaar request was not successful")
        for ((id, product) in json.getAsJsonObject("products").entrySet()) {
            val quickStatus = product.asJsonObject.getAsJsonObject("quick_status")
            if (quickStatus != null && quickStatus.has("buyPrice")) prices[id] = quickStatus.get("buyPrice").asDouble
        }
        return prices
    }

    private fun priceKey(extraAttributes: CompoundTag): String? {
        if (!extraAttributes.contains("id")) return null
        val id = extraAttributes.getStringOr("id", "")
        if (id == "ENCHANTED_BOOK") {
            val enchantments = extraAttributes.getCompoundOrEmpty("enchantments")
            val names = enchantments.keySet()
            if (names.size != 1) return null
            val name = names.first()
            return "ENCHANTMENT_" + name.uppercase() + "_" + enchantments.getIntOr(name, 0)
        }
        if (id == "PET" && extraAttributes.contains("petInfo")) {
            val petInfo = JsonParser.parseString(extraAttributes.getStringOr("petInfo", "")).asJsonObject
            val tier = petInfo.get("tier").asString
            val type = petInfo.get("type").asString
            val level = XpTables.petLevel(tier, petInfo.get("exp").asDouble.toInt(), type == "GOLDEN_DRAGON")
            return "LVL_" + level + "_" + tier + "_" + type
        }
        return id
    }

    /** The first item of an auction's `item_bytes`, or null. */
    private fun decodeItem(itemBytes: String): CompoundTag? {
        val root = NbtIo.readCompressed(ByteArrayInputStream(Base64.getDecoder().decode(itemBytes)), NbtAccounter.unlimitedHeap())
        val items = root.getListOrEmpty("i")
        return if (items.isEmpty()) null else items.getCompoundOrEmpty(0)
    }

    private fun getJson(url: String): JsonObject {
        val request = HttpRequest.newBuilder(URI.create(url))
            .GET()
            .timeout(Duration.ofSeconds(30))
            .header("User-Agent", "OpenExtras Reborn")
            .build()
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: InterruptedException) {
            throw IOException(e)
        }
        if (response.statusCode() != 200) throw IOException("HTTP " + response.statusCode() + " from " + url)
        return JsonParser.parseString(response.body()).asJsonObject
    }
}
