package dev.cd.openextras_reborn.common.util

/** An enum with a display name. Ported from OpenExtras common.util.NamedEnum. */
interface NamedEnum {
    fun getDisplayName(): String

    companion object {
        /** The entry whose display name is most similar to [text] (above 0.7), or null. */
        @JvmStatic
        fun <T : NamedEnum> findClosestMatch(entries: Array<T>, text: String): T? {
            var best = 0.0
            var match: T? = null
            for (entry in entries) {
                val similarity = JaroWinklerSimilarity.similarity(text, entry.getDisplayName())
                if (similarity > 0.7 && similarity > best) {
                    best = similarity
                    match = entry
                }
            }
            return match
        }
    }
}
