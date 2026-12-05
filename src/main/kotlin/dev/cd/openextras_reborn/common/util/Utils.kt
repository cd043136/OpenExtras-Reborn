package dev.cd.openextras_reborn.common.util

import com.google.common.collect.LinkedHashMultimap
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import dev.cd.openextras_reborn.common.data.ChatUtils
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.network.Filterable
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.component.ResolvableProfile
import net.minecraft.world.item.component.WrittenBookContent
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.HalfTransparentBlock
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.NetherPortalBlock
import net.minecraft.world.level.block.StainedGlassBlock
import net.minecraft.world.level.block.StainedGlassPaneBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.nio.charset.StandardCharsets
import java.text.NumberFormat
import java.util.Base64
import java.util.Locale
import java.util.Random
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.pow

/**
 * OpenExtras's grab bag of helpers: text, numbers, time, items and a few world queries.
 *
 * Item helpers read and write 26.3 data components where 1.8.9 used NBT: the 1.8.9
 * `ExtraAttributes` compound is the root of `CUSTOM_DATA`, lore is `LORE` (read back as legacy
 * `§` strings), skull owners are `PROFILE`.
 *
 * Ported from OpenExtras common.util.Utils.
 */
object Utils {
    const val SECTION_SIGN = "§"

    @JvmField
    val FORMATTING_PATTERN: Pattern = Pattern.compile("§+([0-9A-FK-ORa-fk-or])")

    @JvmField
    val RANDOM = Random()

    private val COLOR_CODE_PATTERN = Regex("§[0-9a-f]")

    @JvmStatic
    fun getBaseMaxHealth(entity: LivingEntity): Float = entity.getAttributeBaseValue(Attributes.MAX_HEALTH).toFloat()

    /** Removes colour codes only (`§0`-`§f`), keeping format codes. */
    @JvmStatic
    fun stripColorCodes(text: String): String = text.replace(COLOR_CODE_PATTERN, "")

    /** Removes every formatting code, including runs like `§§a`. */
    @JvmStatic
    fun stripFormatting(text: String): String = FORMATTING_PATTERN.matcher(text).replaceAll("")

    /** OpenExtras formats these through HudRenderable.formatDurationSeconds. */
    @JvmStatic
    fun formatNumber(seconds: Int): String = formatDurationSeconds(seconds.toLong())

    @JvmStatic
    fun formatNumber(seconds: Long): String = formatDurationSeconds(seconds)

    // TODO(port-link): call HudRenderable.formatDurationSeconds once skyblock.hud is ported.
    private fun formatDurationSeconds(s: Long): String = when {
        s / 60L == 0L -> "${s}s"
        s / 3600L == 0L -> "${s / 60L}m${s % 60L}s"
        s / 86400L == 0L -> "${s / 3600L}h${s % 3600L / 60L}m"
        else -> "${s / 86400L}d${s % 86400L / 3600L}h"
    }

    /** Copies [text] and, if [message] is given, says so in chat. */
    @JvmStatic
    fun copyToClipboard(text: String, message: String?) {
        try {
            Minecraft.getInstance().keyboardHandler.setClipboard(text)
            if (message != null) ChatUtils.sendInfo(message)
        } catch (_: Exception) {
            ChatUtils.sendError("Clipboard not available.")
        }
    }

    /** "12.345s" under a minute, "3m7s" under an hour, else ">1 hour". */
    @JvmStatic
    fun formatMinutesSeconds(millis: Long): String {
        val seconds = millis / 1000L
        if (seconds / 60L == 0L) return truncateOrPadZeros((millis / 1000.0).toString(), 5) + "s"
        if (seconds / 3600L != 0L) return ">1 hour"
        return "${seconds / 60L}m${truncate((millis / 1000L % 60L).toString(), 3)}s"
    }

    /** Armour stands up to 5 blocks above [entity] (within one block sideways), or null if none. */
    @JvmStatic
    fun getArmorStandsAbove(entity: Entity): List<ArmorStand>? {
        val level = Minecraft.getInstance().level ?: return null
        val box = AABB(entity.x - 1.0, entity.y, entity.z - 1.0, entity.x + 1.0, entity.y + 5.0, entity.z + 1.0)
        return level.getEntitiesOfClass(ArmorStand::class.java, box).ifEmpty { null }
    }

