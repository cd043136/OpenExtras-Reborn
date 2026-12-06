package dev.cd.openextras_reborn.service

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.common.data.BackpackPreview
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.SkillType
import dev.cd.openextras_reborn.common.data.SkillXpTracker
import dev.cd.openextras_reborn.common.data.XpTables
import dev.cd.openextras_reborn.common.util.LegacyItems
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.features.PetXpTracker
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.skyblock.misc.CenturyCakeBuff
import dev.cd.openextras_reborn.skyblock.skills.combat.SoulflowHud
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonMiniboss
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonMinibossTracker
import java.util.regex.Pattern
import net.minecraft.nbt.ListTag
import net.minecraft.world.item.ItemStack

/**
 * Reads the player's own selected profile into the mod: taming level, Beastmaster Crest bonus,
 * pets, bestiary, pet milestones, ender chest and backpack contents, Catacombs and class levels
 * for the Party Finder, the quiver (and, once their features are ported, Diana burrows, soulflow,
 * Crimson Isle minibosses and Century Cake buffs). Blocks; run it off the client thread.
 *
 * OpenExtras only ran it with a licence key from its old server, which it never had; the port
 * runs it whenever asked (Hypixel still needs a developer key for profiles).
 *
 * Ported from OpenExtras service.HypixelApi (loadProfileData and its update steps).
 */
object ProfileSync {
    private val CREST_BONUS_PATTERN: Pattern = Pattern.compile("Pet Exp Boost: \\+(?<percent>(\\w|\\.)+)%")

    /**
     * Loads everything from the selected profile of [uuid] (the player's own, undashed). A step
     * failing on missing data stops the rest, as in OpenExtras.
     */
    fun loadProfileData(uuid: String) {
        WaypointFeatures.burrowFetchPending = true
        val profile = try {
            HypixelApi.fetchSelectedProfile(uuid)
        } catch (_: NullPointerException) {
            null
        }
        if (profile == null) {
            WaypointFeatures.burrowFetchPending = false
            return
        }
        try {
            updateTamingLevel(profile, uuid)
            updateCrestBonus(profile, uuid)
            updatePets(profile, uuid)
            WaypointFeatures.loadDianaBurrows(profile, uuid)
            ProfileStats.updateBestiary(profile, uuid, OerConfig.bestiaryTracker)
            ProfileStats.petMilestones(profile, uuid)
            updateEnderChest(profile, uuid)
            updateBackpacks(profile, uuid)
            updateDungeonClassLevels(profile, uuid)
            updateQuiver(profile, uuid)
            updateSoulflow(profile, uuid)
            updateMinibossKills(profile, uuid)
        } catch (_: NullPointerException) {
            WaypointFeatures.burrowFetchPending = false
            return
        }
        try {
            CenturyCakeBuff.updateFromProfile(member(profile, uuid).get("temp_stat_buffs").asJsonArray)
        } catch (_: NullPointerException) {
            WaypointFeatures.burrowFetchPending = false
        }
    }

    private fun updateSoulflow(profile: JsonObject, uuid: String) {
        if (!OerConfig.showSoulFlowDisplay) return
        val member = member(profile, uuid)
        if (member.has("soulflow")) SoulflowHud.soulflow = MiscFeatures.NUMBER_FORMAT.format(member.get("soulflow").asInt.toLong())
    }

    /** The last minibosses killed, oldest first, for the boss list; unknown names stay as gaps. */
    private fun updateMinibossKills(profile: JsonObject, uuid: String) {
        if (!OerConfig.displayMinibossList) return
        try {
            val killed = member(profile, uuid).getAsJsonObject("nether_island_player_data").get("last_minibosses_killed").asJsonArray
            val list = ArrayList<CrimsonMiniboss?>()
            try {
                for (element in killed) if (!element.isJsonNull) list.add(CrimsonMiniboss.fromName(element.asString))
            } catch (_: Exception) {
            }
            CrimsonMinibossTracker.recentMinibosses = list
        } catch (_: Exception) {
        }
    }

    private fun member(profile: JsonObject, uuid: String): JsonObject = profile.getAsJsonObject("members").getAsJsonObject(uuid)

    /** Each skill's level into its XP tracker; a new taming level sets the pet XP multiplier and is saved. */
    private fun updateTamingLevel(profile: JsonObject, uuid: String) {
        for (skill in ProfileStats.skills(profile, uuid)) {
            if (!skill!!.levelOnly) SkillXpTracker.BY_SKILL[skill.skill]?.setSkillLevel(skill)
            if (skill.skill != SkillType.TAMING || skill.levelOnly) continue
            val level = skill.exactLevel.toInt()
            if (PersistentValues.tamingLevel == level) continue
            PersistentValues.tamingLevel = level
            PersistentValues.tamingMultiplier = 1.0 + level / 100.0
            ChatUtils.sendInfo("Set Taming Level to $level")
            ConfigManager.save()
        }
    }

    /** The Pet Exp Boost of a Beastmaster Crest in the inventory, saved. */
    private fun updateCrestBonus(profile: JsonObject, uuid: String) {
        val member = member(profile, uuid)
        if (!member.has("inv_contents")) return
        val items = CachedData.decodeNbt(member.getAsJsonObject("inv_contents").get("data").asString).get("i") as? ListTag ?: return
        for (i in items.indices) {
            val item = items.getCompoundOrEmpty(i)
            val id = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes").getString("id").orElse(null) ?: continue
            if (!id.contains("BEASTMASTER_CREST")) continue
            val lore = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("display").getListOrEmpty("Lore")
            for (j in lore.indices) {
                val matcher = CREST_BONUS_PATTERN.matcher(Utils.stripFormatting(lore.getStringOr(j, "")))
                if (matcher.find()) {
                    PersistentValues.crestBonus = matcher.group("percent").toDouble()
                    ConfigManager.save()
                }
            }
        }
    }

