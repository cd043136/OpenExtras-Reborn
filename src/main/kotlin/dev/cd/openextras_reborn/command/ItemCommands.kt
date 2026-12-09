package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.exceptions.CommandUsageException
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.formattedText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.service.CustomNameData
import dev.cd.openextras_reborn.features.MiscFeatures2
import dev.cd.openextras_reborn.config.gui.settings.TextListEditorScreen
import dev.cd.openextras_reborn.service.HypixelApi
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.block.AbstractSkullBlock

private val LEATHER_ARMOR = setOf(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS)

/** The item in the main hand, or null for an empty hand. */
private fun heldItem(): ItemStack? = mc.player?.mainHandItem?.takeUnless { it.isEmpty }

/** Whether the item carries data of its own (1.8.9's hasTagCompound()). */
private fun hasItemData(stack: ItemStack): Boolean =
    stack.has(DataComponents.CUSTOM_DATA) || stack.has(DataComponents.PROFILE)

private fun isSkull(stack: ItemStack): Boolean = (stack.item as? BlockItem)?.block is AbstractSkullBlock

/** Removes [itemUuid]'s armour colour and adds the picked one ("-1", rainbow, when see-through is on). */
private fun saveArmorColor(itemUuid: String, picker: CommandColorPickerScreen) {
    ChatUtils.sendInfo("Added new color id!")
    OerConfig.customArmor.removeIf { it.key == itemUuid }
    val color = picker.getColor()
    val value = if (picker.seeThroughButton.toggled) {
        "-1"
    } else {
        String.format("%02x%02x%02x", ColorUtils.getRed(color), ColorUtils.getGreen(color), ColorUtils.getBlue(color))
    }
    OerConfig.customArmor.add(KeyValueEntry(itemUuid, value))
    ConfigManager.save()
}

private fun skullRetextureTimeout() = MiscFeatures2.expireSkullRetexture()

