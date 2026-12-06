package dev.cd.openextras_reborn.common.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.cd.openextras_reborn.common.util.SkyblockItem
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.service.NeuPetRepo
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import java.text.NumberFormat
import java.util.Locale
import java.util.Objects
import java.util.TreeSet
import java.util.regex.Pattern

/**
 * One of the player's pets: level, XP (within the level and in total), the skill it levels from,
 * its held item's boosts and its head. Built from the profile ([fromApi]) or from a pet item in a
 * menu ([fromItemStack]); the active pet then follows the skill XP messages ([onXpMessage]) and,
 * with Exp Share, passes a share to the pets in [petList].
 *
 * Ported from OpenExtras common.data.PetData, service.PetData and the pet parsing of
 * service.HypixelApi.
 */
class PetData private constructor(
    val unlocalizedPetName: String,
    val tier: String,
) : Comparable<PetData> {
    var identifier = -1
        private set

    /** ARGB colour of the rarity. */
    var color = COMMON_COLOR
        private set
    var properSkill: String = "all"
        private set
    var properItemSkill: String? = null
        private set
    var petTextureData: String? = null
        private set
    private var lastExpMessage = ""
    var lastSkill = ""
        private set
    var simpleSkinName = ""
        private set
    var expShared = false
    var itemXpMultiplier = 0.0
        private set

    /** XP within the current level. */
    var petXp = 0.0
        private set
    var lastPetXp = 0.0
        private set

    /** XP the current level needs. */
    var totalPetXp = 0.0
        private set
    private var deltaTotalPetXp = 0.0
    private var lastNeededXp = 0.0
    private var startXp = 0.0
    private var newMultiplier = 0.0

    /** XP since level 1. */
    var accPetXp = 0.0
        private set

    /** XP from level 1 to the last level. */
    var maxPetXp = 0.0
        private set
    var petXpOffset = 0.0
        private set
    var level = 0
        private set
    var offset = 0
        private set
    var active = false
    val goldenDragon = unlocalizedPetName == "GOLDEN_DRAGON"
    var maxed = false
        private set
    var uuid = ""
    val petType: SpecialPetType? = SpecialPetType.fromName(unlocalizedPetName)

    /** The pet's head. */
    var displayStack: ItemStack? = null
        private set

    private val maxLevel: Int
        get() = if (goldenDragon) 200 else 100

    /** The pet's head, from the pet skin (Hypixel's item list) or the pet. */
    private fun buildHead(skin: String?, data: Boolean) {
        // TODO(port): OpenExtras's server also sent heads, names and night variants for skins Hypixel's
        //  item list doesn't have; without them those pets show the default head.
        val skinTexture = skin?.let { SkyblockItem.SKULL_ITEMS_BY_ID["PET_SKIN_$it"]?.skin } ?: ""
        if (skin == null) {
            petTextureData = if (data) NeuPetRepo.head(unlocalizedPetName, tier) ?: DEFAULT_HEAD else DEFAULT_HEAD
        } else if (skinTexture.isEmpty()) {
            petTextureData = DEFAULT_HEAD
        }
        val skinKey = skin ?: ""
        val profile = petSkins.getOrPut("$unlocalizedPetName-skin:$skinKey") { Utils.randomUuid() }
        displayStack = if (skinTexture.isNotEmpty()) {
            Utils.createSkullFromTexture(skinTexture, profile)
        } else {
            Utils.createSkull("$unlocalizedPetName-skin:$skinKey", null, profile, petTextureData!!)
        }
        applyCustomSkull()
    }

    /** With Custom Pet Skins, a head whose texture has a replacement takes it. */
    private fun applyCustomSkull() {
        if (!OerConfig.customPetSkins || CachedData.customSkullsByName.isEmpty()) return
        val stack = displayStack ?: return
        val value = stack.get(DataComponents.PROFILE)?.partialProfile()?.properties()?.get("textures")?.firstOrNull()?.value() ?: return
        for ((texture, profile) in CachedData.customSkullsByName) {
            if (texture == value) stack.set(DataComponents.PROFILE, profile)
        }
    }

    private fun setRarityColor() {
        color = when (tier.uppercase()) {
            "MYTHIC" -> 0xFFDB64ED.toInt()
            "LEGENDARY" -> 0xFFFF9633.toInt()
            "EPIC" -> 0xFF813BCC.toInt()
            "RARE" -> 0xFF2D63E0.toInt()
            "UNCOMMON" -> 0xFF5BAD2B.toInt()
            else -> COMMON_COLOR
        }
    }

    private fun xpTable(index: Int) = XpTables.PET[index].toDouble()

    private fun updateXpOffset() {
        petXpOffset = xpTable(offset + level - 1) - xpTable(maxOf(offset - 1, 0))
    }

    /** Takes the levels the XP has passed. */
    fun recalculateMaxXp() {
        while (petXp >= totalPetXp) {
            if (level == maxLevel) break
            petXp -= totalPetXp
            lastPetXp -= totalPetXp
            level++
            totalPetXp = xpTable(level + offset) - xpTable(level + offset - 1)
            updateXpOffset()
        }
    }

    fun recalculateXpBounds() {
        totalPetXp = xpTable(level + offset) - xpTable(level + offset - 1)
        updateXpOffset()
    }

    /**
     * A skill XP message ("+12.5 Mining (1,234/5,000)"): adds what the pet gets from it. A pet
     * gets a third outside its own skill (a twelfth from Alchemy and Enchanting), half again from
     * Mining and Fishing, the held item's boost in its skill, and the taming and Beastmaster Crest
     * bonuses. After the first message in a skill, the XP comes from the message's progress.
     */
    fun onXpMessage(message: String) {
        if (lastExpMessage == message) return
        recalculateMaxXp()
        lastExpMessage = message
        val parts = message.replace(",", "").split(" ")
        val gain = parts[0].replace("+", "").toDouble()
        val skill = parts[1]
        val progress = parts[2].replace("(", "").replace(")", "").split("/")
        val current = Utils.parseAbbreviatedNumber(progress[0])
        val needed = Utils.parseAbbreviatedNumber(progress[1])
        if (skill in COSMETIC_SKILLS) return
        if (!lastSkill.equals(skill, ignoreCase = true)) {
            newMultiplier = PersistentValues.tamingMultiplier * ((100.0 + PersistentValues.crestBonus) / 100.0)
            if (properSkill != "all" && !skill.equals(properSkill, ignoreCase = true)) {
                newMultiplier /= 3.0
                if (skill.equals("Alchemy", ignoreCase = true) || skill.equals("Enchanting", ignoreCase = true)) newMultiplier /= 4.0
            }
            if (skill.equals("mining", ignoreCase = true) || skill.equals("fishing", ignoreCase = true)) newMultiplier *= 1.5
            if (skill.equals(properItemSkill, ignoreCase = true)) newMultiplier *= itemXpMultiplier
            petXp += gain * newMultiplier
            if (OerConfig.showExpSharedPets && petList.isNotEmpty()) distributeXp(gain * newMultiplier, skill)
            lastPetXp = petXp
            accPetXp = petXpOffset + petXp
            lastNeededXp = needed
            startXp = current
            lastSkill = skill
        } else {
            // When the skill levels up, only the rest of the old level counts until the next message.
            var gained = if (lastNeededXp != needed) {
                deltaTotalPetXp += lastNeededXp - startXp
                lastNeededXp = needed
                startXp = 0.0
                deltaTotalPetXp
            } else {
                current - startXp + deltaTotalPetXp
            }
            if (gained < 0.0) gained = 0.0
            val xp = gained * newMultiplier
            if (OerConfig.showExpSharedPets && petList.isNotEmpty()) distributeXp(xp, skill)
            petXp = lastPetXp + xp
            accPetXp = petXpOffset + petXp
        }
        recalculateMaxXp()
    }

    /**
     * An Exp Share pet's part of [xp]: a quarter split between the [count] pets, a third of that
     * outside its skill. The skill is compared case-sensitively, so only "all" pets take it whole.
     */
    private fun addXp(xp: Double, count: Int, skill: String) {
        var share = xp / (4 * count)
        if (skill != properSkill && properSkill != "all") share /= 3.0
        petXp = lastPetXp + maxOf(share, 0.0)
        accPetXp = petXpOffset + petXp
        if (petXp < totalPetXp || level == maxLevel) return
        petXp -= totalPetXp
        lastPetXp -= totalPetXp
        level++
        totalPetXp = xpTable(level + offset) - xpTable(level + offset - 1)
        updateXpOffset()
    }

    /** Progress as a percentage with 2 decimals: of the level, or of the whole curve with Use Total Pet Exp. */
    val progressPercent: Float
        get() {
            if (goldenDragon && level == 200) return 100.0f
            if (!goldenDragon && level == 100) return 100.0f
            return if (!OerConfig.useTotalPetExp) {
                Math.round(petXp * 10000.0 / totalPetXp) / 100.0f
            } else {
                Math.round(accPetXp * 10000.0 / maxPetXp) / 100.0f
            }
        }

    fun clearLastXp() {
        lastSkill = ""
        deltaTotalPetXp = 0.0
    }

    /** "§7[Lvl 87] §6Golden Dragon " */
    val namePrefix: String
        get() = "§7[Lvl " + level + "] §" + rarityColorCode + Utils.capitalizeWords(unlocalizedPetName.lowercase().replace("_", " ")) + " "

    /** "§f(§e1,234/5,000§f) §e24.68%", each part only if its setting is on. */
    val xpSuffix: String
        get() = (if (OerConfig.showPetExp) "§f(§e$xpProgressText§f) " else "") + (if (OerConfig.showPercentNeeded) "§e$progressPercent%" else "")

    val displayText: String
        get() = namePrefix + xpSuffix

    private val rarityColorCode: String
        get() = when (tier.uppercase()) {
            "MYTHIC" -> "d"
            "LEGENDARY" -> "6"
            "EPIC" -> "5"
            "RARE" -> "9"
            "UNCOMMON" -> "a"
            else -> "r"
        }

    private val xpProgressText: String
        get() = if (!OerConfig.useTotalPetExp) {
            NUMBER_FORMAT.format(petXp.toLong()) + "/" + NUMBER_FORMAT.format(totalPetXp)
        } else {
            NUMBER_FORMAT.format(accPetXp.toLong()) + "/" + NUMBER_FORMAT.format(maxPetXp)
        }

    /** Sorts by rarity, then level (both highest first). */
    val rarityRank: Int
        get() {
            val rarity = when (tier.uppercase()) {
                "MYTHIC" -> 60000000
                "LEGENDARY" -> 50000000
                "EPIC" -> 40000000
                "RARE" -> 30000000
                "UNCOMMON" -> 20000000
                else -> 10000000
            }
            return -(rarity + level * 10000)
        }

    /** Takes the level and XP of [other] (the same pet read again); the XP only if it isn't maxed. */
    fun copyFrom(other: PetData) {
        level = other.level
        if (!other.maxed) {
            petXp = other.petXp
            totalPetXp = other.totalPetXp
            accPetXp = other.accPetXp
        }
        if (other.itemXpMultiplier != 0.0) itemXpMultiplier = other.itemXpMultiplier
    }

    override fun toString(): String = "$tier:$unlocalizedPetName;$level"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PetData) return false
        return other.itemXpMultiplier == itemXpMultiplier &&
            other.petXp == petXp &&
            other.lastPetXp == lastPetXp &&
            level == other.level &&
            other.totalPetXp == totalPetXp &&
            offset == other.offset &&
            active == other.active &&
            unlocalizedPetName == other.unlocalizedPetName &&
            properSkill == other.properSkill &&
            properItemSkill == other.properItemSkill &&
            tier == other.tier
    }

    override fun hashCode(): Int = Objects.hash(
        unlocalizedPetName, properSkill, properItemSkill, tier, itemXpMultiplier, petXp, lastPetXp, level, totalPetXp, offset, active,
    )

    /** Rarity and level first, then the name; pets equal in all three count as one in [pets]. */
    override fun compareTo(other: PetData): Int =
        rarityRank - other.rarityRank + unlocalizedPetName.replace("_", "").compareTo(other.unlocalizedPetName.replace("_", "")) * 100

    companion object {
        val PET_NAME_PATTERN: Pattern = Pattern.compile("§[0-9a-f]\\[Lvl (?<level>\\d+)] §(?<tierColor>[a-f0-9])(?<petName>(\\w|\\s)+)")
        val PET_SKIN_PATTERN: Pattern = Pattern.compile("\\w+ Pet, (?<skin>.+) Skin")
        val PROGRESS_PATTERN: Pattern = Pattern.compile("Progress to Level (?<level>\\d+): (?<percent>[0-9,.]+)%")
        val XP_LINE_PATTERN: Pattern = Pattern.compile("-------------------- (?<curr>[0-9,.]+)/.+")

        /** XP from level 1 to the last level, by rarity (common to legendary), then the Golden Dragon. */
        private val MAX_XP = intArrayOf(5624785, 8644220, 12626665, 18608500, 25353230, 210255985)
        private val COSMETIC_SKILLS = setOf("Carpentry", "Runecrafting", "Social")
        private val NUMBER_FORMAT: NumberFormat = NumberFormat.getInstance(Locale.US)
        private const val COMMON_COLOR = 0xFFCDD1CB.toInt()
        private const val DEFAULT_HEAD = "bc8ea1f51f253ff5142ca11ae45193a4ad8c3ab5e9c6eec8ba7a4fcb7bac40"

        /** The profile's pets, best first. */
        val pets = TreeSet<PetData>()

        /** Head profile UUIDs by "PET-skin:Skin", so a head keeps its UUID. */
        val petSkins: MutableMap<String, String> = HashMap()

        /** The pets with Exp Share, which get a part of the active pet's XP. */
        val petList: MutableList<PetData> = ArrayList()
        var activePet: PetData? = null

        private var nextIdentifier = 0

        fun resetIdentifiers() {
            nextIdentifier = 0
        }

        private fun maxXpFor(offset: Int): Double = when (offset) {
            0 -> MAX_XP[0]
            6 -> MAX_XP[1]
            11 -> MAX_XP[2]
            16 -> MAX_XP[3]
            20 -> MAX_XP[4]
            else -> 0
        }.toDouble()

        /**
         * A pet from the profile's `pets` (or an item's `petInfo`). The held item's skill boost and
         * Tier Boost count; [register] adds an Exp Share pet to [petList] and an active one as
         * [activePet]. [itemUuid] is used if the JSON has no UUID.
         */
        fun fromApi(json: JsonObject, register: Boolean, itemUuid: String?): PetData {
            val active = json.has("active") && json.get("active").asBoolean
            val type = json.get("type").asString
            val skin = if (json.has("skin") && !json.get("skin").isJsonNull) json.get("skin").asString else null
            var itemSkill = ""
            var itemMultiplier = 1.0
            var tier = Utils.capitalizeWords(json.get("tier").asString.lowercase())
            val exp = json.get("exp").asDouble
            var expShared = false
            if (json.has("heldItem") && !json.get("heldItem").isJsonNull) {
                val heldItem = json.get("heldItem").asString
                if (heldItem.contains("SKILL_BOOST")) {
                    val parts = heldItem.split("_")
                    itemSkill = parts[2].lowercase()
                    when (parts[parts.size - 1].uppercase()) {
                        "COMMON" -> itemMultiplier = 1.2
                        "UNCOMMON" -> itemMultiplier = 1.3
                        "RARE" -> itemMultiplier = 1.4
                        "EPIC" -> itemMultiplier = 1.5
                    }
                }
                if (heldItem == "PET_ITEM_TIER_BOOST") tier = Utils.capitalizeWords(boostedTier(tier).lowercase())
                if (heldItem == "PET_ITEM_EXP_SHARE") expShared = true
            }
            val offset = rarityOffset(tier)
            val maxLevel = if (type == "GOLDEN_DRAGON") 200 else 100
            val level = minOf(levelFor(exp, offset, maxLevel), maxLevel)
            val table = XpTables.PET
            val currentXp: Double
            val levelXp: Double
            if (level != maxLevel) {
                currentXp = exp - table[level + offset - 1] + table[offset]
                levelXp = (table[level + offset] - table[level + offset - 1]).toDouble()
            } else {
                currentXp = exp - table[level + offset - 2] + table[offset] - (table[level + offset - 1] - table[level + offset - 2])
                levelXp = 0.0
            }
            val pet = PetData(type, tier)
            pet.identifier = nextIdentifier++
            pet.offset = offset
            pet.maxPetXp = if (pet.goldenDragon) MAX_XP[5].toDouble() else maxXpFor(offset)
            pet.lastPetXp = currentXp
            pet.petXp = currentXp
            pet.totalPetXp = levelXp
            pet.level = level
            pet.active = active
            pet.updateXpOffset()
            pet.accPetXp = pet.petXpOffset + pet.petXp
            pet.properItemSkill = itemSkill
            pet.itemXpMultiplier = itemMultiplier
            val skill = NeuPetRepo.skill(type)
            pet.properSkill = skill ?: "all"
            pet.buildHead(skin, skill != null)
            pet.setRarityColor()
            pets.add(pet)
            pet.expShared = expShared
            if (json.has("uuid") && !json.get("uuid").isJsonNull) {
                pet.uuid = json.get("uuid").asString
            } else if (itemUuid != null) {
                pet.uuid = itemUuid
            }
            if (!register) return pet
            if (expShared) petList.add(pet)
            if (active) activePet = pet
            return pet
        }

        private fun boostedTier(tier: String): String = when {
            tier.equals("COMMON", ignoreCase = true) -> "UNCOMMON"
            tier.equals("UNCOMMON", ignoreCase = true) -> "RARE"
            tier.equals("RARE", ignoreCase = true) -> "EPIC"
            tier.equals("EPIC", ignoreCase = true) -> "LEGENDARY"
            else -> tier
        }

        /** Where a rarity's levels start in the XP table; mythic shares legendary's. */
        fun rarityOffset(tier: String): Int = when {
            tier.equals("UNCOMMON", ignoreCase = true) -> 6
            tier.equals("RARE", ignoreCase = true) -> 11
            tier.equals("EPIC", ignoreCase = true) -> 16
            tier.equals("LEGENDARY", ignoreCase = true) || tier.equals("MYTHIC", ignoreCase = true) -> 20
            else -> 0
        }

        /** The level reached with [exp], before capping at [maxLevel]. */
        fun levelFor(exp: Double, offset: Int, maxLevel: Int): Int {
            val table = XpTables.PET
            var level = -1
            for (i in offset..maxLevel + offset) {
                level = i - offset
                if (i < table.size && table[i] - table[offset] > exp) break
            }
            return level
        }

        /**
         * A pet from its item in a menu: from the item's `petInfo` if it has one, otherwise from
         * the name ("§7[Lvl 87] §6Bee") and lore. Null if the item isn't a pet.
         */
        fun fromItemStack(stack: ItemStack?, register: Boolean): PetData? {
            stack ?: return null
            val petInfo = Utils.getExtraAttributes(stack)?.getStringOr("petInfo", "") ?: ""
            if (petInfo.isEmpty()) return fromLore(stack, register)
            val itemUuid = Utils.getItemUuid(stack)
            return fromApi(JsonParser.parseString(petInfo).asJsonObject, false, itemUuid.ifEmpty { null })
        }

        private fun fromLore(stack: ItemStack, register: Boolean): PetData? {
            val matcher = PET_NAME_PATTERN.matcher(stack.hoverName.legacyText)
            if (!matcher.find()) return null
            val rarity = Rarity.fromToString("§" + matcher.group("tierColor")) ?: return null
            val pet = PetData(
                matcher.group("petName").trim().uppercase().replace(" ", "_"),
                Utils.capitalizeWords(rarity.displayName.lowercase()),
            )
            pet.level = matcher.group("level").toInt()
            pet.totalPetXp = 0.0
            when (rarity) {
                Rarity.COMMON -> pet.setOffset(0, 0, COMMON_COLOR)
                Rarity.UNCOMMON -> pet.setOffset(6, 1, 0xFF5BAD2B.toInt())
                Rarity.RARE -> pet.setOffset(11, 2, 0xFF2D63E0.toInt())
                Rarity.EPIC -> pet.setOffset(16, 3, 0xFF813BCC.toInt())
                Rarity.LEGENDARY -> pet.setOffset(20, 4, 0xFFFF9633.toInt())
                Rarity.MYTHIC -> pet.setOffset(20, 4, 0xFFDB64ED.toInt())
                else -> {}
            }
            if (pet.goldenDragon) pet.maxPetXp = MAX_XP[5].toDouble()
            var skin: String? = null
            for (line in Utils.getLore(stack)) {
                val text = Utils.stripFormatting(line)
                val xpLine = XP_LINE_PATTERN.matcher(text)
                when {
                    xpLine.find() -> {
                        pet.petXp = xpLine.group("curr").replace(",", "").toDouble()
                        pet.accPetXp = pet.xpTable(pet.offset + pet.level - 1) - pet.xpTable(pet.offset) + pet.petXp
                    }
                    text.contains("Click to") -> {
                        if (text.contains("despawn")) {
                            pet.active = true
                        } else if (text.contains("summon")) {
                            pet.active = false
                        }
                    }
                    text.contains("MAX LEVEL") -> {
                        pet.petXp = 0.0
                        pet.totalPetXp = pet.maxPetXp
                        pet.maxed = true
                    }
                    else -> {
                        val skinMatcher = PET_SKIN_PATTERN.matcher(text)
                        if (skinMatcher.find()) {
                            skin = skinMatcher.group("skin").replace(" ", "")
                            pet.simpleSkinName = skin
                        }
                    }
                }
            }
            pet.updateXpOffset()
            if (pet.totalPetXp == 0.0) {
                pet.totalPetXp = if ((pet.level == 100 && !pet.goldenDragon) || (pet.level == 200 && pet.goldenDragon)) {
                    pet.maxPetXp
                } else {
                    pet.xpTable(pet.level + pet.offset) - pet.xpTable(pet.level + pet.offset - 1)
                }
            }
            val skill = NeuPetRepo.skill(pet.unlocalizedPetName)
            pet.properSkill = skill ?: "all"
            // A skinned pet read from its item keeps the default head (see buildHead).
            pet.petTextureData = if (skin == null && skill != null) NeuPetRepo.head(pet.unlocalizedPetName, pet.tier) ?: DEFAULT_HEAD else DEFAULT_HEAD
            if (register) {
                val skinKey = skin ?: ""
                val profile = petSkins.getOrPut("${pet.unlocalizedPetName}-skin:$skinKey") { Utils.randomUuid() }
                pet.displayStack = Utils.createSkull("${pet.unlocalizedPetName}-skin:$skinKey", null, profile, pet.petTextureData!!)
                pet.applyCustomSkull()
                pets.add(pet)
            }
            if (Utils.getSkyblockId(stack) == "PET") {
                val itemUuid = Utils.getItemUuid(stack)
                if (itemUuid.isNotEmpty()) pet.uuid = itemUuid
            }
            return pet
        }

        private fun PetData.setOffset(offset: Int, maxXpIndex: Int, color: Int) {
            this.offset = offset
            this.maxPetXp = MAX_XP[maxXpIndex].toDouble()
            this.color = color
        }

        private fun distributeXp(xp: Double, skill: String) {
            if (xp < 0.0) return
            val count = petList.size
            for (pet in petList) pet.addXp(xp, count, skill)
        }

        fun refreshAll() {
            for (pet in petList) {
                pet.lastPetXp = pet.petXp
                pet.accPetXp = pet.petXpOffset + pet.petXp
            }
        }

        fun findByString(text: String): PetData? = pets.firstOrNull { it.toString() == text }

        fun findByKey(key: String, skinName: String): PetData? = pets.firstOrNull { it.toString() == key && it.simpleSkinName == skinName }

        /** The pet with this name and rarity colour whose level is closest below (or nearest above) [level]. */
        fun findByLevelNameRarity(level: Int, tierColor: String, petName: String): PetData? {
            val rarity = Rarity.fromToString("§$tierColor") ?: return null
            val tier = Utils.capitalizeWords(rarity.displayName.lowercase())
            val name = petName.trim().uppercase().replace(" ", "_")
            return closestByLevel(pets.filterTo(TreeSet()) { tier == it.tier && name == it.unlocalizedPetName }, level)
        }

        /** The first pet (in [pets] order) whose level difference to [level] is smallest, below 250. */
        private fun closestByLevel(candidates: Collection<PetData>, level: Int): PetData? {
            var best: PetData? = null
            var bestDifference = 250
            for (pet in candidates) {
                val difference = level - pet.level
                if (difference < bestDifference) {
                    bestDifference = difference
                    best = pet
                }
            }
            return best
        }

        /**
         * The known pet [stack] shows: by item UUID, else by name, rarity, level and skin, else the
         * same pet and skin at the closest level.
         */
        fun findMatching(stack: ItemStack?): PetData? {
            stack ?: return null
            if (Utils.getSkyblockId(stack) == "PET") {
                val itemUuid = Utils.getItemUuid(stack)
                if (itemUuid.isNotEmpty()) pets.firstOrNull { it.uuid == itemUuid }?.let { return it }
            }
            if (!stack.has(DataComponents.CUSTOM_NAME)) return null
            val pet = fromItemStack(stack, false) ?: return null
            activePet?.clearLastXp()
            var match = if (pet.simpleSkinName != "") findByKey(pet.toString(), pet.simpleSkinName) else null
            if (match == null) match = findByString(pet.toString())
            if (match != null) return match
            val sameKind = pets.filterTo(TreeSet()) {
                pet.tier == it.tier && pet.unlocalizedPetName == it.unlocalizedPetName && pet.simpleSkinName == it.simpleSkinName
            }
            return closestByLevel(sameKind, pet.level)
        }

        /** Makes the pet [stack] shows the active one (updating the known pet, or adding it). */
        fun setActivePet(stack: ItemStack?) {
            val matching = findMatching(stack)
            if (stack != null && stack.has(DataComponents.CUSTOM_NAME)) {
                val pet = fromItemStack(stack, false)
                activePet = if (matching != null) {
                    if (pet != null) matching.copyFrom(pet)
                    matching
                } else {
                    fromItemStack(stack, true)
                }
            }
            activePet?.clearLastXp()
            refreshAll()
        }

        /** Updates the known pet [stack] shows from it, and returns it. */
        fun updateFromItemStack(stack: ItemStack?): PetData? {
            stack ?: return null
            val matching = findMatching(stack)
            if (!stack.has(DataComponents.CUSTOM_NAME)) return null
            val pet = fromItemStack(stack, false)
            if (matching != null && pet != null) matching.copyFrom(pet)
            return matching
        }

        /**
         * Rebuilds the pets menu order (Pet Order List): page by page (28 pets), the page's pets in
         * their saved order first, then the rest in [pets] order, then pets without a UUID as gaps.
         */
        fun refreshDisplayOrder() {
            try {
                val all = ArrayList(pets)
                val order = ArrayList<String>()
                val pages = (all.size - 1) / 28 + 1
                for (page in 0 until pages) {
                    val pageUuids = ArrayList<String>()
                    for (i in page * 28 until page * 28 + 28) {
                        if (i < all.size) pageUuids.add(all[i].uuid)
                    }
                    val placed = ArrayList<String>()
                    for (saved in OerConfig.petOrderList) {
                        if (saved == "") continue
                        for (uuid in pageUuids) {
                            if (uuid == "" || placed.contains(uuid)) continue
                            if (uuid == saved) {
                                order.add(saved)
                                placed.add(uuid)
                                break
                            }
                        }
                    }
                    pageUuids.removeAll(placed.toSet())
                    var gaps = 0
                    for (uuid in pageUuids) {
                        if (uuid == "") gaps++ else order.add(uuid)
                    }
                    repeat(gaps) { order.add("") }
                }
                OerConfig.petOrderList = order
                if (PetsMenuHandler.active) PetsMenuHandler.screen.layoutPetButtons()
            } catch (_: Exception) {
            }
        }
    }
}
