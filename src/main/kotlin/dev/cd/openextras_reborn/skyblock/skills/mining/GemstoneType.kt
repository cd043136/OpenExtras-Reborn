package dev.cd.openextras_reborn.skyblock.skills.mining

import net.minecraft.ChatFormatting

/**
 * The gemstones and gem slot types, with their colour, slot colour and stat symbol.
 * Ported from OpenExtras skyblock.skills.mining.GemstoneType.
 */
enum class GemstoneType(val displayName: String, val color: ChatFormatting, val slotColor: ChatFormatting, val symbol: String) {
    JADE("Jade", ChatFormatting.GREEN, ChatFormatting.GOLD, "☘"),
    AMBER("Amber", ChatFormatting.GOLD, ChatFormatting.GOLD, "⸕"),
    TOPAZ("Topaz", ChatFormatting.YELLOW, ChatFormatting.DARK_PURPLE, "✧"),
    SAPPHIRE("Sapphire", ChatFormatting.AQUA, ChatFormatting.AQUA, "✎"),
    AMETHYST("Amethyst", ChatFormatting.DARK_PURPLE, ChatFormatting.GREEN, "❈"),
    JASPER("Jasper", ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, "❁"),
    RUBY("Ruby", ChatFormatting.RED, ChatFormatting.RED, "❤"),
    OPAL("Opal", ChatFormatting.WHITE, ChatFormatting.WHITE, "❂"),
    ONYX("Onyx", ChatFormatting.DARK_GRAY, ChatFormatting.DARK_GRAY, "☠"),
    AQUAMARINE("Aquamarine", ChatFormatting.DARK_AQUA, ChatFormatting.DARK_AQUA, "α"),
    CITRINE("Citrine", ChatFormatting.DARK_RED, ChatFormatting.DARK_RED, "☘"),
    PERIDOT("Peridot", ChatFormatting.DARK_GREEN, ChatFormatting.DARK_GREEN, "☘"),
    DEFENSIVE("Defensive", ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, "☤"),
    OFFENSIVE("Offensive", ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, "☠"),
    COMBAT("Combat", ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, "⚔"),
    UNIVERSAL("Universal", ChatFormatting.LIGHT_PURPLE, ChatFormatting.RED, "❂");

    /** The stat a perfect gem of this type adds in the gemstone grinder's tooltip, if any. */
    val statBonus: String
        get() = when (this) {
            RUBY -> "§a1%§c❤ Health"
            SAPPHIRE -> "§b+5✎ Mana"
            JASPER -> "§c+10❁ Strength"
            AMETHYST -> "§a+10❈ Defense"
            AMBER -> "§6+30⸕ Mining Speed"
            else -> ""
        }

    companion object {
        fun byName(text: String): GemstoneType? = entries.firstOrNull { it.displayName.equals(text, ignoreCase = true) }

        /** The first of the twelve gemstones whose name is in [text] (an item id). */
        fun byId(text: String): GemstoneType? {
            val upper = text.uppercase()
            return entries.take(12).firstOrNull { upper.contains(it.displayName.uppercase()) }
        }

        fun bySymbol(symbol: String): GemstoneType? =
            entries.firstOrNull { it.symbol == symbol || it == TOPAZ && symbol == "✦" }
    }
}
