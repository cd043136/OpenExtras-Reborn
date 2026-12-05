package dev.cd.openextras_reborn.common.data.waypoint

/**
 * The Treasure Hunter's hints and where each treasure is; every waypoint is named "Treasure".
 *
 * Ported from OpenExtras common.data.waypoint.TreasureHunterLocation.
 */
enum class TreasureHunterLocation(
    val hint: String,
    override val x: Int,
    override val y: Int,
    override val z: Int,
) : Waypoint {
    ONE("In the Mushroom Gorge where blue meets the ceiling and the floor", 209, 42, -522),
    TWO("There is a treasure chest somewhere in a small cave in the Gorge", 256, 70, -491),
    THREE("There is likely a treasure under the wooden bridge in the oasis", 307, 72, -554),
    FOUR("I saw some treasure next to a house in the gorge", 295, 85, -561),
    FIVE("I seem to recall something near the well in the village", 170, 76, -375),
    SIX("I saw some treasure by a cow skull near the village", 143, 77, -401),
    SEVEN("There's this guy who says he has the best sheep in the world.", 392, 84, -366),
    EIGHT("I remember there was a stone pillar made only of cobblestone in the oasis", 118, 65, -408),
    NINE("There was a hay stack with a crop greener than usual around it", 339, 82, -388),
    TEN("Some dirt was kicked up by the water pool in the overgrown Mushroom Cave.", 238, 56, -405),
    ELEVEN("There are some small ruins out in the desert", 317, 101, -472),
    TWELVE("I was at the upper oasis today, I recall seeing something", 189, 77, -463),
    THIRTEEN("Near a melon patch inside a tunnel in the mountain I spotted something", 254, 100, -570),
    FOURTEEN("I spotted something by an odd looking mushroom on one of the ledges", 309, 73, -553),
    FIFTEEN("I was in the desert earlier, and I saw something near a red sand rock", 357, 85, -324),
    SIXTEEN("There's a single piece of tall grass growing in the desert, I saw something there", 283, 76, -363),
    SEVENTEEN("Something caught my eye by the red sand near the bridge over the gorge", 306, 105, -490),
    EIGHTEEN("I found something by a mossy stone pillar in the oasis, you should take a look", 181, 93, -542),
    NINETEEN("I saw something near a farmer's cart, you should check it out", 155, 90, -593),
    TWENTY("I thought I saw something near the smallest stone pillar in the oasis", 94, 65, -450),
    TWENTY_ONE("I was down near the lower oasis yesterday, I think I saw something under the bridge", 142, 70, -448),
    TWENTY_TWO("There's a treasure chest somewhere in a small cave in the gorge", 258, 70, -491),
    TWENTY_THREE("There's a small house in the gorge, I saw some treasure near there", 297, 87, -562),
    TWENTY_FOUR("Down in the glowing Mushroom Cave, there was a weird looking mushroom, check it out", 181, 46, -452),
    TWENTY_FIVE("There's some old stone structures in the Mushroom Gorge, give it a look", 225, 54, -501),
    TWENTY_SIX("Theres this guy who collects animals to experiment on, I think I saw something near his house", 261, 179, -561),
    ;

    override val waypointName: String get() = "Treasure"
}
