package dev.cd.openextras_reborn.common.data.waypoint

/** Spider's Den relics ("Relic") and a few named spots. Ported from OpenExtras common.data.waypoint.SpiderRelic. */
enum class SpiderRelic(
    override val waypointName: String,
    override val x: Int,
    override val y: Int,
    override val z: Int,
) : Waypoint {
    ONE(-382, 88, -225),
    TWO(-188, 79, -346),
    THREE(-274, 99, -176),
    FOUR(-296, 36, -268),
    FIVE(-348, 64, -202),
    SIX(-370, 88, -242),
    SEVEN(-354, 72, -285),
    EIGHT(-301, 70, -316),
    NINE(-204, 62, -301),
    TEN(-181, 50, -252),
    ELEVEN(-234, 50, -237),
    TWELVE(-355, 85, -211),
    THIRTEEN(-300, 49, -218),
    FOURTEEN(-282, 48, -234),
    FIFTEEN(-298, 50, -254),
    SIXTEEN(-273, 63, -272),
    SEVENTEEN(-252, 56, -279),
    EIGHTEEN(-270, 47, -291),
    NINETEEN(-340, 88, -221),
    TWENTY(-311, 68, -249),
    TWENTY_ONE(-311, 57, -248),
    TWENTY_TWO(-342, 122, -253),
    TWENTY_THREE(-145, 82, -335),
    TWENTY_FOUR(-317, 68, -271),
    TWENTY_FIVE(-326, 49, -236),
    TWENTY_SIX(-215, 58, -302),
    TWENTY_SEVEN(-178, 135, -297),
    TWENTY_EIGHT(-225, 70, -314),
    BRAMASS_BEASTSLAYER("Beastslayer", -272, 112, -197),
    GRANDMA_WOLF("Grandma,Shaggy", -282, 121, -191),
    ARCHAEOLOGIST("Archaeologist", -361, 110, -290),
    ALTAR("Altar", -283, 48, -179),
    ;

    constructor(x: Int, y: Int, z: Int) : this("Relic", x, y, z)
}
