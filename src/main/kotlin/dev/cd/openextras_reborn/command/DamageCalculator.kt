package dev.cd.openextras_reborn.command

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.data.SpecialPetType
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.settings.KeyValueListEditorScreen
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.EntityDeathStatusEvent
import dev.cd.openextras_reborn.event.entity.EntityHurtStatusEvent
import dev.cd.openextras_reborn.event.game.AttackEntityEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.LivingDeathEvent
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ActionBarListener
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.animal.squid.Squid
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Endermite
import net.minecraft.world.entity.monster.Guardian
import net.minecraft.world.entity.monster.Silverfish
import net.minecraft.world.entity.monster.cubemob.Slime
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton
import net.minecraft.world.entity.monster.spider.Spider
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Damage Calculations: on each hit on a SkyBlock mob, the expected damage worked out from the
 * tab list's Strength and Crit Damage, the weapon's Damage line, enchantments, armour sets,
 * weapon bonuses and the active pet, posted to chat once the server confirms the hit. `/oe
 * damagecalc` sets custom stats or re-runs the last hit.
 *
 * Ported from OpenExtras command.DamageCalculator (with DamageBreakdown, EnchantDamageModifier,
 * WeaponDamageModifier, DamageStatsEditorScreen, DefaultDamageStats and DamageStatsSaveCallback).
 */
object DamageCalculator : ActionBarListener, SlowTickListener {
    @JvmField val MOB_NAMETAG_PATTERN: Pattern = Pattern.compile(
        "(?:§8\\[§7Lv(?<level>\\d+)§8] )?(?:§[0-9a-fl])+(?<name>[^§]+)§r §[0-9a-f](?<hp>[\\d,.mkbMKB]+)(?:§f/§a(?<max>[\\d,.mkbMKB]+))?§c❤",
    )
    private val STRENGTH_PATTERN = Pattern.compile("Strength: ❁(?<str>\\d+)")
    private val CRIT_DAMAGE_PATTERN = Pattern.compile("Crit Damage: ☠(?<cd>\\d+)")
    private val WEAPON_DAMAGE_PATTERN = Pattern.compile("§7Damage: §c\\+(?<dmg>[0-9,.]+).*")
    @JvmField val ACTION_BAR_HEALTH_PATTERN: Pattern = Pattern.compile("§c(?<curr>[\\d,]+)/(?<max>[\\d,]+)❤")
    private val BANK_PATTERN = Pattern.compile("Bank: (?<main>[0-9,.]+[kmbKMB])((?:/)?(?<second>[0-9,.]+[kmbKMB]))?")
    @JvmField val DEFENSE_PATTERN: Pattern = Pattern.compile("§a(?<def>[\\d,]+)§a❈ Defense")
    @JvmField val MULTI_HIT_WEAPONS: Set<String> = setOf("TERMINATOR")

    /** The Combat level the Warrior bonus assumes. */
    private const val COMBAT_LEVEL = 60
    private const val LINE = "§9§m------------------------------"

    /** Steady Ground's skull, as the texture value contains it. */
    private const val ROCK_SKULL_TEXTURE =
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOGNjMWVmNTEzZDVmNjE2Njc1MjQyMTc0YWNkZTdiOWQ2MjU5YTQ3YzRmZThmNmU0YjZlMjA5MjAzMTlkNzA3MyJ9fX0K"

    private var recordedDamageCount = 1
    private val hitCounts = HashMap<Entity, Int>()
    private var breakdown = StringBuilder()
    private var pet: PetData? = null
    private var health = 100
    private var maxHealth = 100

    /** The last mob hit, for `/oe damagecalc resimulate`. */
    var target: Entity? = null
        private set
    private var lastTarget: Entity? = null

    /** Strength and Crit Damage to use instead of the tab list's; -1 is auto. */
    var customStrength = -1
    var customCritDamage = -1
    private var baseMultiplier = 1.0
    private var postMultiplier = 1.0
    private var strength = 0.0
    private var critDamage = 0.0

