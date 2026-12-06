package dev.cd.openextras_reborn.service

/**
 * Coloured names: the colour code each player name is drawn with ([customNames]; the player's own
 * comes from the cosmetics screen), the ones currently in chat ([customNameOverrides], refreshed on
 * joining a world), and the extra tooltip lines set with `/templore`, by item UUID.
 *
 * Ported from OpenExtras service.CustomNameData.
 */
object CustomNameData {
    val customNames = HashMap<String, String>()
    val customNameOverrides = HashMap<String, String>()
    var ownCustomName: String? = null
    val tempLores = HashMap<String, List<String>>()
    var lastRankFetchTime = System.currentTimeMillis()
}
