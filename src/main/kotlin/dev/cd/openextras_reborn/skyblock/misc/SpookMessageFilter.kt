package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.ChatPacketReceivedEvent
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import java.util.regex.Pattern
import kotlin.math.abs

/**
 * Hide Spook Messages: the Great Spook's fake messages. The reveals are hidden; fake bad news
 * (op, deleted items, deaths) is held back for 7 seconds and dropped if a reveal comes; the fake
 * profile deletion countdown, fake guild kick and fake friend request are hidden; and the pling
 * that comes with a spook is muted.
 *
 * Ported from OpenExtras skyblock.misc.SpookMessageFilter.
 */
object SpookMessageFilter : TickListener {
    private val SPOOK_REVEAL_MESSAGES = setOf(
        "Your profile is fine! This was just an evil troll :)",
        "Only kidding! We won't give you op ;)",
        "Just kidding! All your coins are fine, this was just a big mean troll :)",
        "You're fine! Nothing changed with your guild status! :)",
        "Sorry, its just a spook bro. :)",
        "All your coins are fine, this was just a big mean spook :)",
        "JK! Your items are fine. This was just a big spook :)",
        "Your profile is fine! This was just an evil spook :)",
    )
    private val SPOOK_REVEAL_PATTERNS = listOf(
        Pattern.compile("^JK! Your .* is fine. This was just a big mean troll :\\)$"),
        Pattern.compile("^.+ spooked you!$"),
        Pattern.compile("^You just got spooked! .* is the culprit!$"),
    )
    private val FAKE_ITEM_DELETE_PATTERN = Pattern.compile("^You had a blacklisted .*in your inventory, we had to delete it! Sorry!$")
    private val FAKE_GUILD_KICK_PATTERN = Pattern.compile("^You were kicked from your guild with reason '.+'$")
    private const val FRIEND_REQUEST_RULE = "▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬"
    private const val FAKE_FRIEND_REQUEST = "Friend request from [PIG+++] Technoblade"
    private val FAKE_DEATH_PATTERN = Pattern.compile("^You died and lost .* coins!$")
    private val COUNTDOWN_LINES = setOf("1", "2", "3", "4", "5", "...")

    /** Held messages and when they arrived. */
    private val heldMessages = LinkedHashMap<Component, Long>()
    private var inFakeProfileDelete = false
    private var lastRealDeathTime = -1L
    private var lastSpookTime = -1L
    private var removedFakeKick = false

    init {
        TickDispatcher.register(this)
    }

    /** A reveal: the held messages were fake and are dropped. */
    private fun markSpook() {
        lastSpookTime = System.currentTimeMillis()
        heldMessages.clear()
    }

    private fun holdMessage(event: ChatPacketReceivedEvent) {
        event.isCanceled = true
        heldMessages[event.message] = System.currentTimeMillis()
    }

    /** Whether the newest chat line is the friend request's top rule; if so it is taken out. */
    private fun removeFriendRequestRule(): Boolean {
        val messages = Minecraft.getInstance().gui.hud.chat.allMessages
        if (messages.isEmpty() || messages[0].content().string != FRIEND_REQUEST_RULE) return false
        ChatUtils.removeNewestLine()
        return true
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.hideSpookMessages || event.type == 2.toByte()) return
        val cleanText = Utils.stripFormatting(TextCompat.formattedText(event.message))
        if (FAKE_GUILD_KICK_PATTERN.matcher(cleanText).find() && removeFriendRequestRule()) {
            removedFakeKick = true
            event.isCanceled = true
        }
        if (cleanText == FAKE_FRIEND_REQUEST) {
            if (removeFriendRequestRule()) {
                event.isCanceled = true
                removedFakeKick = true
            }
        } else if (removedFakeKick) {
            // Everything up to the closing rule.
            if (cleanText == FRIEND_REQUEST_RULE) removedFakeKick = false
            event.isCanceled = true
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onChatPacketReceived(event: ChatPacketReceivedEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.hideSpookMessages) return
        val cleanText = Utils.stripFormatting(TextCompat.formattedText(event.message))
        if (cleanText in SPOOK_REVEAL_MESSAGES || SPOOK_REVEAL_PATTERNS.any { it.matcher(cleanText).find() }) {
            event.isCanceled = true
            markSpook()
        }
        if (cleanText == "You are now op!") holdMessage(event)
        if (FAKE_ITEM_DELETE_PATTERN.matcher(cleanText).find()) holdMessage(event)
        when {
            cleanText == "DO YOU REALLY WANT TO DELETE YOUR CURRENT PROFILE?" -> event.isCanceled = true
            cleanText == "It will delete in 10 seconds..." -> {
                event.isCanceled = true
                inFakeProfileDelete = true
            }
            inFakeProfileDelete && cleanText in COUNTDOWN_LINES -> {
                if (cleanText == "...") inFakeProfileDelete = false
                event.isCanceled = true
            }
        }
        if (cleanText.startsWith(" ☠ You")) {
            lastRealDeathTime = System.currentTimeMillis()
        } else if (System.currentTimeMillis() - lastRealDeathTime > 100L && cleanText.contains("died") && FAKE_DEATH_PATTERN.matcher(cleanText).find()) {
            holdMessage(event)
        }
    }

    /** Held messages no reveal followed within 7 seconds were real after all. */
    override fun onTick() {
        if (heldMessages.isEmpty()) return
        val now = System.currentTimeMillis()
        val iterator = heldMessages.entries.iterator()
        while (iterator.hasNext()) {
            val (message, time) = iterator.next()
            if (now - time > 7000L) {
                ChatUtils.displayMessage(message)
                iterator.remove()
            }
        }
    }

    @SubscribeEvent
    fun onPlaySound(event: PlaySoundEvent) {
        if (!OerConfig.hideSpookMessages) return
        if ((abs(System.currentTimeMillis() - lastSpookTime) < 300L || heldMessages.isNotEmpty()) &&
            event.soundName == "block.note_block.pling" && event.sound.pitch == 2.0f && event.sound.volume == 1.0f
        ) {
            event.isCanceled = true
        }
    }
}