    /** Breakdowns waiting for the server to confirm the hit, with when they were made. */
    private val pendingBreakdowns = ConcurrentHashMap<LivingEntity, Pair<StringBuilder, Long>>()

    private val mc: Minecraft get() = Minecraft.getInstance()

    fun init() {
        ChatDispatcher.register(this)
        TickDispatcher.register(this)
    }

    /** `/oe damagecalc` with no arguments: edit the custom Strength and Crit Damage. */
    fun openStatsEditor(parent: Screen?): Screen {
        val entries = mutableListOf(
            KeyValueEntry("Strength", customStrength.toString()),
            KeyValueEntry("Crit Damage", customCritDamage.toString()),
        )
        return DamageStatsEditorScreen("Custom Damage Stats", parent, "Stat Name:", "Integer Value: (Set to -1 for Auto)", entries)
            .withSaveCallback { saveCustomStats(entries) }
    }

    private fun saveCustomStats(entries: List<KeyValueEntry>) {
        for (entry in entries) {
            val value = entry.value?.toIntOrNull() ?: continue
            when (entry.key) {
                "Strength" -> {
                    customStrength = value
                    ChatUtils.sendInfo(
                        if (value != -1) "Custom Strength Value Set To: " + HudRenderable.NUMBER_FORMAT.format(value.toLong()) else "Strength Value Set To Auto",
                    )
                }
                "Crit Damage" -> {
                    customCritDamage = value
                    ChatUtils.sendInfo(
                        if (value != -1) "Custom Crit Damage Value Set To: " + HudRenderable.NUMBER_FORMAT.format(value.toLong()) else "Crit Damage Value Set To Auto",
                    )
                }
            }
        }
    }

    @SubscribeEvent
    fun onAttackEntity(event: AttackEntityEvent) {
        val target = event.target
        if (!LocationTracker.onSkyblock || target is ArmorStand || target !is LivingEntity) return
        if (!OerConfig.showDamageCalculations || !target.isAlive) return
        calculate(target)
    }

    @SubscribeEvent
    fun onLivingDeath(event: LivingDeathEvent) {
        if (LocationTracker.onSkyblock && OerConfig.showDamageCalculations) hitCounts.remove(event.entity)
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        if (OerConfig.showDamageCalculations && event.entity === mc.player) {
            hitCounts.clear()
            pendingBreakdowns.clear()
        }
    }

    /** The server confirmed the hit: post its breakdown. */
    @SubscribeEvent
    fun onEntityHurtStatus(event: EntityHurtStatusEvent) {
        if (!OerConfig.showDamageCalculations) return
        val text = pendingBreakdowns[event.entity]?.first?.toString() ?: return
        if (OerConfig.compactDamageText) {
            postHoverable("Recorded Damage #" + recordedDamageCount++ + ": " + className(event.entity), text)
        } else {
            ChatUtils.addMessage(text)
        }
        pendingBreakdowns.remove(event.entity)
    }

    @SubscribeEvent
    fun onEntityDeathStatus(event: EntityDeathStatusEvent) {
        if (OerConfig.showDamageCalculations) pendingBreakdowns.remove(event.entity)
    }