    /** Rebuilds the pet list from the profile (any error leaves it as far as it got), then the menu order. */
    private fun updatePets(profile: JsonObject, uuid: String) {
        try {
            PetData.pets.clear()
            PetData.petList.clear()
            PetData.activePet?.clearLastXp()
            PetData.activePet = null
            val pets = member(profile, uuid).getAsJsonArray("pets")
            PetData.resetIdentifiers()
            for (pet in pets) PetData.fromApi(pet.asJsonObject, true, null)
            PetData.petList.sort()
            PetXpTracker.pets = ArrayList(PetData.petList)
        } catch (_: Exception) {
        }
        PetData.refreshDisplayOrder()
    }

    /**
     * The ender chest, page by page (45 slots each, from 1). Page 9 is read whole; any other last
     * page only keeps its first row, as in OpenExtras.
     */
    private fun updateEnderChest(profile: JsonObject, uuid: String) {
        val member = member(profile, uuid)
        if (!member.has("ender_chest_contents")) return
        val inventory = CachedData.decodeItemList(member.getAsJsonObject("ender_chest_contents").get("data").asString)
        if (inventory.isEmpty()) return
        val pages = inventory.size / 45
        CachedData.enderChestPages.clear()
        for (page in 1 until pages) {
            val stacks = arrayOfNulls<ItemStack>(45)
            for (slot in (page - 1) * 45 until page * 45) stacks[slot % 45] = inventory[slot]
            CachedData.enderChestPages[page] = stacks
        }
        if (pages == 9) {
            val stacks = arrayOfNulls<ItemStack>(45)
            for (slot in 360 until 405) stacks[slot % 45] = inventory[slot]
            CachedData.enderChestPages[9] = stacks
            return
        }
        val stacks = arrayOfNulls<ItemStack>(9)
        for (slot in (pages - 1) * 45 until (pages - 1) * 45 + 9) stacks[slot % 45] = inventory[slot]
        CachedData.enderChestPages[pages] = stacks
    }

    /**
     * The worn armor (named pieces at the front, empty slots as null), then the inventory's and
     * the ender chest's SkyBlock items.
     */
    internal fun inventoryItems(profile: JsonObject, uuid: String): List<ItemStack?> {
        val member = member(profile, uuid)
        val items = ArrayList<ItemStack?>()
        val armor = CachedData.decodeNbt(member.getAsJsonObject("inv_armor").get("data").asString).get("i") as? ListTag
        if (armor != null) {
            for (i in armor.indices) {
                val item = armor.getCompoundOrEmpty(i)
                val named = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("display").getString("Name").isPresent
                items.add(0, if (named) itemOf(item) else null)
            }
        }
        if (!member.has("inv_contents")) return items
        val inventory = CachedData.decodeNbt(member.getAsJsonObject("inv_contents").get("data").asString).get("i") as? ListTag
            ?: return items
        addSkyblockItems(inventory, items)
        val enderChest = CachedData.decodeNbt(member.getAsJsonObject("ender_chest_contents").get("data").asString).get("i") as? ListTag
            ?: return items
        addSkyblockItems(enderChest, items)
        return items
    }

    private fun addSkyblockItems(list: ListTag, into: MutableList<ItemStack?>) {
        for (i in list.indices) {
            val item = list.getCompoundOrEmpty(i)
            if (item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes").getString("id").isPresent) into.add(itemOf(item))
        }
    }

    private fun itemOf(tag: net.minecraft.nbt.CompoundTag): ItemStack? = LegacyItems.fromLegacyTag(tag).takeUnless { it.isEmpty }

    /**
     * The contents of every backpack the player carries, by the backpack's UUID. An empty armor
     * slot ends the sync here (OpenExtras asked a missing item for its UUID).
     */
    private fun updateBackpacks(profile: JsonObject, uuid: String) {
        for (stack in inventoryItems(profile, uuid)) {
            val itemUuid = Utils.getItemUuid(stack)
            val contents = BackpackPreview.getContents(stack) ?: continue
            CachedData.backpackContents[itemUuid] = contents
        }
    }

    /** The Party Finder's own Catacombs level and best class level, both capped at 50. */
    private fun updateDungeonClassLevels(profile: JsonObject, uuid: String) {
        val catacombsLevel = try {
            XpTables.xpToCatacombsLevel(ProfileStats.catacombsXp(profile, uuid))
        } catch (_: Exception) {
            return
        }
        val classLevels = ProfileStats.dungeonClassLevels(profile, uuid)
        PartyFinderFilter.catacombsLevel = minOf(50, catacombsLevel.toInt())
        PartyFinderFilter.classLevel = minOf(50, classLevels!!.maxOf { it.level })
    }

    /** Arrows in the quiver by item id, for the selected-arrow display. */
    private fun updateQuiver(profile: JsonObject, uuid: String) {
        if (!OerConfig.showSelectedArrow || !OerConfig.showSelectedArrowCount) return
        val member = member(profile, uuid)
        if (!member.has("quiver")) return
        val items = CachedData.decodeNbt(member.getAsJsonObject("quiver").get("data").asString).get("i") as? ListTag ?: return
        val arrows = HashMap<String, Int>()
        for (i in items.indices) {
            val item = items.getCompoundOrEmpty(i)
            val id = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes").getString("id").orElse(null) ?: continue
            val count = item.getIntOr("Count", 0)
            arrows.merge(id, count, Int::plus)
        }
        CachedData.quiverArrows = arrows
    }

}
