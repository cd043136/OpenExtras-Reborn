package dev.cd.openextras_reborn.common.data

import net.minecraft.world.item.ItemStack
import java.awt.Color

/** A container's contents to draw as a preview. Ported from OpenExtras common.data.ContainerPreview. */
class ContainerPreview(
    @JvmField var items: Array<ItemStack?>,
    @JvmField var rows: Int,
    @JvmField var columns: Int,
    @JvmField var title: String,
    @JvmField var color: Color?,
)