    /** The player's health, for Giant Killer. */
    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!OerConfig.showDamageCalculations) return
        val matcher = ACTION_BAR_HEALTH_PATTERN.matcher(formattedText)
        if (!matcher.find()) return
        health = matcher.group("curr").replace(",", "").toInt()
        maxHealth = matcher.group("max").replace(",", "").toInt()
    }

    /** Hits the server never confirmed are dropped after 1.2 seconds. */
    override fun onTick() {
        if (!OerConfig.showDamageCalculations || pendingBreakdowns.isEmpty()) return
        val now = System.currentTimeMillis()
        pendingBreakdowns.entries.removeIf { now - it.value.second > 1200L }
    }

    /**
     * Re-runs the last hit with the current stats and the multipliers it had. Only once the mob
     * is gone from the world: while it is still loaded nothing is posted.
     */
    fun recalculate() {
        val target = target ?: return
        val level = mc.level ?: return
        if (level.getEntity(target.id) === target) return
        val heldItem = readStats()
        val weaponDamage = weaponDamage(heldItem)
        val strengthMultiplier = 1.0 + strength / 100.0
        val critMultiplier = 1.0 + critDamage / 100.0
        val damage = (5.0 + weaponDamage) * strengthMultiplier * critMultiplier * baseMultiplier * postMultiplier
        startBreakdown(heldItem, target)
        appendTotals(baseMultiplier, postMultiplier, weaponDamage, strengthMultiplier, critMultiplier, damage)
        breakdown.append(LINE)
        if (OerConfig.compactDamageText) {
            postHoverable("Recorded Damage #" + (recordedDamageCount - 1) + " - Resimulated: " + className(target), breakdown.toString())
        } else {
            ChatUtils.addMessage(breakdown.toString())
        }
    }

    /** Works out a hit on [entity] (mobs with at least 20 base health) and keeps it pending. */
    fun calculate(entity: Entity) {
        if (entity !is LivingEntity || Utils.getBaseMaxHealth(entity) < 20.0f) return
        lastTarget = entity
        target = entity
        pet = PetData.activePet
        val heldItem = readStats()
        val weaponDamage = weaponDamage(heldItem)
        val strengthMultiplier = 1.0 + strength / 100.0
        val critMultiplier = 1.0 + critDamage / 100.0
        var level = COMBAT_LEVEL
        var warrior = 0.0
        if (level > 50) {
            warrior += (level - 50) / 100.0
            level = 50
        }
        warrior += level * 4 / 100.0
        val hits = hitCounts[entity] ?: 0
        hitCounts[entity] = hits + 1
        startBreakdown(heldItem, entity)
        var base = addEnchantMultipliers(heldItem, hits)
        appendBaseMultiplier("Warrior", warrior, base)
        base += warrior
        base = applyPetBaseMultiplier(base)
        val (armorBase, armorPost) = armorMultipliers(base, 1.0)
        base = armorBase
        var post = addWeaponMultiplier(heldItem, hits, armorPost)
        post = applyPetPostMultiplier(post)
        val damage = (5.0 + weaponDamage) * strengthMultiplier * critMultiplier * base * post
        appendTotals(base, post, weaponDamage, strengthMultiplier, critMultiplier, damage)
        baseMultiplier = base
        postMultiplier = post
        breakdown.append(LINE)
        pendingBreakdowns[entity] = breakdown to System.currentTimeMillis()
    }

    /**
     * Strength and Crit Damage from the tab list (plus Tarantula Helmet's crit, then the custom
     * values); returns the held item.
     */
    private fun readStats(): ItemStack {
        strength = 0.0
        critDamage = 0.0
        for (info in ScoreboardUtils.getSortedPlayerInfos()) {
            val name = Utils.stripFormatting(ScoreboardUtils.getTabPlayerName(info).trim())
            var matcher = STRENGTH_PATTERN.matcher(name)
            if (matcher.find()) strength = matcher.group("str").toInt().toDouble()
            matcher = CRIT_DAMAGE_PATTERN.matcher(name)
            if (matcher.find()) critDamage = matcher.group("cd").toInt().toDouble()
        }
        val player = mc.player ?: return ItemStack.EMPTY
        if (Utils.getSkyblockId(player.getItemBySlot(EquipmentSlot.HEAD)) == "TARANTULA_HELMET") {
            critDamage += minOf(strength, 1000.0) / 10.0
        }
        if (customStrength != -1) strength = customStrength.toDouble()
        if (customCritDamage != -1) critDamage = customCritDamage.toDouble()
        return player.mainHandItem
    }

    /** The held item's "Damage: +N" lore value (the last such line), rounded. */
    private fun weaponDamage(stack: ItemStack): Double {
        var damage = 0.0
        if (stack.isEmpty) return damage
        for (line in Utils.getLore(stack)) {
            val matcher = WEAPON_DAMAGE_PATTERN.matcher(line)
            if (matcher.find()) damage = matcher.group("dmg").replace(",", "").toDouble().roundToLong().toDouble()
        }
        return damage
    }

    private fun className(entity: Entity): String = entity.javaClass.name.substringAfterLast('.')

    private fun postHoverable(text: String, hover: String) {
        ChatUtils.addMessage(
            TextCompat.fromLegacy(OpenExtrasReborn.CHAT_PREFIX + text).append(
                TextCompat.fromLegacy(" §8(HOVER)").withStyle { it.withHoverEvent(HoverEvent.ShowText(TextCompat.fromLegacy(hover))) },
            ),
        )
    }

    private fun startBreakdown(heldItem: ItemStack, victim: Entity) {
        breakdown = StringBuilder()
        breakdown.append(LINE).append("\n")
        breakdown.append("§3[OE] §aDamage Info Overview").append("\n")
        breakdown.append("§3Basic Info:").append("\n")
        val weapon = if (heldItem.isEmpty) "§7None!" else heldItem.hoverName.legacyText
        breakdown.append(String.format("§f| §cDamager: §f%s - §bWeapon: %s", mc.player?.name?.string, weapon)).append("\n")
        val victimHealth = (victim as? LivingEntity)?.health?.toDouble() ?: 0.0
        breakdown.append(
            String.format(
                "§f| §cVictim: §f%s - §bHealth: §f%s - §bDefense: §f??",
                className(victim), HudRenderable.NUMBER_FORMAT.format(victimHealth),
            ),
        ).append("\n")
        breakdown.append("§f| §cStrength gained from Bestiary§f: §b").append(0).append("\n")
        breakdown.append(String.format("§f| §aEffective Stats§f: §c%,d❁ §e- §9%,d☠", strength.toInt(), critDamage.toInt())).append("\n")
        breakdown.append("§3Damage Multipliers:").append("\n")
    }

    private fun appendTotals(base: Double, post: Double, weaponDamage: Double, strengthMultiplier: Double, critMultiplier: Double, damage: Double) {
        breakdown.append(String.format("§f| §cTotal Base Multiplier§f: %.2f", base)).append("\n")
        breakdown.append(String.format("§f| §cTotal Post Multiplier§f: %.2f", post)).append("\n")
        breakdown.append("§3Final Damage Calculation:").append("\n")
        breakdown.append(String.format("§f| §cBase Damage§f: (5 + %,.2f §aWeapon Damage§f) = §6%,.2f §aBase", weaponDamage, 5.0 + weaponDamage)).append("\n")
        breakdown.append(
            String.format(
                "§f| §cDamage Formula§f: §6%,.2f §aBase §f* (§31 §f+ §3%,.2f §aStrength §f/ §3100§f)  §f* (§31 §f+ §3%,.2f §aCrit§f / §3100§f) §f* §3%,.2f §aBase Mult §f* §3%,.2f §aPost Mult",
                5.0 + weaponDamage, strength, critDamage, base, post,
            ),
        ).append("\n")
        breakdown.append(
            String.format(
                "§f| §cFinal Damage§f: §6%,.2f §f* §3%,.2f §f* §3%,.2f §f* §3%,.2f §f* §3%,.2f §f= §d%,.2f",
                5.0 + weaponDamage, strengthMultiplier, critMultiplier, base, post, damage,
            ),
        ).append("\n")
    }

    private fun appendBaseMultiplier(name: String, value: Double, before: Double) {
        breakdown.append(String.format("§f● §cBase Multiplier§f: §e%s §8- §a%.2f §8(§b%.2f §8→ §b%.2f§8)", name, value, before, before + value)).append("\n")
    }

    private fun appendPostMultiplier(name: String, value: Double, before: Double) {
        breakdown.append(String.format("§f● §cPost Multiplier§f: §e%s §8- §a%.2f §8(§b%.2f §8→ §b%.2f§8)", name, value, before, before + value)).append("\n")
    }

    private fun matchesEntityType(entity: Entity?, types: Array<Class<*>>?): Boolean =
        types == null || types.any { it.isInstance(entity) }

    private fun addEnchantMultipliers(stack: ItemStack, hits: Int): Double {
        var total = 1.0
        if (stack.isEmpty) return total
        val enchantments = Utils.getExtraAttributes(stack)?.getCompoundOrEmpty("enchantments") ?: return total
        for (key in enchantments.keySet()) {
            val enchant = EnchantDamageModifier.byId(key) ?: continue
            val level = enchantments.getIntOr(key, 0)
            val name = enchant.displayName + " " + level
            if (enchant.fixed) {
                if (!matchesEntityType(lastTarget, enchant.targetTypes)) continue
                val value = enchant.multiplierPerLevel * level
                appendBaseMultiplier(name, value, total)
                total += value
            } else {
                val value = conditionalEnchantMultiplier(enchant, level, hits)
                appendBaseMultiplier(name, value, total)
                total += value
            }
        }
        return total
    }

    private fun addWeaponMultiplier(stack: ItemStack, hits: Int, post: Double): Double {
        if (stack.isEmpty) return post
        val weapon = WeaponDamageModifier.bySkyblockId(Utils.getSkyblockId(stack)) ?: return post
        val name = Utils.stripFormatting(stack.hoverName.legacyText)
        if (weapon.fixed) {
            if (!matchesEntityType(lastTarget, weapon.targetTypes)) return post
            appendPostMultiplier(name, weapon.multiplier, post)
            return post + weapon.multiplier
        }
        val value = conditionalWeaponMultiplier(weapon)
        appendPostMultiplier(name, value, post)
        return post + value
    }

    /** Warden Helmet, Crown of Greed, the Tuxedo sets and the Monster Hunter/Raider sets. */
    private fun armorMultipliers(baseIn: Double, postIn: Double): Pair<Double, Double> {
        var base = baseIn
        var post = postIn
        val player = mc.player ?: return base to post
        val helmet = Utils.getSkyblockId(player.getItemBySlot(EquipmentSlot.HEAD))
        val chest = Utils.getSkyblockId(player.getItemBySlot(EquipmentSlot.CHEST))
        val legs = Utils.getSkyblockId(player.getItemBySlot(EquipmentSlot.LEGS))
        val boots = Utils.getSkyblockId(player.getItemBySlot(EquipmentSlot.FEET))
        if (helmet == "WARDEN_HELMET") {
            val value = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.2 / 0.025
            appendBaseMultiplier("Brute Force", value, base)
            base += value
        }
        if (helmet == "CROWN_OF_GREED") {
            appendPostMultiplier("Crown of Greed", 0.25, post)
            post += 0.25
        }
        if (chest.contains("TUXEDO_CHESTPLATE") && legs.contains("TUXEDO_LEGGINGS") && boots.contains("TUXEDO_BOOTS")) {
            fun all(kind: String) = chest.contains(kind) && legs.contains(kind) && boots.contains(kind)
            val value = when {
                all("CHEAP") -> 0.5
                all("FANCY") -> 1.0
                all("ELEGANT") -> 1.5
                else -> 0.0
            }
            if (value != 0.0) appendBaseMultiplier("Tuxedo Bonus", value, base)
            base += value
        }
        if (helmet == "SKELETON_HELMET" && chest == "GUARDIAN_CHESTPLATE" && legs == "CREEPER_LEGGINGS") {
            if (boots == "SPIDER_BOOTS") {
                appendPostMultiplier("Monster Hunter", 0.25, post)
                post += 0.25
            } else if (boots == "TARANTULA_BOOTS") {
                appendPostMultiplier("Monster Raider", 0.35, post)
                post += 0.35
            }
        }
        return base to post
    }

    /** Mobs with a level nametag within [radius] of the last target, one nametag per mob. */
    private fun nearbyMobCount(radius: Double): Int {
        val target = lastTarget ?: return 0
        val level = mc.level ?: return 0
        val box = AABB(target.x - radius, target.y - radius, target.z - radius, target.x + radius, target.y + radius, target.z + radius)
        val seen = HashSet<ArmorStand>()
        var count = 0
        for (entity in level.getEntitiesOfClass(LivingEntity::class.java, box)) {
            val stands = Utils.getArmorStandsAbove(entity) ?: continue
            for (stand in stands) {
                if (MOB_NAMETAG_PATTERN.matcher(stand.customName.legacyText).find() && stand !in seen) {
                    seen.add(stand)
                    count++
                    break
                }
            }
        }
        return count
    }

    private fun applyPetBaseMultiplier(base: Double): Double {
        val pet = pet ?: return base
        val type = pet.petType ?: return base
        when (type) {
            SpecialPetType.LION -> {
                breakdown.append(String.format("§f● §cBase Multiplier§f: §e%s §8- §aIncreased First Strike, Triple Strike, Combo", "Pet: First Pounce"))
                    .append("\n")
            }
            SpecialPetType.TIGER -> {
                if (pet.tier.equals("LEGENDARY", ignoreCase = true) && nearbyMobCount(15.0) == 1) {
                    val value = pet.level * 0.002
                    appendBaseMultiplier("Pet: Apex Predator", value, base)
                    return value + base
                }
                appendBaseMultiplier("Pet: Apex Predator", 0.0, base)
            }
            SpecialPetType.PIGMAN -> if (pet.tier.equals("LEGENDARY", ignoreCase = true)) {
                // A nametag without a level counts as a giant too.
                val value = 0.0025 * pet.level
                for (stand in lastTarget?.let { Utils.getArmorStandsAbove(it) }.orEmpty()) {
                    val matcher = MOB_NAMETAG_PATTERN.matcher(stand.customName.legacyText)
                    if (!matcher.find()) continue
                    val mobLevel = matcher.group("level")
                    if (mobLevel == null || (mobLevel.toIntOrNull() ?: continue) >= 100) {
                        appendBaseMultiplier("Pigman Giant Slayer", value, base)
                        return value + base
                    }
                }
                appendBaseMultiplier("Pet: Giant Slayer", 0.0, base)
            }
            SpecialPetType.GDRAG -> {
                for (info in ScoreboardUtils.getSortedPlayerInfos()) {
                    val name = Utils.stripFormatting(ScoreboardUtils.getTabPlayerName(info).trim())
                    val matcher = BANK_PATTERN.matcher(name)
                    if (!matcher.find()) continue
                    var bank = Utils.parseAbbreviatedNumber(matcher.group("main"))
                    matcher.group("second")?.let { bank += Utils.parseAbbreviatedNumber(it) }
                    val value = bank * 0.002
                    appendBaseMultiplier("Pet: Legendary Treasure", value, base)
                    return value + base
                }
            }
            else -> {}
        }
        return base
    }

    private fun applyPetPostMultiplier(post: Double): Double {
        val pet = pet ?: return post
        val type = pet.petType ?: return post
        val target = lastTarget
        fun bonus(name: String, value: Double, applies: Boolean): Double {
            val gained = if (applies) value else 0.0
            appendPostMultiplier(name, gained, post)
            return post + gained
        }
        return when (type) {
            SpecialPetType.ENDER_DRAGON ->
                bonus("Pet: End Strike", pet.level / 400.0, target is EnderDragon || target is Enderman || target is Endermite)
            SpecialPetType.WITHER_SKELETON ->
                bonus("Pet: Wither Blood", pet.level / 200.0, target is WitherSkeleton || target is WitherBoss)
            SpecialPetType.MAGMA_CUBE -> bonus("Pet: Salt Blade", pet.level / 400.0, target is Slime)
            SpecialPetType.GOLEM -> {
                val player = mc.player ?: return post
                bonus("Pet: Last Stand", pet.level * 0.003, player.health / Utils.getBaseMaxHealth(player) - 0.15 <= 0.0)
            }
            SpecialPetType.ZOMBIE -> bonus("Pet: Rotten Blade", pet.level * 0.0025, target is Zombie)
            SpecialPetType.ROCK -> {
                val mount = mc.player?.vehicle
                val onRock = pet.tier.equals("LEGENDARY", ignoreCase = true) && mount is ArmorStand &&
                    EquipmentSlot.entries.any { slot ->
                        val stack = mount.getItemBySlot(slot)
                        stack.`is`(Items.PLAYER_HEAD) && Utils.getSkullTexture(stack)?.contains(ROCK_SKULL_TEXTURE) == true
                    }
                bonus("Pet: Steady Ground", pet.level * 0.003, onRock)
            }
            else -> post
        }
    }

    private fun conditionalEnchantMultiplier(enchant: EnchantDamageModifier, level: Int, hits: Int): Double {
        val target = lastTarget as? LivingEntity ?: return 0.0
        val baseMaxHealth = Utils.getBaseMaxHealth(target)
        return when (enchant) {
            EnchantDamageModifier.GIANT_KILLER -> {
                val ownHealth = minOf(health, maxHealth)
                val value = minOf((target.health - ownHealth) / ownHealth * 0.1 * level, 0.05 * level)
                maxOf(0.0, value)
            }
            EnchantDamageModifier.EXECUTE -> maxOf((baseMaxHealth - target.health) / baseMaxHealth * 0.2 * level, 0.0)
            EnchantDamageModifier.PROSECUTE -> minOf(target.health / baseMaxHealth * 0.1 * level, 0.35)
            EnchantDamageModifier.FIRST_STRIKE -> if (hits != 0) 0.0 else 0.25 * level * (1.0 + 2.0 * lionBonus(ignoreCase = true))
            EnchantDamageModifier.TRIPLE_STRIKE -> if (hits >= 3) 0.0 else 0.1 * level * (1.0 + 2.0 * lionBonus(ignoreCase = false))
            EnchantDamageModifier.SWARM -> nearbyMobCount(10.0).let { (it - 1).coerceIn(0, 16) } * 0.0125 * level
            else -> 0.0
        }
    }

    /** First Pounce's strike bonus: 0.0075 per level at Rare, 0.01 at Epic and Legendary. */
    private fun lionBonus(ignoreCase: Boolean): Double {
        val pet = pet ?: return 0.0
        if (pet.petType != SpecialPetType.LION) return 0.0
        return when {
            pet.tier.equals("RARE", ignoreCase) -> 0.0075 * pet.level
            pet.tier.equals("EPIC", ignoreCase) || pet.tier.equals("LEGENDARY", ignoreCase) -> pet.level / 100.0
            else -> 0.0
        }
    }

    private fun conditionalWeaponMultiplier(weapon: WeaponDamageModifier): Double {
        val player = mc.player ?: return 0.0
        when (weapon) {
            WeaponDamageModifier.LIVID_DAGGER -> {
                val target = lastTarget as? LivingEntity ?: return 0.0
                var targetYaw = target.yHeadRot % 360.0f
                if (targetYaw < 0.0f) targetYaw += 360.0f
                var ownYaw = player.yHeadRot % 360.0f
                if (ownYaw < 0.0f) ownYaw += 360.0f
                // Hit from behind.
                if (abs(ownYaw - targetYaw) < 80.0f) return 1.0
            }
            WeaponDamageModifier.PRISMARINE_BLADE -> {
                val level = mc.level ?: return 0.0
                return if (level.getBlockState(player.blockPosition()).`is`(Blocks.WATER)) 2.0 else 0.0
            }
            else -> {}
        }
        return 0.0
    }
}

