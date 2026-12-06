package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import java.util.regex.Pattern
import kotlin.math.floor

/**
 * Quiz (Oruo the Omniscient): the answer to each question, told in chat and highlighted in the
 * answer's chat line.
 *
 * Ported from OpenExtras features.dungeons.QuizSolver.
 */
class QuizSolver : PuzzleSolver() {
    /** The correct answer's text, highlighted wherever chat draws it; "" if none. */
    var currentQuestion = ""
        private set

    /** The answer to look for in the next ⓐ/ⓑ/ⓒ lines; several are separated by `*`. */
    private var correctAnswer = ""

    override val name = "Quiz"
    override val roomKey = "-60,-600"

    override fun reset() {
    }

    @SubscribeEvent
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type.toInt() == 2) return
        val text = TextCompat.unformattedText(event.message)
        val formatted = TextCompat.formattedText(event.message)
        if (text.contains("?")) {
            for (question in QUIZ_QUESTIONS) {
                if (text.contains(question)) correctAnswer = getAnswer(text)
            }
        }
        if (correctAnswer != "") {
            // An answer line (ⓐ, ⓑ or ⓒ) with the answer in it is the one to highlight.
            for (letter in ANSWER_LETTERS) {
                if (text.indexOf(letter) == -1) continue
                val answers = if (correctAnswer.contains("*")) correctAnswer.split("*") else listOf(correctAnswer)
                if (answers.any { text.contains(it) }) {
                    currentQuestion = Utils.stripFormatting(formatted.split("§a", limit = 2)[1])
                    correctAnswer = ""
                }
            }
        }
        if (text == "[STATUE] Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.") {
            startTimer()
        }
        val matcher = QUESTION_PATTERN.matcher(text)
        if (matcher.find()) {
            currentQuestion = ""
            if (matcher.group("player") == mc.player?.name?.string) markSolved()
        } else if (text.matches(FAIL_REGEX)) {
            currentQuestion = ""
        }
    }

    /** The answer to the question in [question], said in chat. */
    private fun getAnswer(question: String): String {
        val text = Utils.stripFormatting(question)
        when {
            text.contains("How many Fairy Souls are there in") -> {
                val island = text.split("in ", limit = 2)[1].trim().split("?")[0].trim()
                val souls = FAIRY_SOULS_BY_ISLAND[island] ?: run {
                    ChatUtils.addMessage("§cUnknown Location")
                    return ""
                }
                ChatUtils.addMessage("§bThere are §c$souls §bsouls in $island")
                return "$souls Fairy Souls"
            }
            text.contains("What is the status of") -> {
                val player = text.split("of")[1].trim().split("?")[0].trim()
                val status = STATUS_ANSWERS[player] ?: run {
                    ChatUtils.addMessage("§cUnknown Type")
                    return ""
                }
                ChatUtils.addMessage("§b$player is a §c$status")
                return status
            }
            text.contains("What is the name of the Painter in the Hub?") -> return answer("Marco", "§cMarco §bis the name of the Painter")
            text.contains("How many unique minions are there?") ->
                return answer(UNIQUE_MINIONS.toString(), "§bThere are §c$UNIQUE_MINIONS §bunique minions")
            text.contains("What is the name of the person that upgrades pets?") -> return answer("Kat", "§cKat §bupgrades pets")
            text.contains("Which brother is on the Spider's Den?") -> return answer("Rick", "§cRick §bis on the Spider's Den")
            text.contains("What is the name of the lady of the Nether") -> return answer("Elle", "§cElle §bis the lady of the Nether")
            text.contains("How many total Fairy Souls are there?") ->
                return answer(TOTAL_FAIRY_SOULS.toString(), "§bThere are §c$TOTAL_FAIRY_SOULS §btotal Fairy Souls")
            text.contains("What SkyBlock year is it?") -> return answer(skyblockYear().toString(), "§bIt is Year: §c" + skyblockYear())
            text.contains("Which of these monsters only spawns at night?") ->
                return answer("Ghast*Zombie Villager", "§cGhasts and Zombie Villagers §bspawn at night")
            text.contains("Which of these enemies does not spawn in the Spider's Den?") -> return answer(
                "Zombie Spider*Cave Spider*Dashing Spooder*Wither Skeleton*Broodfather",
                "§cZombie Spider, Cave Spider, Dashing Spooder, Wither Skeleton, and Broodfather §bdo not spawn in Spider's Den",
            )
            text.contains("Which villager in the Village gives you a Rogue Sword?") -> return answer("Jamie", "§cJamie §bgives the Rogue Sword")
            text.contains("Which of these is not a dragon in The End?") -> return answer(
                "Zoomer Dragon*Weak Dragon*Stonk Dragon*Holy Dragon*Boomer Dragon*Elder Dragon*Stable Dragon*Older Dragon*Booger Dragon*Professor Dragon",
                "§cZoomer Dragon, Weak Dragon, Stonk Dragon, Holy Dragon, Boomer Dragon, Elder Dragon, Stable Dragon, Older Dragon, Booger Dragon, Professor Dragon",
            )
        }
        return ""
    }

    private fun answer(answer: String, message: String): String {
        ChatUtils.addMessage(message)
        return answer
    }

    private fun skyblockYear(): Int = floor((System.currentTimeMillis() - 107700000L) / 4.464E8).toInt() - 3494

    private companion object {
        /**
         * Fairy souls per island and each character's status. Both were empty in OpenExtras (those
         * questions always said "Unknown Location" / "Unknown Type"), and its totals (228 souls,
         * 55 minions) were out of date; these are the current answers.
         */
        val FAIRY_SOULS_BY_ISLAND = hashMapOf(
            "Spider's Den" to "19", "Spiders Den" to "19", "The End" to "12", "The Farming Islands" to "20",
            "Crimson Isle" to "29", "The Park" to "12", "Jerry's Workshop" to "5", "Hub" to "80", "The Hub" to "80",
            "Deep Caverns" to "21", "Gold Mine" to "12", "Dungeon Hub" to "7",
        )
        val STATUS_ANSWERS = hashMapOf(
            "The Watcher" to "Stalker", "Bonzo" to "New Necromancer", "Scarf" to "Apprentice Necromancer",
            "The Professor" to "Professor", "Thorn" to "Shaman Necromancer", "Livid" to "Master Necromancer",
            "Sadan" to "Necromancer Lord", "Maxor, Storm, Goldor, and Necron" to "The Wither Lords",
        )
        const val TOTAL_FAIRY_SOULS = 266
        const val UNIQUE_MINIONS = 60
        val QUESTION_PATTERN: Pattern = Pattern.compile("\\[STATUE] Oruo the Omniscient: (?<player>\\w+) answered the final question correctly!")
        val FAIL_REGEX = Regex("^\\[STATUE] Oruo the Omniscient: \\w+ chose the wrong answer! I shall never forget this moment of misrememberance\\.")
        val QUIZ_QUESTIONS = arrayOf(
            "How many Fairy Souls are there in",
            "What is the status of",
            "What is the name of the Painter in the Hub?",
            "How many unique minions are there?",
            "What is the name of the person that upgrades pets?",
            "Which brother is on the Spider's Den?",
            "What is the name of the lady of the Nether",
            "How many total Fairy Souls are there?",
            "What SkyBlock year is it?",
            "Which of these monsters only spawns at night?",
            "Which of these enemies does not spawn in the Spider's Den?",
            "Which villager in the Village gives you a Rogue Sword?",
            "Which of these is not a dragon in The End?",
        )
        val ANSWER_LETTERS = charArrayOf('ⓐ', 'ⓑ', 'ⓒ')
    }
}
