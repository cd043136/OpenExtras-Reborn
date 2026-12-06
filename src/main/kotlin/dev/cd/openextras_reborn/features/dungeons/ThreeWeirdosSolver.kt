package dev.cd.openextras_reborn.features.dungeons

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.block.entity.ChestBlockEntity
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.floor

/**
 * Three Weirdos: the NPC whose line matches one of the true statements has the reward; its chest
 * (next to it) is highlighted.
 *
 * Ported from OpenExtras features.dungeons.ThreeWeirdosSolver.
 */
class ThreeWeirdosSolver : PuzzleSolver() {
    /** The chest to open, drawn in a different colour. */
    var correctChest: ChestBlockEntity? = null
        private set
    private var correctNpc: Entity? = null
    private var correctNpcName = ""

    override val name = "Three Weirdos"
    override val roomKey = "-60,-96"

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type.toInt() == 2) return
        val cleanText = Utils.stripFormatting(TextCompat.formattedText(event.message))
        if (NPC_MESSAGE_PATTERN.matcher(cleanText).find()) {
            startTimer()
            for (answer in ANSWERS) {
                if (!cleanText.matches(Regex(answer))) continue
                correctNpcName = cleanText.split("[NPC]")[1].split(":")[0].trim()
                ChatUtils.addMessage(OpenExtrasReborn.CHAT_PREFIX + correctNpcName + " has the blessing")
                mc.player?.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.7f)
            }
        }
        val solved = SOLVED_PATTERN.matcher(cleanText)
        if (!solved.find()) return
        if (solved.group("player") == mc.player?.name?.string) markSolved()
        correctChest = null
        correctNpc = null
        correctNpcName = ""
    }

    @SubscribeEvent
    override fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val level = mc.level ?: return
        if (correctNpcName == "") {
            correctNpc = null
            correctChest = null
            return
        }
        val npc = correctNpc
        if (npc == null) {
            for (entity in level.entitiesForRendering()) {
                if (entity is ArmorStand && entity.hasCustomName() && Utils.stripFormatting(entity.name.legacyText) == correctNpcName) {
                    correctNpc = entity
                }
            }
            return
        }
        if (correctChest != null) return
        val npcX = floor(npc.x).toInt()
        val npcY = npc.y.toInt()
        val npcZ = floor(npc.z).toInt()
        for (blockEntity in loadedBlockEntities()) {
            if (blockEntity !is ChestBlockEntity) continue
            val pos = blockEntity.blockPos
            if (pos.y != npcY) continue
            if (abs(npcX - pos.x) + abs(npcZ - pos.z) == 1) correctChest = blockEntity
        }
    }

    override fun reset() {
        correctNpcName = ""
        correctNpc = null
    }

    override fun disable() {
        if (!isActive) return
        super.disable()
        reset()
    }

    private companion object {
        /**
         * The true statements, as regexes. OpenExtras's list was empty (no NPC was ever picked);
         * these are the six known ones.
         */
        val ANSWERS: Array<String> = arrayOf(
            "The reward is not in my chest!",
            "At least one of them is lying, and the reward is not in",
            "My chest doesn't have the reward. We are all telling the truth",
            "My chest has the reward and I'm telling the truth",
            "The reward isn't in any of our chests",
            "Both of them are telling the truth.",
        ).map { "^\\[NPC] \\w+: " + Pattern.quote(it) + ".*" }.toTypedArray()
        val SOLVED_PATTERN: Pattern = Pattern.compile("^PUZZLE SOLVED! (?<player>\\w+) wasn't fooled by \\w+! Good job!")
        val NPC_MESSAGE_PATTERN: Pattern = Pattern.compile("^\\[NPC] \\w+:")
    }
}