    /** "h:mm:ss.mmm" from milliseconds; -1 is "Never!". */
    @JvmStatic
    fun formatDuration(millisIn: Int): String {
        if (millisIn == -1) return "Never!"
        var t = millisIn
        val millis = t % 1000
        t /= 1000
        val seconds = t % 60
        t /= 60
        val minutes = t % 60
        t /= 60
        val sb = StringBuilder()
        if (t != 0) sb.append(t).append(":")
        if (minutes < 10) sb.append(0)
        sb.append(minutes).append(":")
        if (seconds < 10) sb.append(0)
        sb.append(seconds).append(".").append(millis)
        if (millis.toString().length != 3) {
            sb.append(0)
            if (millis.toString().length == 1) sb.append(0)
        }
        return sb.toString()
    }

    @JvmStatic
    fun withSkyblockId(stack: ItemStack, id: String?): ItemStack {
        if (id != null) setSkyblockId(stack, id)
        return stack
    }

    /** A player head with the skin [textureId] (the part after `/texture/`), a name and a SkyBlock id. */
    @JvmStatic
    fun createSkull(displayName: String?, skyblockId: String?, uuid: String, textureId: String): ItemStack {
        val stack = ItemStack(Items.PLAYER_HEAD)
        stack.set(DataComponents.PROFILE, skullProfile(encodeSkinTexture(textureId), uuid))
        if (displayName != null) stack.set(DataComponents.CUSTOM_NAME, TextCompat.fromLegacy(displayName))
        if (skyblockId != null) setSkyblockId(stack, skyblockId)
        return stack
    }

    /** A player head from a full base64 texture [value]. */
    @JvmStatic
    fun createSkullFromTexture(value: String, uuid: String): ItemStack {
        val stack = ItemStack(Items.PLAYER_HEAD)
        stack.set(DataComponents.PROFILE, skullProfile(value, uuid))
        return stack
    }

    /** 1.8.9's `SkullOwner` compound for a texture [value]: on 26.3, the head's profile. */
    @JvmStatic
    fun createSkullOwnerTag(value: String): ResolvableProfile = skullProfile(value, randomUuid())

    private fun skullProfile(textureValue: String, uuid: String): ResolvableProfile {
        val id = try {
            UUID.fromString(uuid)
        } catch (_: IllegalArgumentException) {
            UUID.nameUUIDFromBytes(uuid.toByteArray(StandardCharsets.UTF_8))
        }
        val properties = LinkedHashMultimap.create<String, Property>()
        properties.put("textures", Property("textures", textureValue))
        return ResolvableProfile.createResolved(GameProfile(id, "", PropertyMap(properties)))
    }

