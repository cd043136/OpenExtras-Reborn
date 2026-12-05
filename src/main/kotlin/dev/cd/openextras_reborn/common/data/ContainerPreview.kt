package dev.cd.openextras_reborn.common.data

import net.minecraft.world.item.ItemStack
import java.awt.Color

/** A container's contents to draw as a preview. Ported from OpenExtras common.data.ContainerPreview. */
class ContainerPreview(
    var items: Array<ItemStack?>,
    var rows: Int,
    var columns: Int,
    var title: String,
    var color: Color?,
)