/** Enchantments that raise the base multiplier, by SkyBlock id (the name in snake case). */
private enum class EnchantDamageModifier(
    val displayName: String,
    val multiplierPerLevel: Double = 0.0,
    vararg types: Class<*>,
) {
    SHARPNESS("Sharpness", 0.05),
    SMITE("Smite", 0.08, AbstractSkeleton::class.java, WitherBoss::class.java, Zombie::class.java),
    BANE_OF_ARTHROPODS("Bane of Arthropods", 0.08, Spider::class.java, Silverfish::class.java),
    GIANT_KILLER("Giant Killer"),
    TITAN_KILLER("Titan Killer"),
    ENDER_SLAYER("Ender Slayer", 0.12, Enderman::class.java, EnderDragon::class.java),
    DRAGON_HUNTER("Dragon Hunter", 0.08, EnderDragon::class.java),
    EXECUTE("Execute"),
    PROSECUTE("Prosecute"),
    CUBISM("Cubism", 0.1, Creeper::class.java, Slime::class.java),
    FIRST_STRIKE("First Strike"),
    TRIPLE_STRIKE("Triple Strike"),
    IMPALING("Impaling", 0.125, Guardian::class.java, Squid::class.java),
    POWER("Power", 0.125),
    SNIPE("Snipe"),
    SWARM("Ultimate Swarm"),
    ;

    /** A flat bonus per level (against [targetTypes], or any mob when null). */
    val fixed: Boolean = multiplierPerLevel != 0.0
    val targetTypes: Array<Class<*>>? = if (types.isEmpty()) null else arrayOf(*types)

    companion object {
        fun byId(id: String): EnchantDamageModifier? = entries.firstOrNull { it.displayName.lowercase().replace(" ", "_") == id }
    }
}

