package dev.cd.openextras_reborn.common.util

import dev.cd.openextras_reborn.common.data.ChatUtils
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.EndTag
import net.minecraft.nbt.IntArrayTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * Pretty-prints NBT the way OpenExtras's "copy NBT" did, decoding backpack contents inline.
 *
 * Ported from OpenExtras common.util.NbtCopyUtils.
 */
object NbtCopyUtils {
    @JvmStatic
    fun copyNbtToClipboard(tag: Tag?, message: String) {
        if (tag == null) {
            ChatUtils.sendError("No NBT Data to copy.")
            return
        }
        Utils.copyToClipboard(nbtToString(tag), message)
    }

    @JvmStatic
    fun nbtToString(tag: Tag): String {
        val nl = System.lineSeparator()
        val builder = StringBuilder()
        when (tag) {
            is EndTag -> builder.append('}')
            is ByteArrayTag -> {
                builder.append('[').append(tag.asByteArray.joinToString(", ")).append(']')
            }
            is IntArrayTag -> {
                builder.append('[').append(tag.asIntArray.joinToString(", ")).append(']')
            }
            is ListTag -> {
                builder.append('[')
                for (i in 0 until tag.size) {
                    builder.append(nbtToString(tag[i]))
                    if (i < tag.size - 1) builder.append(", ")
                }
                builder.append(']')
            }
            is CompoundTag -> {
                builder.append('{')
                if (!tag.isEmpty) {
                    builder.append(nl)
                    val keys = tag.keySet().iterator()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val child = tag.get(key)!!
                        builder.append(key).append(": ").append(nbtToString(child))
                        if (key.contains("backpack_data") && child is ByteArrayTag) {
                            try {
                                val decoded = NbtIo.readCompressed(ByteArrayInputStream(child.asByteArray), NbtAccounter.unlimitedHeap())
                                builder.append(",").append(nl)
                                builder.append(key).append("(decoded): ").append(nbtToString(decoded))
                            } catch (_: IOException) {
                            }
                        }
                        if (keys.hasNext()) builder.append(",").append(nl)
                    }
                    // As in OpenExtras: the line separator is used as a regex.
                    val indented = builder.toString().replace(Regex(nl), nl + "    ")
                    builder.setLength(0)
                    builder.append(indented)
                }
                builder.append(nl).append('}')
            }
            // 1.8.9 quoted strings with double quotes and escaped only double quotes.
            is StringTag -> builder.append('"').append(tag.value().replace("\"", "\\\"")).append('"')
            else -> builder.append(tag.toString())
        }
        return builder.toString()
    }
}
