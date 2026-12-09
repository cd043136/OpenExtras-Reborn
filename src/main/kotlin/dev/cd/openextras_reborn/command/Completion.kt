package dev.cd.openextras_reborn.command

import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.client.Minecraft

/**
 * The tab-completion suggestions of a command's arguments: at each position, the fixed words it
 * accepts (each leading to the suggestions for the next position) and at most one other kind of
 * argument (a player in the tab list, a value from a list, or a placeholder naming free text or a
 * number). Only the suggestions come from here; the command still reads its arguments itself.
 */
class Completion internal constructor() {
    private val literals = LinkedHashMap<String, Completion>()
    private var argument: ((String) -> List<String>)? = null
    private var argumentNext: Completion? = null
    private var phrases: (() -> Collection<String>)? = null

    /** Fixed [words], each followed by the suggestions [then] builds. */
    fun literal(vararg words: String, then: Completion.() -> Unit = {}) {
        val next = Completion().apply(then)
        for (word in words) literals[word] = next
    }

    /** A player name: the names in the tab list. */
    fun player(then: Completion.() -> Unit = {}) = argument(then) { prefix -> matching(tabListNames(), prefix) }

    /** One of [values], read when suggesting. */
    fun oneOf(values: () -> Collection<String>, then: Completion.() -> Unit = {}) =
        argument(then) { prefix -> matching(values(), prefix) }

    /** Free text or a number, shown as "<[name]>" while nothing of it is typed. */
    fun placeholder(name: String, then: Completion.() -> Unit = {}) =
        argument(then) { prefix -> if (prefix.isEmpty()) listOf("<$name>") else emptyList() }

    /** The rest of the line as one of [values], which may hold spaces. */
    fun phrase(values: () -> Collection<String>) {
        phrases = values
    }

    private fun argument(then: Completion.() -> Unit, suggestions: (String) -> List<String>) {
        argument = suggestions
        argumentNext = Completion().apply(then)
    }

    private fun next(word: String): Completion? =
        literals.entries.firstOrNull { it.key.equals(word, ignoreCase = true) }?.value ?: argumentNext

    /** Adds the suggestions for the word being typed at the end of [builder]'s remaining text. */
    fun suggest(builder: SuggestionsBuilder) {
        val text = builder.remaining
        var node = this
        var position = 0
        while (true) {
            val here = builder.createOffset(builder.start + position)
            val rest = text.substring(position)
            node.phrases?.let { values -> matching(values(), rest).forEach(here::suggest) }
            val space = text.indexOf(' ', position)
            if (space < 0) {
                matching(node.literals.keys, rest).forEach(here::suggest)
                node.argument?.invoke(rest)?.forEach(here::suggest)
                builder.add(here)
                return
            }
            builder.add(here)
            node = node.next(text.substring(position, space)) ?: return
            position = space + 1
        }
    }

    private companion object {
        fun matching(values: Collection<String>, prefix: String): List<String> =
            values.filter { it.startsWith(prefix, ignoreCase = true) }

        /** The names in the tab list, without Hypixel's "!" entries. */
        fun tabListNames(): List<String> {
            val connection = Minecraft.getInstance().connection ?: return emptyList()
            return connection.onlinePlayers.map { it.profile.name() }.filter { !it.startsWith("!") }
        }
    }
}

/** A command's suggestions, built by [build]; `completion {}` suggests nothing. */
fun completion(build: Completion.() -> Unit): Completion = Completion().apply(build)