    /**
     * A written book titled [title]. 1.8.9 stored the [pages] as raw strings; here each page is a
     * component parsed from `§` codes.
     */
    @JvmStatic
    fun createWrittenBook(title: String, vararg pages: String): ItemStack {
        val stack = ItemStack(Items.WRITTEN_BOOK)
        val content = WrittenBookContent(
            Filterable.passThrough(title),
            "OpenExtras Reborn",
            0,
            pages.map { Filterable.passThrough<Component>(TextCompat.fromLegacy(it)) },
            true,
        )
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content)
        return stack
    }

    /** The rarity name for a tier colour code character. */
    @JvmStatic
    fun getRarityColorCode(tierColor: String): String = when (tierColor) {
        "d" -> "Mythic"
        "6" -> "Legendary"
        "5" -> "Epic"
        "9" -> "Rare"
        "a" -> "Uncommon"
        "f" -> "Common"
        else -> "Unknown"
    }

    /** A copy of the item's SkyBlock data (1.8.9 `ExtraAttributes`), or null if it has none. */
    @JvmStatic
    fun getExtraAttributes(stack: ItemStack): CompoundTag? = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()

    /** The item's SkyBlock data without copying. Don't change it. */
    private fun readExtraAttributes(stack: ItemStack): CompoundTag? = stack.get(DataComponents.CUSTOM_DATA)?.tag

    /** The SkyBlock item id, or "". */
    @JvmStatic
    fun getSkyblockId(stack: ItemStack?): String {
        requireNotNull(stack) { "Item cannot be null." }
        return readExtraAttributes(stack)?.getStringOr("id", "") ?: ""
    }

    /** The item's SkyBlock uuid, or "". */
    @JvmStatic
    fun getItemUuid(stack: ItemStack?): String {
        requireNotNull(stack) { "Item cannot be null." }
        return readExtraAttributes(stack)?.getStringOr("uuid", "") ?: ""
    }

    /** The lore lines as legacy `§` strings, as 1.8.9 stored them. */
    @JvmStatic
    fun getLore(stack: ItemStack): MutableList<String> {
        val lore = stack.get(DataComponents.LORE) ?: return ArrayList()
        return lore.lines().mapTo(ArrayList()) { it.legacyText }
    }

    /** Replaces the item's SkyBlock data with just this id, as OpenExtras did. */
    @JvmStatic
    fun setSkyblockId(stack: ItemStack, id: String) {
        val tag = CompoundTag()
        tag.putString("id", id)
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
    }

    /** The base64 texture value for a skin at textures.minecraft.net/texture/[textureId]. */
    @JvmStatic
    fun encodeSkinTexture(textureId: String): String {
        val skin = JsonObject()
        skin.addProperty("url", "http://textures.minecraft.net/texture/$textureId")
        val textures = JsonObject()
        textures.add("SKIN", skin)
        val root = JsonObject()
        root.add("textures", textures)
        return Base64.getEncoder().encodeToString(Gson().toJson(root).toByteArray(StandardCharsets.UTF_8))
    }

    /** "~3 days ago", "~5 hours ago" or "~12 minutes ago". */
    @JvmStatic
    fun formatTimeAgo(millis: Long): String {
        val seconds = millis / 1000L
        if (seconds > 86400L) return "~" + Math.round(seconds / 86400.0) + " days ago"
        if (seconds > 3600L) return "~" + Math.round(seconds / 3600.0) + " hours ago"
        return "~" + Math.round(seconds / 60.0) + " minutes ago"
    }

    /** The block an item frame hangs on (horizontal frames only), with OpenExtras's offsets. */
    @JvmStatic
    fun getItemFrameSupportPos(itemFrame: ItemFrame): BlockPos? = when (itemFrame.direction) {
        Direction.NORTH -> BlockPos.containing(itemFrame.x, itemFrame.y, itemFrame.z + 1.0)
        Direction.EAST -> BlockPos.containing(itemFrame.x - 1.0, itemFrame.y, itemFrame.z - 0.5)
        Direction.SOUTH -> BlockPos.containing(itemFrame.x, itemFrame.y, itemFrame.z - 1.0)
        Direction.WEST -> BlockPos.containing(itemFrame.x + 1.0, itemFrame.y, itemFrame.z - 0.5)
        else -> null
    }

    /** Maps [t] (0..1) onto [min]..[max], snapped to multiples of [step]. */
    @JvmStatic
    fun lerpAndSnap(t: Float, min: Float, max: Float, step: Float): Float =
        snapToStep(min + (max - min) * Mth.clamp(t, 0.0f, 1.0f), min, max, step)

    private fun snapToStep(value: Float, min: Float, max: Float, step: Float): Float =
        Mth.clamp(step * Math.round(value / step), min, max)

    @JvmStatic
    fun containsAny(text: String, vararg parts: String): Boolean = parts.any { text.contains(it) }

    @JvmStatic
    fun containsAnyOf(text: String, parts: Collection<String>): Boolean = parts.any { text.contains(it) }

    /** Roman numerals to an int; null gives -1. */
    @JvmStatic
    fun romanToInt(text: String?): Int {
        if (text == null) return -1
        var total = romanCharValue(text[0])
        for (i in 1 until text.length) {
            val current = romanCharValue(text[i])
            val previous = romanCharValue(text[i - 1])
            total = if (current <= previous) total + current else total - previous * 2 + current
        }
        return total
    }

    private fun romanCharValue(c: Char): Int = when (c) {
        'I' -> 1
        'V' -> 5
        'X' -> 10
        'L' -> 50
        'C' -> 100
        'D' -> 500
        'M' -> 1000
        else -> -1
    }

    @JvmStatic
    fun intToRoman(number: Int): String {
        if (number == 0) return "0"
        var n = number
        val ones = romanDigit(n % 10, "I", "V", "X")
        n /= 10
        val tens = romanDigit(n % 10, "X", "L", "C")
        n /= 10
        val hundreds = romanDigit(n % 10, "C", "D", "M")
        n /= 10
        val thousands = romanDigit(n % 10, "M", "", "")
        return thousands + hundreds + tens + ones
    }

    private fun romanDigit(digit: Int, one: String, five: String, ten: String): String = when (digit) {
        1 -> one
        2 -> one + one
        3 -> one + one + one
        4 -> one + five
        5 -> five
        6 -> five + one
        7 -> five + one + one
        8 -> five + one + one + one
        9 -> one + ten
        else -> ""
    }

    @JvmStatic
    fun randomUuid(): String = UUID.randomUUID().toString()

    @JvmStatic
    fun truncate(text: String, length: Int): String = if (text.length > length) text.substring(0, length) else text

    @JvmStatic
    fun truncateOrPadZeros(text: String, length: Int): String {
        if (text.length > length) return text.substring(0, length)
        return text + "0".repeat(length - text.length)
    }

    /** "1.5k", "2m", "3b" and plain numbers; 0.0 when unreadable. */
    @JvmStatic
    fun parseAbbreviatedNumber(input: String): Double {
        val text = input.lowercase()
        return try {
            when {
                text.contains("k") -> text.replace("k", "").toDouble() * 1000.0
                text.contains("m") -> text.replace("m", "").toDouble() * 1000000.0
                text.contains("b") -> text.replace("b", "").toDouble() * 1.0E9
                // OpenExtras strips "b" here, not "t", so "1t" falls through to the fallback below.
                text.contains("t") -> text.replace("b", "").toDouble() * 1.0E12
                else -> text.toDouble()
            }
        } catch (_: Exception) {
            text.toDoubleOrNull() ?: 0.0
        }
    }

    /** Replaces the lore with [lines] (legacy `§` strings). */
    @JvmStatic
    fun setLore(stack: ItemStack, lines: List<String>): ItemStack {
        stack.set(DataComponents.LORE, ItemLore(lines.map { TextCompat.fromLegacy(it) }))
        return stack
    }

    /**
     * Whether the player can see any corner of the block at [pos]: a ray from the eyes to a corner
     * that hits nothing, or hits a translucent block, counts as visible.
     */
    @JvmStatic
    fun isBlockVisible(pos: BlockPos): Boolean {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return false
        val player = mc.player ?: return false
        val shape = level.getBlockState(pos).getShape(level, pos)
        val box = if (shape.isEmpty) AABB(pos) else shape.bounds().move(pos)
        val eyes = player.getEyePosition()
        for (corner in getBoxCorners(box)) {
            val hit = level.clip(ClipContext(eyes, corner, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player))
            if (hit.type == HitResult.Type.MISS) return true
            if (isTranslucent(level.getBlockState(hit.blockPos))) return true
        }
        return false
    }

    /**
     * 1.8.9's TRANSLUCENT render layer: stained glass and panes, ice, slime, honey, water and
     * portals. TODO(port): 26.3 picks layers per model quad; this list stands in for that.
     */
    private fun isTranslucent(state: BlockState): Boolean {
        val block = state.block
        return block is StainedGlassBlock || block is StainedGlassPaneBlock || block is HalfTransparentBlock ||
            block is LiquidBlock || block is NetherPortalBlock
    }

    /** "1.23B", "4.56M", "7.89k", or the number with US grouping below 1000. */
    @JvmStatic
    fun formatCompact(value: Long): String {
        if (value / 1000000000L - 1L >= 0) return (value / 10000000L / 100.0).toString() + "B"
        if (value / 1000000L - 1L >= 0) return (value / 10000L / 100.0).toString() + "M"
        if (value / 1000L - 1L < 0) return NumberFormat.getInstance(Locale.US).format(value)
        return (value / 10L / 100.0).toString() + "k"
    }

    private fun getBoxCorners(box: AABB): Collection<Vec3> = hashSetOf(
        Vec3(box.minX, box.minY, box.minZ),
        Vec3(box.maxX, box.minY, box.minZ),
        Vec3(box.minX, box.maxY, box.minZ),
        Vec3(box.minX, box.minY, box.maxZ),
        Vec3(box.maxX, box.maxY, box.minZ),
        Vec3(box.maxX, box.minY, box.maxZ),
        Vec3(box.minX, box.maxY, box.maxZ),
        Vec3(box.maxX, box.maxY, box.maxZ),
    )

    /** Every chat message, newest first (1.8.9 GuiNewChat.chatLines). */
    @JvmStatic
    fun getChatLines(chat: ChatComponent): List<GuiMessage> = try {
        chat.allMessages
    } catch (_: Exception) {
        ArrayList()
    }

    /** The texture value of a player head's skin, or null. */
    @JvmStatic
    fun getSkullTexture(stack: ItemStack?): String? {
        if (stack == null || !stack.`is`(Items.PLAYER_HEAD)) return null
        val profile = stack.get(DataComponents.PROFILE) ?: return null
        return profile.partialProfile().properties().get("textures").firstOrNull()?.value()
    }

    /** As in OpenExtras, which subtracts pos.z from position.x (kept as is). */
    @JvmStatic
    fun horizontalDistanceSq(pos: BlockPos, position: BlockPos): Double =
        (position.x - pos.z).toDouble().pow(2.0) + (position.z - pos.z).toDouble().pow(2.0)

    /**
     * 1.8.9 World.rayTraceBlocks from [from] to [to]: the block hit, or null. [stopOnLiquid] also
     * hits liquids. TODO(port): ignoreBlockWithoutBoundingBox and returnLastUncollidableBlock have no
     * counterpart in 26.3's clip and are ignored.
     */
    @JvmStatic
    fun rayTraceBlocks(
        from: Vec3, to: Vec3, stopOnLiquid: Boolean,
        @Suppress("UNUSED_PARAMETER") ignoreBlockWithoutBoundingBox: Boolean,
        @Suppress("UNUSED_PARAMETER") returnLastUncollidableBlock: Boolean,
    ): BlockHitResult? {
        if (from.x.isNaN() || from.y.isNaN() || from.z.isNaN() || to.x.isNaN() || to.y.isNaN() || to.z.isNaN()) return null
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return null
        val player = mc.player ?: return null
        val fluid = if (stopOnLiquid) ClipContext.Fluid.ANY else ClipContext.Fluid.NONE
        val hit = level.clip(ClipContext(from, to, ClipContext.Block.OUTLINE, fluid, player))
        return if (hit.type == HitResult.Type.MISS) null else hit
    }

    /** "m:ss" to seconds; 0 if unreadable. */
    @JvmStatic
    fun parseColonTime(time: String): Int {
        if (!time.contains(":")) return 0
        val parts = time.split(":", limit = 2)
        return try {
            parts[0].toInt() * 60 + parts[1].toInt()
        } catch (_: Exception) {
            0
        }
    }

    @JvmStatic
    fun equalsAny(text: String, vararg options: String): Boolean = options.any { text == it }

    /** "3m20s" to seconds (minutes required). */
    @JvmStatic
    fun parseMinutesSecondsText(time: String): Int {
        var total = 0
        try {
            if (!time.contains("m")) return total
            var parts = time.split("m", limit = 2)
            total += parts[0].toInt() * 60
            if (!parts[1].contains("s")) return total
            parts = parts[1].split("s", limit = 2)
            total += parts[0].toInt()
        } catch (_: NumberFormatException) {
        }
        return total
    }
}
