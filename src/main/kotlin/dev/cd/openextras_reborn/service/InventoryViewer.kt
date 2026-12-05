package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.screens.menus.LockedContainer
import dev.cd.openextras_reborn.screens.menus.ViewOnlyChestScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * A view-only chest of a player's armor and equipment (top rows, on black glass), inventory and
 * hotbar (bottom row), read from their selected profile.
 *
 * Ported from OpenExtras service.HypixelApi (openInventoryViewer, createInventoryViewer).
 */
object InventoryViewer {
    /** Looks [name] up and builds their viewer; blocks, so run it off the client thread. */
    fun openInventoryViewer(name: String): ViewOnlyChestScreen {
        ChatUtils.sendInfo("Finding inventory for $name")
        val uuid = HypixelApi.fetchUuid(name)
        return createInventoryViewer(HypixelApi.fetchSelectedProfile(uuid)!!, uuid, name)
    }

    /** The viewer for [uuid]'s member of [profile], titled "[owner]'s Inventory". */
    fun createInventoryViewer(profile: JsonObject, uuid: String, owner: String): ViewOnlyChestScreen {
        val member = profile.getAsJsonObject("members").getAsJsonObject(uuid)
        val armor = decode(member.getAsJsonObject("inv_armor").get("data").asString)
        val container = LockedContainer("$owner's Inventory")
        for (slot in 0 until 18) container.setItem(slot, named(ItemStack(Items.STAINED_GLASS_PANE.black()), ""))
        for (i in 0 until 4) armor[3 - i]?.let { container.setItem(i * 2 + 1, it) }
        if (!member.has("inv_contents")) {
            ChatUtils.sendError("Player does not have their inventory api on!")
            for (slot in 18 until 54) container.setItem(slot, named(ItemStack(Items.BARRIER), "§cAPI DISABLED"))
            return ViewOnlyChestScreen(container.lock())
        }
        val inventory = decode(member.getAsJsonObject("inv_contents").get("data").asString)
        for (i in 0 until 9) inventory[i]?.let { container.setItem(45 + i, it) }
        for (i in 9 until inventory.size) inventory[i]?.let { container.setItem(9 + i, it) }
        if (!member.has("equippment_contents")) return ViewOnlyChestScreen(container.lock())
        val equipment = decode(member.getAsJsonObject("equippment_contents").get("data").asString)
        equipment[3]?.let { container.setItem(15, it) }
        equipment[2]?.let { container.setItem(14, it) }
        equipment[1]?.let { container.setItem(12, it) }
        equipment[0]?.let { container.setItem(11, it) }
        return ViewOnlyChestScreen(container.lock())
    }

    private fun decode(data: String): List<ItemStack?> = CachedData.decodeItemList(data)

    private fun named(stack: ItemStack, name: String): ItemStack {
        stack.set(DataComponents.CUSTOM_NAME, if (name.isEmpty()) Component.empty() else TextCompat.fromLegacy(name))
        return stack
    }
}
