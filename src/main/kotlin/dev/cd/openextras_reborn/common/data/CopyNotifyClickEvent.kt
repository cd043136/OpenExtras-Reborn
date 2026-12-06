package dev.cd.openextras_reborn.common.data

/**
 * A chat click that copies [payload] to the clipboard (through `/copynotify`).
 *
 * OpenExtras ran a bare `/copynotify` and set [lastCopiedText] when the game read the click's
 * value, i.e. on the click itself. A 26.3 click event can't hook that read, so the click runs
 * `/copynotify copy <id>` instead, which copies this payload the same way.
 * TODO(port): check in game that clicking runs the client command without a confirmation screen.
 *
 * Ported from OpenExtras common.data.CopyNotifyClickEvent.
 */
class CopyNotifyClickEvent(payload: String) : TrackedClickEvent("$COPY_NOTIFY_COMMAND $COPY_ARGUMENT $nextId", payload) {
    init {
        lastCopiedText = payload
    }

    companion object {
        var lastCopiedText: String? = null

        /** Tells `/copynotify` to copy without Ctrl held (a bare id is a chat message's Ctrl-click copy). */
        const val COPY_ARGUMENT = "copy"

        private const val COPY_NOTIFY_COMMAND = "/copynotify"
    }
}
