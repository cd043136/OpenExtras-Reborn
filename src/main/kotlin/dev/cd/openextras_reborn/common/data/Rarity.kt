package dev.cd.openextras_reborn.common.data

import net.minecraft.ChatFormatting
import java.awt.Color

/** SkyBlock item rarities, their chat colour and RGB. Ported from OpenExtras common.data.Rarity. */
enum class Rarity(private val displayName: String, private val chatColor: ChatFormatting, private val rgb: Int) {
    COMMON("COMMON", ChatFormatting.WHITE, Color(255, 255, 255)),
    UNCOMMON("UNCOMMON", ChatFormatting.GREEN, Color(85, 255, 85)),
    RARE("RARE", ChatFormatting.BLUE, Color(85, 85, 255)),
    EPIC("EPIC", ChatFormatting.DARK_PURPLE, Color(170, 0, 170)),
    LEGENDARY("LEGENDARY", ChatFormatting.GOLD, Color(255, 174, 57)),
    MYTHIC("MYTHIC", ChatFormatting.LIGHT_PURPLE, Color(255, 85, 255)),
    SUPREME("SUPREME", ChatFormatting.DARK_RED, Color(170, 0, 0)),
    DIVINE("DIVINE", ChatFormatting.AQUA, Color(38, 232, 181)),
    SPECIAL("SPECIAL", ChatFormatting.RED, Color(255, 85, 85)),
    VERY_SPECIAL("VERY SPECIAL", ChatFormatting.RED, Color(170, 0, 0)),
    ;

    constructor(displayName: String, chatColor: ChatFormatting, color: Color) : this(displayName, chatColor, color.rgb)

    fun getDisplayName(): String = displayName

    fun getChatColor(): ChatFormatting = chatColor

    fun getRgb(): Int = rgb

    /** The next rarity, wrapping round after the last. */
    fun next(): Rarity = entries[(ordinal + 1) % entries.size]

    companion object {
        /** By the colour code string, e.g. "§6". */
        @JvmStatic
        fun fromToString(text: String): Rarity? = entries.firstOrNull { it.chatColor.toString() == text }

        @JvmStatic
        fun fromName(text: String): Rarity? {
            val upper = text.uppercase()
            return entries.firstOrNull { it.displayName == upper }
        }

        /** The first rarity whose name [name] contains (so "VERY SPECIAL" text matches SPECIAL first, as in OpenExtras). */
        @JvmStatic
        fun fromText(name: String): Rarity? {
            val upper = name.uppercase()
            return entries.firstOrNull { upper.contains(it.displayName) }
        }
    }
}
