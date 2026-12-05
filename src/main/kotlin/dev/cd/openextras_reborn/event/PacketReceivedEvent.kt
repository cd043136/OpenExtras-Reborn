package dev.cd.openextras_reborn.event

import net.minecraft.network.protocol.Packet

/** Any packet read while on SkyBlock. Ported from OpenExtras event.PacketReceivedEvent. */
class PacketReceivedEvent(@JvmField var packet: Packet<*>) : Event()
