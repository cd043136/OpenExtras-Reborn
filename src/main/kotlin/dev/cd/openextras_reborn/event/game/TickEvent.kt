package dev.cd.openextras_reborn.event.game

import dev.cd.openextras_reborn.event.Event

/** Forge's tick events, posted from Fabric's client tick callbacks. */
open class TickEvent(@JvmField val phase: Phase) : Event() {
    enum class Phase { START, END }

    /** Posted at the start and the end of every client tick. */
    class ClientTickEvent(phase: Phase) : TickEvent(phase)
}
