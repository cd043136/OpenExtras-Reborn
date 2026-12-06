package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.formattedText
import dev.cd.openextras_reborn.common.util.unformattedText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import net.minecraft.client.Minecraft

/**
 * /reparty: reads the party list (`/pl`), disbands, then invites everyone back, first one player
 * and then the rest at once, hiding the party chatter meanwhile. Outside a party it reuses the
 * last list. It gives up after 300 tick events (the start and the end of a tick both count).
 *
 * Ported from OpenExtras command.RepartyHandler.
 */
object RepartyHandler {
    private val PARTY_MEMBER_PATTERN = Regex("(?:\\S* )?(?<name>\\w+) ●")
    private const val SEPARATOR = "-----------------------------"

    /**
     * Hypixel's messages per language (OerConfig.hypixelLanguage): someone was invited, the party
     * was disbanded, and three ways of saying you are not in a party.
     */
    private val MESSAGES = arrayOf(
        arrayOf("invited", "has disbanded", "You are not in a party right now", "You are not currently in a party", "You are not in a party"),
        arrayOf("t' join", "made th' party disappear", "Nay be ye in a party right now", "Nay be ye in a crew!", "Ye be not in a party right now!"),
        arrayOf("invited", "aufgelöst", "You are not currently in a party", "Du bist im Moment in keiner Party", "Du bist momentan in keiner Party"),
        arrayOf("invitó", "ha disuelto", "Actualmente no estás en una party", "No estás en una party ahora mismo", "No estás en una party en este momento"),
        arrayOf(
            "a invité", "a dissous", "Vous n'êtes pas dans une party actuellement",
            "Vous n'êtes pas dans une party pour le moment", "Vous n'êtes pas dans une party",
        ),
    )

    @Volatile var isRunning = false
        private set
    @Volatile private var readingMemberList = false
    @Volatile private var reinviting = false
    private var members: MutableSet<String> = HashSet()
    private var previousMembers: MutableSet<String> = HashSet()
    private var tickCounter = 0
    @Volatile private var firstInvitee = ""
    @Volatile private var lastInvitee = ""
    @Volatile private var firstInviteSeen = false
    @Volatile private var lastInviteSeen = false
    @Volatile private var disbandSeen = false

    fun start() {
        tickCounter = 0
        members.clear()
        readingMemberList = false
        reinviting = false
        isRunning = true
        disbandSeen = false
        firstInviteSeen = false
        lastInviteSeen = false
        firstInvitee = ""
        lastInvitee = ""
        EventBus.register(this)
        val player = Minecraft.getInstance().player ?: return
        Minecraft.getInstance().execute { player.connection.sendCommand("pl") }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type.toInt() == 2) return
        val text = event.message.unformattedText
        val messages = MESSAGES[OerConfig.hypixelLanguage]
        if (reinviting) {
            if (text.contains(SEPARATOR)) event.isCanceled = true
            if (text.contains("party") && text.contains(messages[0])) {
                event.isCanceled = true
                if (firstInvitee != "" && text.contains(firstInvitee)) {
                    firstInviteSeen = true
                    firstInvitee = ""
                } else if (lastInvitee != "" && text.contains(lastInvitee)) {
                    lastInviteSeen = true
                    lastInvitee = ""
                }
            }
            if (text.contains(messages[0])) event.isCanceled = true
            if (text.contains(messages[1])) {
                event.isCanceled = true
                disbandSeen = true
            }
        }
        if (readingMemberList) {
            if (text.contains(SEPARATOR)) {
                event.isCanceled = true
                readingMemberList = false
            } else if (text.startsWith("Party Leader:") || text.startsWith("Party Moderators:") || text.startsWith("Party Members:")) {
                for (match in PARTY_MEMBER_PATTERN.findAll(text)) {
                    val name = match.groups["name"]!!.value
                    if (!text.startsWith("Party Leader:")) {
                        members.add(name)
                    } else if (name != Minecraft.getInstance().user.name) {
                        // The handler stays registered and times out, as in OpenExtras.
                        ChatUtils.sendError("You are not the party leader! Aborting reparty!")
                        members.clear()
                        previousMembers = members
                        readingMemberList = false
                        isRunning = false
                        return
                    }
                }
                event.isCanceled = true
            }
            return
        }
        if (!isRunning) return
        val formatted = event.message.formattedText
        if (formatted.contains("§6Party Members")) {
            readingMemberList = true
            members.clear()
            event.isCanceled = true
            return
        }
        if (formatted.contains(messages[3]) || formatted.contains(messages[4]) || text.contains(messages[2])) {
            isRunning = false
            readingMemberList = true
            members = previousMembers
            event.isCanceled = true
            ChatUtils.sendInfo("You are not in a party. Reusing last party list.")
            return
        }
        if (text.contains(SEPARATOR) || text.contains("Party") && text.contains(":")) event.isCanceled = true
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        tickCounter++
        if (tickCounter % 5 == 0 && members.isNotEmpty()) Thread(::reinviteMembers).start()
        if (tickCounter <= 300) return
        ChatUtils.sendInfo("Reparty timed out.")
        EventBus.unregister(this)
        isRunning = false
    }

    private fun reinviteMembers() {
        isRunning = false
        val invitees = ArrayList(members)
        if (invitees.isEmpty()) {
            ChatUtils.sendError("Unable to reparty players")
            members.clear()
            previousMembers = members
            return
        }
        previousMembers = HashSet(members)
        members.clear()
        reinviting = true
        try {
            Thread.sleep(250L)
            ChatUtils.queueCommand("/p disband")
            Thread.sleep(300L)
            while (!disbandSeen) Thread.sleep(100L)
            ChatUtils.sendInfo("Attempting to party " + invitees.size + " players")
            ChatUtils.queueCommand("/p " + invitees[0])
            val everyone = ArrayList(invitees)
            firstInvitee = invitees.removeAt(0)
            if (invitees.isEmpty()) {
                reinviting = false
                isRunning = false
                EventBus.unregister(this)
                return
            }
            lastInvitee = invitees[0]
            Thread.sleep(350L)
            while (!firstInviteSeen) Thread.sleep(100L)
            ChatUtils.queueCommand("/p " + invitees.joinToString(" "))
            Thread.sleep(300L)
            while (!lastInviteSeen) Thread.sleep(20L)
            reinviting = false
            say("§a§m-----------------------------")
            ChatUtils.sendInfo("Partied " + (invitees.size + 1) + " players: " + everyone.joinToString(", "))
            say("§a§m-----------------------------")
        } catch (e: Exception) {
            ChatUtils.sendError("Error Caught: $e")
        }
        isRunning = false
        EventBus.unregister(this)
    }

    /** The name with Hypixel rank tags and all whitespace taken out. */
    fun stripRank(name: String): String {
        var text = name
        for (rank in arrayOf("[VIP]", "[VIP+]", "[MVP]", "[MVP+]", "[MVP++]", "[YOUTUBE]", "[BUILD TEAM]", "[HELPER]", "[MOD]", "[ADMIN]")) {
            text = text.replace(rank, "")
        }
        return text.replace(Regex("\\[.*]"), "").replace(Regex("\\s"), "")
    }
}
