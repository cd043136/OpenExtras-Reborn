package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.Utils
import java.util.regex.Pattern

/** Reads "<amount>x <name> for <coins> coins" sale messages. Ported from OpenExtras common.data.SellMessageParser. */
object SellMessageParser {
    @JvmField
    val SELL_PATTERN: Pattern = Pattern.compile("(?<amount>(?:\\d|,)+)x (?<name>\\D*) for (?<coins>(?:\\d|,|\\.)+) coins")

    @JvmField
    var recentSales: MutableList<String>? = null

    @JvmStatic
    fun parse(text: String): ItemAmount? {
        val matcher = SELL_PATTERN.matcher(Utils.stripFormatting(text))
        if (!matcher.find()) return null
        return try {
            ItemAmount(matcher.group("name"), matcher.group("amount").replace(",", "").toInt())
        } catch (_: Exception) {
            null
        }
    }
}
