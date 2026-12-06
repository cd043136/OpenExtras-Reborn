package dev.cd.openextras_reborn.event.hooks

import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.ChatPacketPostEvent
import dev.cd.openextras_reborn.event.ChatPacketReceivedEvent
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.PacketReceivedEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import dev.cd.openextras_reborn.event.container.ChestSlotDrawEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.container.SlotClickEvent
import dev.cd.openextras_reborn.event.container.SlotDrawEvent
import dev.cd.openextras_reborn.event.container.SlotDrawOverlayEvent
import dev.cd.openextras_reborn.event.container.SlotEvent
import dev.cd.openextras_reborn.event.entity.EntitiesDestroyedEvent
import dev.cd.openextras_reborn.features.dungeons.F7BossFeatures
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.network.protocol.game.ClientboundBundlePacket
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket
import net.minecraft.world.inventory.Slot
import org.slf4j.LoggerFactory

/**
 * Turns incoming packets and container-screen calls into OpenExtras events. Like OpenExtras, the
 * packet hooks run on the network thread, before ([onPacketReadHead]) and after
 * ([onPacketReadPost]) the packet is handed on (most packets are then handled on the main thread
 * later). Bundled packets are looked at one by one.
 *
 * Ported from OpenExtras event.hooks.PacketEventHooks.
 */
object PacketEventHooks {
    private val logger = LoggerFactory.getLogger("OpenExtras Reborn")

    /** Returns true to drop the packet. */
    @JvmStatic
    fun onPacketReadHead(packet: Packet<*>): Boolean {
        if (packet is ClientboundBundlePacket) {
            packet.subPackets().forEach { onPacketReadHead(it) }
            return false
        }
        try {
            val mc = Minecraft.getInstance()
            if (packet is ClientboundSystemChatPacket && mc.player != null) {
                val type: Byte = if (packet.overlay) 2 else 0
                if (EventBus.post(ChatPacketReceivedEvent(type, packet.content))) return true
            }
            if (packet is ClientboundRemoveEntitiesPacket) {
                EventBus.post(EntitiesDestroyedEvent(packet))
            }
            if (packet is ClientboundPlayerInfoUpdatePacket) {
                val actions = packet.actions()
                if (ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER in actions ||
                    ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME in actions
                ) {
                    EventBus.post(TabListUpdateEvent(packet))
                }
            }
            if (packet is ClientboundSetPlayerTeamPacket) {
                ScoreboardUtils.onTeamsPacket(packet)
            }
            if (packet is ClientboundSetDisplayObjectivePacket) {
                LocationTracker.onDisplayScoreboardPacket(packet)
            }
        } catch (e: Exception) {
            logError(e)
        }
        return false
    }

    @JvmStatic
    fun onPacketReadPost(packet: Packet<*>) {
        if (packet is ClientboundBundlePacket) {
            packet.subPackets().forEach { onPacketReadPost(it) }
            return
        }
        try {
            val mc = Minecraft.getInstance()
            val player = mc.player
            if (packet is ClientboundContainerSetSlotPacket && player != null) {
                EventBus.post(SetSlotEvent(packet))
            }
            if (packet is ClientboundOpenScreenPacket && player != null) {
                EventBus.post(OpenWindowEvent(packet))
            }
            if (packet is ClientboundContainerSetContentPacket && player != null) {
                val event = ContainerItemsEvent(mc.gui.screen(), packet.items, packet.containerId)
                if (player.containerMenu.containerId == event.windowId) {
                    EventBus.post(event)
                }
            }
            if (packet is ClientboundSystemChatPacket && player != null) {
                EventBus.post(ChatPacketPostEvent(if (packet.overlay) 2 else 0, packet.content))
            }
            if (LocationTracker.onSkyblock) {
                EventBus.post(PacketReceivedEvent(packet))
            }
            // 1.8.9's mob spawn packet: a dragon spawning is matched to its colour.
            if (packet is ClientboundAddEntityPacket && LocationTracker.onSkyblock) {
                F7BossFeatures.registerDragon(mc.level?.getEntity(packet.id))
            }
        } catch (e: Exception) {
            logError(e)
        }
    }

    /** From the container screen's slot click. Returns true to cancel the click. */
    @JvmStatic
    fun onSlotClick(slot: Slot?, screen: AbstractContainerScreen<*>, slotId: Int, button: Int, clickType: Int): Boolean {
        if (!LocationTracker.onSkyblock) return false
        try {
            if (slot == null || !slot.hasItem() || slot.item.componentsPatch.isEmpty) return false
            return EventBus.post(SlotClickEvent(slot, screen, slotId, button, clickType))
        } catch (e: Exception) {
            if (OerConfig.devMode) logError(e)
        }
        return false
    }

    /**
     * From the container screen's slot drawing: [overlay] is true after the item was drawn (before
     * its decorations), false before. Returns true to skip the rest of the slot.
     */
    @JvmStatic
    fun onDrawSlot(graphics: GuiGraphicsExtractor, slot: Slot?, screen: AbstractContainerScreen<*>, overlay: Boolean): Boolean {
        if (!LocationTracker.onSkyblock) return false
        try {
            if (slot == null || !slot.hasItem() || slot.item.componentsPatch.isEmpty) return false
            val event: SlotEvent = when {
                overlay -> SlotDrawOverlayEvent(slot, screen)
                screen is ContainerScreen -> ChestSlotDrawEvent(slot, screen)
                else -> SlotDrawEvent(slot, screen)
            }
            event.graphics = graphics
            return EventBus.post(event)
        } catch (e: Exception) {
            if (OerConfig.devMode) logError(e)
        }
        return false
    }

    private fun logError(e: Exception) {
        if (OerConfig.showErrorMessage) logger.error("Error in a packet hook", e)
    }
}
