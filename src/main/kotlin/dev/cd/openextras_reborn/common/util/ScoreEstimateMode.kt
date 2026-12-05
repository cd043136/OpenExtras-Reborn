package dev.cd.openextras_reborn.common.util

/** How the dungeon score estimate counts. Ported from OpenExtras common.util.ScoreEstimateMode. */
internal enum class ScoreEstimateMode {
    ATMOST,
    APPROX,
    EXACT,
    MIMIC,
}
