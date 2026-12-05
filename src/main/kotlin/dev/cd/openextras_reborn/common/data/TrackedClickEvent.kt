package dev.cd.openextras_reborn.common.data

import net.minecraft.network.chat.ClickEvent

/**
 * A chat click that runs [command] and remembers a [payload] under a running [id]
 * (`/copynotify <id>` copies `PAYLOADS[id]`).
 *
 * OpenExtras subclassed 1.8.9's `ClickEvent` (always a RUN_COMMAND click). 26.3's click events
 * are records, so this holds the [clickEvent] to put in a style instead.
 *
 * Ported from OpenExtras common.data.TrackedClickEvent.
 */
open class TrackedClickEvent(command: String, var payload: String) {
    var id: Int

    val clickEvent: ClickEvent = ClickEvent.RunCommand(command.removePrefix("/"))

    init {
        PAYLOADS.add(payload)
        id = nextId++
    }

    companion object {
        var nextId = 0

        var PAYLOADS: MutableList<String> = ArrayList()
    }
}
