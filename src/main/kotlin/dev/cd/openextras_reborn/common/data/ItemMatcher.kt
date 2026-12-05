package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import java.util.regex.Pattern

/**
 * One search term for items, as typed in OpenExtras's item search boxes:
 * - `&x` in front picks a highlight colour (`x` a colour code); the rest is the term;
 * - `s:text`: the item name starts with the text;
 * - `lore:text`: the lore contains the text;
 * - anything else: the item name contains the text.
 *
 * Case and formatting codes are ignored. ([parseGroups] reads `a,b|c` lists.)
 *
 * Ported from OpenExtras common.data.ItemMatcher.
 */
class ItemMatcher {
    private enum class Mode { STARTS, CONTAINS, LORE }

    private val mode: Mode
    private val pattern: String

    var color: ChatColor = ChatColor.NONE
        private set

    constructor(text: String) {
        if (text.isEmpty()) {
            mode = Mode.CONTAINS
            pattern = ""
            return
        }
        var term = text
        if (term[0] == '&') {
            if (term.length < 3) {
                mode = Mode.CONTAINS
                pattern = term.lowercase().trim()
                return
            }
            color = ChatColor.fromCode(term[1])
            term = term.substring(2)
        }
        when {
            term.startsWith("s:") -> {
                mode = Mode.STARTS
                pattern = term.split("s:", limit = 2)[1].lowercase().trim()
            }
            term.startsWith("lore:") -> {
                mode = Mode.LORE
                pattern = term.split("lore:", limit = 2)[1].lowercase().trim()
            }
            else -> {
                mode = Mode.CONTAINS
                pattern = term.lowercase().trim()
            }
        }
    }

    /**
     * Items without any data never match. The name is the custom name if there is one, otherwise
     * the item's translation key (1.8.9's unlocalised name).
     */
    fun matches(stack: ItemStack): Boolean {
        if (stack.componentsPatch.isEmpty) return false
        if (mode == Mode.LORE) {
            if (!stack.has(DataComponents.LORE)) return false
            // 1.8.9's NBTTagList.toString of the lore: [0:"line",1:"line",]
            val text = buildString {
                append('[')
                Utils.getLore(stack).forEachIndexed { i, line ->
                    append(i).append(":\"").append(line.replace("\"", "\\\"")).append("\",")
                }
                append(']')
            }
            return Utils.stripFormatting(text.lowercase()).contains(pattern.lowercase())
        }
        val name = stack.customName?.legacyText ?: stack.item.descriptionId
        val clean = Utils.stripFormatting(name.lowercase())
        return if (mode == Mode.CONTAINS) clean.contains(pattern.lowercase()) else clean.startsWith(pattern.lowercase())
    }

    override fun toString(): String = "$mode: $pattern"

    companion object {
        private val GROUP_SEPARATOR: Pattern = Pattern.compile("\\|")
        private val LIST_SEPARATOR: Pattern = Pattern.compile(",")

        /** `a,b|c,d`: groups split on `|`, each a [parseList]. Trailing empty parts are dropped, as Java's split did. */
        fun parseGroups(searchText: String): Array<Array<ItemMatcher>> {
            if (!searchText.contains("|")) return arrayOf(parseList(searchText))
            return GROUP_SEPARATOR.split(searchText).map { parseList(it) }.toTypedArray()
        }

        private fun parseList(text: String): Array<ItemMatcher> {
            if (!text.contains(",")) return arrayOf(ItemMatcher(text))
            return LIST_SEPARATOR.split(text).map { ItemMatcher(it) }.toTypedArray()
        }
    }
}