/** Weapons that raise the post multiplier, by SkyBlock item id. */
private enum class WeaponDamageModifier(
    val itemId: String,
    val multiplier: Double = 0.0,
    vararg types: Class<*>,
) {
    SPIDER_SWORD("SPIDER_SWORD", 1.0, Spider::class.java, Silverfish::class.java),
    UNDEAD_SWORD("UNDEAD_SWORD", 1.0, AbstractSkeleton::class.java, WitherBoss::class.java, Zombie::class.java, ZombifiedPiglin::class.java),
    END_SWORD("END_SWORD", 1.0, Endermite::class.java, Enderman::class.java, EnderDragon::class.java),
    PRISMARINE_BLADE("PRISMARINE_BLADE"),
    REVENANT_FALCHION("REVENANT_SWORD", 1.5, Zombie::class.java),
    REAPER_FALCHION("REAPER_SWORD", 2.0, Zombie::class.java),
    AXE_OF_THE_SHREDDED("AXE_OF_THE_SHREDDED", 2.5, Zombie::class.java),
    SCORPION_FOIL("SCORPION_FOIL", 2.5, Spider::class.java),
    SWORD_OF_REVELATIONS("SWORD_OF_REVELATIONS"),
    DAEDALUS_AXE("DAEDALUS_AXE"),
    LIVID_DAGGER("LIVID_DAGGER"),
    NECRON_BLADE_UNREFINED("NECRON_BLADE", 0.5, WitherBoss::class.java),
    HYPERION("HYPERION", 0.5, WitherBoss::class.java),
    ASTRAEA("ASTRAEA", 0.5, WitherBoss::class.java),
    SCYLLA("SCYLLA", 0.5, WitherBoss::class.java),
    VALKYRIE("VALKYRIE", 0.5, WitherBoss::class.java),
    ;

    /** A flat bonus (against [targetTypes], or any mob when null). */
    val fixed: Boolean = multiplier != 0.0
    val targetTypes: Array<Class<*>>? = if (types.isEmpty()) null else arrayOf(*types)

    companion object {
        fun bySkyblockId(id: String): WeaponDamageModifier? = entries.firstOrNull { it.itemId == id }
    }
}

/** The custom stats list: only the rows and Edit Setting work (no adding, removing or moving). */
private class DamageStatsEditorScreen(
    title: String, parentScreen: Screen?, keyLabel: String, valueLabel: String, entries: MutableList<KeyValueEntry>,
) : KeyValueListEditorScreen(title, parentScreen, keyLabel, valueLabel, entries) {
    override fun initGui() {
        super.initGui()
        for (button in buttonList) {
            if (button.id < 100 && button.id != 2) button.enabled = false
        }
    }

    override fun onCustomButton(button: LegacyButton) {
        if (button.id == 2 || button.id > 100) super.onCustomButton(button)
    }

    override fun actionPerformed(button: LegacyButton) {
        if (button.id == 2 || button.id > 100) super.actionPerformed(button)
    }
}
