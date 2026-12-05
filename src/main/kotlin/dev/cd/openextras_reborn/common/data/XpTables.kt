package dev.cd.openextras_reborn.common.data

/**
 * SkyBlock's cumulative XP tables.
 *
 * OpenExtras kept these on HypixelApi. Its catacombs table was built in; the skill table came from
 * its own server at login, which the port no longer contacts, so SkyBlock's public skill table is
 * built in here instead (user's decision).
 */
object XpTables {
    /** Total skill XP for levels 0-60. */
    val SKILL = intArrayOf(
        0, 50, 175, 375, 675, 1175, 1925, 2925, 4425, 6425, 9925, 14925, 22425, 32425, 47425, 67425, 97425,
        147425, 222425, 322425, 522425, 822425, 1222425, 1722425, 2322425, 3022425, 3822425, 4722425, 5722425,
        6822425, 8022425, 9322425, 10722425, 12222425, 13822425, 15522425, 17322425, 19222425, 21222425,
        23322425, 25522425, 27822425, 30222425, 32722425, 35322425, 38072425, 40972425, 44072425, 47472425,
        51172425, 55172425, 59472425, 64072425, 68972425, 74172425, 79672425, 85472425, 91572425, 97972425,
        104672425, 111672425,
    )

    /** Total Catacombs XP for levels 1-51 (index 0 is level 1). */
    val CATACOMBS = longArrayOf(
        50L, 125L, 235L, 395L, 625L, 955L, 1425L, 2095L, 3045L, 4385L, 6275L, 8940L, 12700L, 17960L, 25340L,
        35640L, 50040L, 70040L, 97640L, 135640L, 188140L, 259640L, 356640L, 488640L, 668640L, 911640L,
        1239640L, 1684640L, 2284640L, 3084640L, 4149640L, 5559640L, 7459640L, 9959640L, 13259640L, 17559640L,
        23159640L, 30359640L, 39559640L, 51559640L, 66559640L, 85559640L, 109559640L, 139559640L, 177559640L,
        225559640L, 285559640L, 360559640L, 453559640L, 569809640L, 769809640L,
    )

    /**
     * The Catacombs level with its progress, cut to 3 decimals. Past level 51 every 200M XP is one
     * more level's worth of progress on top of 51.
     */
    fun xpToCatacombsLevel(xp: Double): Double {
        var level = 0
        for (threshold in CATACOMBS) {
            if (xp < threshold) break
            level++
        }
        if (level == 0) return xp / CATACOMBS[0]
        val progress = if (level > 50) {
            (((xp - CATACOMBS[CATACOMBS.size - 1]) / 2.0E8) * 1000.0).toInt() / 1000.0
        } else {
            ((xp - CATACOMBS[level - 1]) / (CATACOMBS[level] - CATACOMBS[level - 1]) * 1000.0).toInt() / 1000.0
        }
        return level + progress
    }
}
