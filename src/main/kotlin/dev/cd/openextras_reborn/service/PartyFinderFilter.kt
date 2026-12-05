package dev.cd.openextras_reborn.service

/**
 * The Party Finder filter: words a party's note must or must not contain, and your own Catacombs
 * and best class level (capped at 50) from the last profile sync.
 *
 * Ported from OpenExtras service.PartyFinderFilter.
 */
object PartyFinderFilter {
    var requiredNoteWords = ""
    var excludedNoteWords = ""
    var catacombsLevel = 0
    var classLevel = 0
}
