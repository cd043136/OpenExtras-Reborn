package dev.cd.openextras_reborn.service

import dev.cd.openextras_reborn.common.data.CompactToolCounter
import dev.cd.openextras_reborn.common.data.MiningEventsTracker

/**
 * Mining state shared by the mining features: Compact counters by tool UUID, the timers from the
 * commission menu (end time → item name), the mining event tracker, and which Crystal Hollows
 * crystals were found (Jungle Temple, Mines of Divan, Lost Precursor City, Khazad-dûm, Fairy Grotto,
 * Goblin Queen's Den).
 *
 * Ported from OpenExtras service.MiningData.
 */
object MiningData {
    val toolCounters: MutableMap<String, CompactToolCounter> = HashMap()
    val timers: MutableMap<Long, String> = HashMap()
    val currentCommission = MiningEventsTracker()
    val crystalsFound = BooleanArray(6)
}
