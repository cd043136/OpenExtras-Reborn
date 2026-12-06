package dev.cd.openextras_reborn.common.render

/**
 * Extra values the mod keeps on every entity render state, filled in while the state is extracted
 * and read back when the entity is drawn.
 */
interface OerEntityRenderState {
    /** Multiplied into the entity model's colour: `-1` leaves it as it is. */
    fun getOerTint(): Int
    fun setOerTint(tint: Int)

    /** Big Items: the scale of a dropped item. */
    fun getOerItemScale(): Float
    fun setOerItemScale(scale: Float)
}
