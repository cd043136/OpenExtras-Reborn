package dev.cd.openextras_reborn.event.hooks

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.cosmetics.CosmeticsScreen
import dev.cd.openextras_reborn.config.gui.settings.ToggleableKeyValueListEditorScreen
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.service.CustomNameData
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import java.util.regex.Pattern

/**
 * Text as it is drawn: the Quiz question highlighted, coloured player names (the player's own
 * from the cosmetics screen, and the ones set for others) and the Visual Words replacements.
 *
 * 1.8.9 changed the string the font renderer drew, not the one it measured, so widths stay those
 * of the original text, as in OpenExtras.
 *
 * Ported from OpenExtras render.MixinFontRenderer.
 */
object FontHooks {
    private fun anyActive(): Boolean =
        DungeonFeatures.quizSolver.currentQuestion.isNotEmpty() ||
            OerConfig.showOwnCustomColor && !CustomNameData.ownCustomName.isNullOrEmpty() ||
            OerConfig.customColorNames ||
            OerConfig.modifyVisualWords

    @JvmStatic
    fun transform(text: String?): String? {
        if (text == null || !anyActive()) return text
        return apply(text)
    }

    @JvmStatic
    fun transform(text: FormattedCharSequence): FormattedCharSequence {
        if (!anyActive()) return text
        val legacy = legacyText(text)
        val result = apply(legacy)
        return if (result == legacy) text else TextCompat.fromLegacy(result).visualOrderText
    }

    private fun apply(original: String): String {
        var text = original
        val question = DungeonFeatures.quizSolver.currentQuestion
        if (question.isNotEmpty() && text.contains(question)) {
            return text.replace(question, "§4§l$question§r§b")
        }
        val screen = Minecraft.getInstance().gui.screen()
        if (screen is CosmeticsScreen) return text
        val username = OpenExtrasReborn.username
        val own = CustomNameData.ownCustomName
        if (OerConfig.showOwnCustomColor && !own.isNullOrEmpty() && username.isNotEmpty() && text.contains(username)) {
            text = replacePrefix(text, username, own)
        }
        if (OerConfig.customColorNames && text.length > 2) {
            try {
                val entries = if (!OerConfig.showAllCustomColors) CustomNameData.customNameOverrides else CustomNameData.customNames
                for ((name, color) in entries) {
                    if (color.isNotEmpty() && text.contains(name)) return replacePrefix(text, name, color)
                }
            } catch (_: ConcurrentModificationException) {
            }
        }
        if (OerConfig.modifyVisualWords && screen !is ToggleableKeyValueListEditorScreen) {
            for (word in OerConfig.visualWords) {
                if (word.isEnabled) text = text.replace(word.key.replace("&", "§"), (word.value ?: "").replace("&", "§"))
            }
        }
        return text
    }

    /**
     * Puts colour code [code] before each whole-word [name], then the colour that came before
     * the name (or §r).
     */
    private fun replacePrefix(text: String, name: String, code: String): String {
        val target = "(?:(?:\\u00a7[0-9a-fbr])\\B(?:(?i)$name)\\b)|(?:\\u00a7[rb](?i)$name\\u00a7r)|\\b(?i)$name\\b"
        val matcher = Pattern.compile("(?:.*\\B(?:(?<color>\\u00a7[0-9a-fbr])(?i)$name)\\b.*)").matcher(text)
        return if (matcher.matches()) {
            text.replace(Regex(target), java.util.regex.Matcher.quoteReplacement("§$code$name" + matcher.group("color")))
        } else {
            text.replace(Regex(target), java.util.regex.Matcher.quoteReplacement("§$code$name§r"))
        }
    }

    /** A drawn line as a `§` string: each style's codes ahead of its text. */
    @JvmStatic
    fun legacyText(sequence: FormattedCharSequence): String {
        val sb = StringBuilder()
        var current: Style? = null
        sequence.accept { _, style, codePoint ->
            if (style != current) {
                if (current != null) sb.append("§r")
                sb.append(TextCompat.formattingCode(style))
                current = style
            }
            sb.appendCodePoint(codePoint)
            true
        }
        return sb.toString()
    }
}
