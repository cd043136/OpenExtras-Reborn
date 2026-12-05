package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event
import net.minecraft.client.multiplayer.ClientLevel

/** Forge's world events for the client level. */
open class WorldEvent(@JvmField val world: ClientLevel) : Event() {
    /** A new client level is in use (joining a server, changing worlds). */
    class Load(world: ClientLevel) : WorldEvent(world)

    /** The client level is being left. */
    class Unload(world: ClientLevel) : WorldEvent(world)
}