/** The item commands. Ported from OpenExtras SbeCommands. */
internal fun registerItemCommands() {
    OeCommands.command(
        "blockability", "blockability [NONE/list/remove]", "",
        completions = completion { literal("list", "remove") },
    ) { args ->
        when {
            args.isEmpty() -> {
                val stack = heldItem() ?: return@command ChatUtils.sendError("You must be holding an item!")
                val id = Utils.getSkyblockId(stack)
                if (id == "") return@command ChatUtils.sendError("This item does not have a skyblock id!")
                OerConfig.blockedAbilities.add(id)
                ChatUtils.sendInfo("Added blocking of ability")
                ConfigManager.save()
            }
            args[0] == "remove" -> {
                val stack = heldItem() ?: return@command ChatUtils.sendError("You must be holding an item!")
                val id = Utils.getSkyblockId(stack)
                if (id == "") return@command ChatUtils.sendError("This item does not have a skyblock id!")
                if (OerConfig.blockedAbilities.remove(id)) {
                    ChatUtils.sendInfo("Removed ability block")
                    ConfigManager.save()
                } else {
                    ChatUtils.sendInfo("This weapon's ability was not being blocked")
                }
            }
            args[0] == "list" -> say(OpenExtrasReborn.CHAT_PREFIX + OerConfig.blockedAbilities.toString())
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command("fake", "", "Returns new faked string. Color Codes enabled") { args ->
        val text = args.joinToString("") { "$it " }.replace("&", "§")
        if (OerConfig.devMode) say(text)
    }

    OeCommands.command(
        "armorcolor", "armorcolor [COLOR/rainbow/reset/resetAll]", "Allows user to create custom dyed armor colors",
        completions = completion {
            literal("rainbow", "reset", "resetAll")
            placeholder("hexColor")
        },
    ) { args ->
        if (args.size >= 2) throw CommandUsageException()
        if (!OerConfig.showCustomDyedArmor) {
            ChatUtils.sendInfo("You do not have this option enabled in configs! Turn on Show Custom Dyed Armor.")
            return@command
        }
        val stack = heldItem() ?: return@command ChatUtils.sendInfo("You must be holding an armor piece!")
        if (!hasItemData(stack) || stack.item !in LEATHER_ARMOR) return@command
        val itemUuid = Utils.getItemUuid(stack)
        if (itemUuid == "") return@command ChatUtils.sendInfo("This armor piece does not have a unique identifier!")
        if (args.isEmpty()) {
            val picker = CommandColorPickerScreen()
            stack.get(DataComponents.DYED_COLOR)?.let { picker.setColor(0xFF000000.toInt() or it.rgb()) }
            picker.closeCallback = { saveArmorColor(itemUuid, picker) }
            openNextTick { picker }
            return@command
        }
        val color = args[0].replace("#", "")
        when {
            color == "resetAll" -> {
                OerConfig.customArmor.clear()
                ConfigManager.save()
            }
            color == "rainbow" -> {
                ChatUtils.sendInfo("Added new color id!")
                OerConfig.customArmor.add(KeyValueEntry(itemUuid, "-1"))
                ConfigManager.save()
            }
            color.length > 6 -> ChatUtils.sendInfo("Invalid color id! Must be hex in the form of ######. Example: ff0000")
            color == "reset" -> {
                for (entry in ArrayList(OerConfig.customArmor)) {
                    if (entry.key != itemUuid) continue
                    OerConfig.customArmor.remove(entry)
                    ChatUtils.sendInfo("Removed dye color")
                }
                ConfigManager.save()
            }
            else -> {
                if (color.toIntOrNull(16) == null) return@command ChatUtils.sendInfo("Invalid color id!")
                OerConfig.customArmor.removeIf { it.key == itemUuid }
                ChatUtils.sendInfo("Added new color id!")
                OerConfig.customArmor.add(KeyValueEntry(itemUuid, color))
                ConfigManager.save()
            }
        }
    }

    OeCommands.command(
        "skull", "skull [help/override/TEXTURE_URL]", "Allows user to create custom skull textures",
        completions = completion {
            literal("help", "reset")
            literal("override") { placeholder("textureUrl") }
            placeholder("textureUrl")
        },
    ) { args -> skullCommand(args) }

    OeCommands.command(
        "templore", "templore [NONE/reset/resetAll]", "Temporary Lore Editor",
        completions = completion { literal("reset", "resetAll") },
    ) { args ->
        when {
            args.isEmpty() -> {
                val stack = heldItem() ?: return@command ChatUtils.sendError("You must be holding an item!")
                val itemUuid = Utils.getItemUuid(stack)
                if (itemUuid == "") return@command ChatUtils.sendError("This item does not have a skyblock id!")
                val flag = if (mc.options.advancedItemTooltips) TooltipFlag.ADVANCED else TooltipFlag.NORMAL
                val lines = stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, flag)
                    .map { it.formattedText }
                    .filterNot { it.contains("Lore Edited") }
                    .map { it.replace("§", "&") }
                    .toMutableList()
                openNextTick {
                    TextListEditorScreen("Custom Lore Editor", mc.gui.screen(), "Text: Use & for color", null, lines).withSaveCallback {
                        lines.replaceAll { it.replace("&", "§") }
                        CustomNameData.tempLores[itemUuid] = lines
                    }
                }
            }
            args[0] == "reset" -> {
                val stack = heldItem() ?: return@command ChatUtils.sendError("You must be holding an item!")
                val id = Utils.getSkyblockId(stack)
                if (id == "") return@command ChatUtils.sendError("This item does not have a skyblock id!")
                // Removed by Skyblock id, though the lore was saved by item UUID, as in OpenExtras.
                CustomNameData.tempLores.remove(id)
            }
            args[0] == "resetAll" -> {
                CustomNameData.tempLores.clear()
            }
            else -> throw CommandUsageException()
        }
    }

    OeCommands.command(
        "damagecalc", "damagecalc [NONE/resimulate/reset]", "",
        completions = completion { literal("resimulate", "reset") },
    ) { args ->
        when {
            args.size == 1 && args[0] == "resimulate" -> {
                if (DamageCalculator.target == null) {
                    ChatUtils.sendError("No last damage hit has been tracked! Try hitting a mob.")
                } else {
                    DamageCalculator.recalculate()
                }
            }
            args.size == 1 && args[0] == "reset" -> {
                DamageCalculator.customStrength = -1
                DamageCalculator.customCritDamage = -1
                ChatUtils.sendInfo("Reset values to auto.")
            }
            args.isEmpty() -> {
                openNextTick { DamageCalculator.openStatsEditor(mc.gui.screen()) }
            }
            else -> throw CommandUsageException()
        }
    }
}

private fun skullCommand(args: Array<String>) {
    if (!OerConfig.showCustomSkullTextures) {
        ChatUtils.sendInfo("You do not have this option enabled in configs! Turn on Show Custom Skull Textures")
        return
    }
    if (args.isNotEmpty() && args[0] == "help") {
        say(LINE)
        say("§aIf you are holding a skull with a predefined Skyblock UUID, you can simply type §5/skull TEXTUREURL§aThis texture url comes from http://textures.minecraft.net/.")
        say("§aAlternatively, you can type /skull, and within the next 15 seconds, hover over another skull and hit 'o'.")
        say("§aNote that not every skull has a Skyblock UUID, such as pets within the pets menu. To bypass this, add 'override' to the command.")
        say("§aSo to replace ALL skins of the same texture, type §5/skull override TEXTUREURL§a, or §5/skull override§a.")
        say("§aNote that you may need to swap lobbies to update these textures.")
        say(LINE)
        return
    }
    val stack = heldItem()
    if (stack == null) {
        if (args.isNotEmpty() && args[0] == "reset") {
            ChatUtils.sendInfo("You are not holding a skull. Hover over the skull you wish to change and hit 'o' within 15 seconds to reset it.")
            MiscFeatures2.startSkullRetexture(3)
        } else {
            ChatUtils.sendInfo("You are not holding a skull. Hover over the skull you wish to change and hit 'o' within 15 seconds to select it.")
            MiscFeatures2.startSkullRetexture(2)
        }
        skullRetextureTimeout()
        return
    }
    if (!isSkull(stack)) {
        ChatUtils.sendError("You must be holding a skull to use this command!")
        return
    }
    if (!hasItemData(stack)) return
    val itemUuid = Utils.getItemUuid(stack)
    val texture = Utils.getSkullTexture(stack) ?: ""
    if (args.isNotEmpty() && args[0] == "override") {
        if (args.size == 1) {
            ChatUtils.sendInfo("Hover over another skull and hit 'o' within 15 seconds to retexture your current skull!")
            MiscFeatures2.startSkullRetexture(0, target = texture)
            skullRetextureTimeout()
            return
        }
        if (!HypixelApi.isUrlReachable(args[1])) {
            ChatUtils.sendError("Invalid texture url")
            return
        }
        OerConfig.customGenericSkull.removeIf { it.value == texture }
        // TODO(port): OpenExtras checks the second argument's URL but saves the first ("override") as the texture; kept.
        OerConfig.customGenericSkull.add(KeyValueEntry(texture, Utils.encodeSkinTexture(args[0])))
        ConfigManager.save()
        ChatUtils.sendInfo("Added new texture")
        return
    }
    if (itemUuid == "" && args.isEmpty()) {
        ChatUtils.sendError("This item does not have a Skyblock UUID! If you wish to change all skulls with this texture, run §5/skull override")
        return
    }
    if (args.isEmpty()) {
        ChatUtils.sendInfo("Hover over another skull and hit 'o' within 15 seconds to retexture your current skull!")
        MiscFeatures2.startSkullRetexture(1, itemUuid = itemUuid)
        skullRetextureTimeout()
        return
    }
    if (args[0] == "reset") {
        val cleared = OerConfig.customUuidSkull.removeIf { it.key == itemUuid } ||
            OerConfig.customGenericSkull.removeIf { it.value == texture }
        ConfigManager.save()
        if (cleared) ChatUtils.sendInfo("Cleared texture for skull") else ChatUtils.sendError("Unable to clear texture for skull")
        return
    }
    if (!HypixelApi.isUrlReachable(args[0])) {
        ChatUtils.sendError("Invalid texture url")
        return
    }
    OerConfig.customUuidSkull.removeIf { it.key == itemUuid }
    OerConfig.customUuidSkull.add(KeyValueEntry(itemUuid, Utils.encodeSkinTexture(args[0])))
    ConfigManager.save()
    ChatUtils.sendInfo("Added new texture")
}
