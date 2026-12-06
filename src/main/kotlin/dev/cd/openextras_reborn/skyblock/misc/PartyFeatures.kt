package dev.cd.openextras_reborn.skyblock.misc

import dev.cd.openextras_reborn.command.RepartyHandler
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.features.MiscFeatures2
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.client.Minecraft
import java.util.LinkedList
import java.util.Queue
import java.util.regex.Pattern

/**
 * Party automation: accepts invites (Auto Join Party, filtered by the rejoin list or the leader
 * who last disbanded), reparties after a dungeon (Auto Reparty), and stops power orbs being
 * placed less than 5 seconds apart. Chat commands wait in [commandQueue] and go out one per
 * second, starting a second after joining a world.
 *
 * Ported from OpenExtras skyblock.misc.PartyFeatures.
 */
object PartyFeatures : SlowTickListener {
    /** One per Hypixel language (OerConfig.hypixelLanguage). */
    private val PARTY_INVITE_PATTERNS = arrayOf(
        Pattern.compile("(?<name>.*) has invited you to join (?:their|.*) party!"),
        Pattern.compile("(?<name>.*) has invited ye t' join (?:thar|.*) party!"),
        Pattern.compile("(?<name>.*) hat dich zu seiner Party eingeladen!"),
        Pattern.compile("¡(?<name>.*) te ha invitado a unirte a su party"),
        Pattern.compile("(?<name>.*) vous a invité à rejoindre leur party!"),
    )
    private val GUILD_PARTY_INVITE_PATTERN = Pattern.compile("(?<name>.*) has invited all members of .* to their party!")
    private val PARTY_DISBAND_PATTERNS = arrayOf(
        Pattern.compile("(?<name>.*) has disbanded the party!"),
        Pattern.compile("(?<name>.*) made th' party disappear!"),
        Pattern.compile("(?<name>.*) hat die Party aufgelöst!"),
        Pattern.compile("¡(?<name>.*) ha disuelto la party"),
        Pattern.compile("(?<name>.*) a dissous la party!"),
    )
    private val PARTY_LEFT_MESSAGES = arrayOf(
        "You left the party.", "Ye abandoned ship.", "Du hast die Party verlassen.", "Has abandonado la party", "Vous avez quitté la party.",
    )

    val commandQueue: Queue<String> = LinkedList()
    private var lastDisbandTime = -1L
    private var lastDisbandedLeader: String? = null
    private var lastOrbPlaceTime = -1L

    init {
        TickDispatcher.register(this)
    }

    @SubscribeEvent
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!OerConfig.preventOrbPlacement) return
        val heldItem = Minecraft.getInstance().player?.mainHandItem ?: return
        if (heldItem.isEmpty || !Utils.getSkyblockId(heldItem).contains("POWER_ORB")) return
        val now = System.currentTimeMillis()
        if (now - lastOrbPlaceTime < 5000L) {
            ChatUtils.sendInfo("You have been stopped from overplacing an orb.")
            event.isCanceled = true
        } else {
            lastOrbPlaceTime = now
        }
    }

    @SubscribeEvent
    fun onChatReceived(event: ClientChatReceivedEvent) {
        if (event.type == 2.toByte()) return
        val text = TextCompat.formattedText(event.message)
        if (text.contains(":")) return
        val cleanText = Utils.stripFormatting(text)
        if (cleanText.contains("EXTRA STATS") && OerConfig.autoReparty) {
            RepartyHandler.start()
        } else if (OerConfig.autoJoinParty) {
            val matcher = PARTY_INVITE_PATTERNS[OerConfig.hypixelLanguage].matcher(cleanText)
            if (matcher.find()) {
                val name = RepartyHandler.stripRank(matcher.group("name"))
                val accept = when (OerConfig.partyRejoinFilter) {
                    0 -> true
                    1 -> name.lowercase() in OerConfig.autoRejoinList
                    2 -> name.lowercase() !in OerConfig.autoRejoinList
                    3 -> lastDisbandedLeader == name && System.currentTimeMillis() - lastDisbandTime < 60000L
                    else -> false
                }
                if (accept) commandQueue.add("/p accept $name")
            }
        }
        if (OerConfig.autoJoinParty && OerConfig.guildPartyJoin != 0) {
            val matcher = GUILD_PARTY_INVITE_PATTERN.matcher(cleanText)
            if (matcher.find()) {
                val name = RepartyHandler.stripRank(matcher.group("name"))
                val accept = when (OerConfig.guildPartyJoin) {
                    1 -> true
                    2 -> name.lowercase() in OerConfig.autoRejoinList
                    3 -> name.lowercase() !in OerConfig.autoRejoinList
                    else -> false
                }
                if (accept) commandQueue.add("/p accept $name")
            }
        }
        if (OerConfig.partyRejoinFilter == 3) {
            val matcher = PARTY_DISBAND_PATTERNS[OerConfig.hypixelLanguage].matcher(cleanText)
            if (matcher.find()) {
                lastDisbandedLeader = RepartyHandler.stripRank(matcher.group("name"))
                lastDisbandTime = System.currentTimeMillis()
            } else if (cleanText.contains(PARTY_LEFT_MESSAGES[OerConfig.hypixelLanguage])) {
                lastDisbandedLeader = null
            }
        }
    }

    override fun onTick() {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (mc.level == null || System.currentTimeMillis() - MiscFeatures2.lastWorldJoinTime < 1000L) return
        val message = commandQueue.poll() ?: return
        if (message.startsWith("/")) player.connection.sendCommand(message.substring(1)) else player.connection.sendChat(message)
    }
}
