package dev.cd.openextras_reborn.skyblock.misc

import com.google.gson.JsonParser
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.command.RepartyHandler
import dev.cd.openextras_reborn.common.data.BestiaryUtils
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.gui.LegacyCheckBox
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.ItemValueUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.OeSounds
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.ScoreboardUtils
import dev.cd.openextras_reborn.common.util.SkyblockItem
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.LeftClickEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.TabListUpdateEvent
import dev.cd.openextras_reborn.event.container.ChestSlotDrawEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.SlotDrawEvent
import dev.cd.openextras_reborn.event.game.ArrowLooseEvent
import dev.cd.openextras_reborn.event.game.ArrowNockEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.service.PartyFinderFilter
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ActionBarListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.StainedGlassPaneBlock
import java.awt.Color
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.Objects
import java.util.TreeSet
import java.util.regex.Matcher
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The general SkyBlock features: item ability cooldowns (shorter for dungeon Mages), the Wither
 * Shield timer, tooltip extras (pet candy, NPC price, end dates, master souls, item counters), the
 * low-health and dead-teammate vignettes, the bestiary from the tab list, custom chat
 * notifications and filters, Jerry alerts, scam warnings, the selected arrow count, Spirit Leap
 * names, Party Finder colours, item rarity backgrounds, the chest profit list, the Legion and
 * Dolphin counters, health and defense without abbreviations, and seven slot highlighters.
 *
 * Ported from OpenExtras skyblock.misc.GeneralFeatures.
 */
object GeneralFeatures : TickListener, ActionBarListener {
    private val DURATION_PATTERN = Pattern.compile(
        "(?<type>Remaining| in|Duration|\\():(?<days> \\d{1,4}d)?(?<hours> \\d{1,4}h)?(?<minutes> \\d{1,4}m)?(?<seconds> \\d{1,4}s)?(?<close>\\))?",
    )
    private val ABILITY_PATTERN = Pattern.compile("Ability: (?<ability>.*) RIGHT CLICK")
    private val COOLDOWN_PATTERN = Pattern.compile("Cooldown: (?<time>\\d*)s")
    private val PLACEHOLDER_PATTERN = Pattern.compile("\\{(?<name>\\w+)}")
    private val RANKED_CHAT_PATTERN = Pattern.compile("^(?<rank>\\[VIP\\+?]|\\[MVP\\+{0,2}])?( )?(?<name>\\w{2,16}): (?<msg>.*)")
    private val COLORED_CHAT_PATTERN = Pattern.compile(
        "^(§[0-9a-f])+(?<rank>\\[VIP(§[0-9a-f])?\\+?(§[0-9a-f])?]|\\[MVP(§[0-9a-f])?\\+{0,2}(§[0-9a-f])?])?( )?(?<name>[\\w_]{2,16})(§[f7]): (?<msg>.*)",
    )
    private val PROGRESS_PATTERN = Pattern.compile("(?<curr>\\d+)/(?<max>\\d+)")
    private val COLOR_BRACKET_PATTERN = Pattern.compile("§(?<color>[0-9a-f])\\[")
    private val BESTIARY_FAMILY_PATTERN =
        Pattern.compile(" (?<family>[\\w\\s]+) (?<level>\\d+): (?:((?<curr>[\\d,]+)/(?<max>[\\d,]+))|(MAX))")

    // TODO(port-link): DamageCalculator.ACTION_BAR_HEALTH_PATTERN, DEFENSE_PATTERN and MULTI_HIT_WEAPONS
    private val ACTION_BAR_HEALTH_PATTERN = Pattern.compile("§c(?<curr>[\\d,]+)/(?<max>[\\d,]+)❤")
    private val DEFENSE_PATTERN = Pattern.compile("§a(?<def>[\\d,]+)§a❈ Defense")
    private val MULTI_HIT_WEAPONS = setOf("TERMINATOR")

    // TODO(port-link): FishingFeatures.SEA_CREATURE_MESSAGES.containsKey(text)
    private fun isSeaCreatureMessage(@Suppress("UNUSED_PARAMETER") text: String) = false

    // TODO(port-link): DungeonFeatures.lastDoorOpener
    private val lastDoorOpener: String get() = ""

    private class ChestProfit(val text: String, val value: Double, val stack: ItemStack?)

    /** Highest value first; equal values by the stacks' hashes, so different stacks both stay. */
    private val PROFIT_ORDER = Comparator<ChestProfit> { a, b ->
        val diff = (b.value - a.value).toInt()
        if (diff == 0) Objects.hash(b.stack) - Objects.hash(a.stack) else diff
    }

    private var chestProfits = TreeSet(PROFIT_ORDER)
    private var profitText = ""
    private var profitCheckBox: LegacyCheckBox? = null
    private var lastChest: ContainerScreen? = null
    private var lastArrowUpdate = -1L
    private var lowHealthVignette = 0.0f
    private var dungeonVignette = 0.0
    private var hidingPlayerInfo = false

    var abilityCooldowns: List<AbilityCooldown> = ArrayList()
        private set

    private lateinit var itemCooldownHud: ItemCooldownHud
    private lateinit var witherShieldHud: WitherShieldHud
    private lateinit var legionHud: CounterHud
    private lateinit var dolphinHud: CounterHud

    fun init() {
        SkillTrackerHud()
        witherShieldHud = WitherShieldHud()
        CustomSkillHud()
        itemCooldownHud = ItemCooldownHud()
        legionHud = CounterHud.legion()
        dolphinHud = CounterHud.dolphin()
        JerryTimerHud()
        BestiaryTrackerHud()
        TickDispatcher.register(this)
        ChatDispatcher.register(this)
        registerHighlighters()
        // 1.8.9 drew the vignettes after the experience bar.
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.EXPERIENCE_LEVEL,
            Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "vignettes"),
        ) { graphics, _ -> drawVignettes(graphics) }
    }

    private fun drawVignettes(graphics: net.minecraft.client.gui.GuiGraphicsExtractor) {
        if (!OerConfig.guiDisplay) return
        if (OerConfig.moveExpBar && lowHealthVignette != 0.0f) RenderUtils.drawVignette(graphics, 1.0f, 0.0f, 0.0f, lowHealthVignette)
        if (MiscFeatures.inDungeon && OerConfig.dungeonPlayerTracking && dungeonVignette != 0.0) {
            RenderUtils.drawVignette(graphics, 1.0f, 0.0f, 0.0f, dungeonVignette.toFloat())
        }
    }

    private fun parseDigits(text: String): Int = try {
        text.replace(Regex("[^0-9]"), "").trim().toInt()
    } catch (_: Exception) {
        0
    }

    /** Dead-teammate vignette, Legion and Dolphin counts, from the players nearby that are in the tab list. */
    private fun updateDungeonPlayers() {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return
        val self = mc.player ?: return
        ScoreboardUtils.updateTabPlayers()
        val players = level.players().filter { it is RemotePlayer && it.uuid.version() != 2 && ScoreboardUtils.isPlayerInTab(it.name.string) }
        if (OerConfig.dungeonPlayerTracking && MiscFeatures.inDungeon) {
            val me = DungeonScoreCalculator.self
            if (me != null && me.className != "Tank") {
                var distanceSq = 2500.0
                for (player in players) {
                    if (player.name.string in DungeonScoreCalculator.deadPlayers) distanceSq = min(distanceSq, player.distanceToSqr(self))
                }
                val distance = sqrt(distanceSq)
                dungeonVignette = when {
                    distance >= 40.0 -> 2.0
                    distance >= 30.0 -> 0.012 * distance + 0.75
                    distance > 25.0 -> 0.001 * distance + 0.1
                    else -> 0.0
                }
            } else {
                dungeonVignette = 0.0
            }
        }
        if (OerConfig.showLegionCounter) updateLegion(self, players)
        if (OerConfig.showDolphinPetDisplay) updateDolphin(self, players)
    }

    /** Legion: 0.07% per level per player within 30 blocks, at most 20 players. */
    private fun updateLegion(self: Player, players: List<Player>) {
        var legionLevel = 0
        for (slot in arrayOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)) {
            val enchantments = Utils.getExtraAttributes(self.getItemBySlot(slot))?.getCompoundOrEmpty("enchantments") ?: continue
            legionLevel += enchantments.getIntOr("ultimate_legion", 0)
        }
        if (legionLevel == 0) {
            legionHud.count = 0
            legionHud.percentText = "0.00%"
            return
        }
        val count = min(players.count { it.distanceToSqr(self) < 900.0 }, 20)
        legionHud.count = count
        legionHud.percentText = Utils.truncateOrPadZeros((legionLevel * 0.07 * count).toString(), 4) + "%"
    }

    /** Dolphin pet: level/20 % per player within 10 blocks, capped by rarity. */
    private fun updateDolphin(self: Player, players: List<Player>) {
        val pet = PetData.activePet
        if (pet == null || pet.unlocalizedPetName != "DOLPHIN") {
            dolphinHud.count = 0
            dolphinHud.percentText = "0.00%"
            return
        }
        val cap = when {
            pet.tier.equals("COMMON", ignoreCase = true) -> 15
            pet.tier.equals("UNCOMMON", ignoreCase = true) || pet.tier.equals("RARE", ignoreCase = true) -> 20
            else -> 25
        }
        val count = players.count { it.distanceToSqr(self) < 100.0 }
        dolphinHud.count = count
        dolphinHud.percentText = Utils.truncateOrPadZeros(min(cap.toDouble(), pet.level / 20.0 * count).toString(), 4) + "%"
    }

    /** The chest's items by value (or Crimson essence), and the total. */
    private fun calculateChestProfit(chest: ContainerScreen) {
        val items = TreeSet(PROFIT_ORDER)
        val essence = LinkedHashMap<SkyblockItem, Int>()
        var total = 0.0
        val container = chest.menu.container
        for (i in 0 until container.containerSize) {
            val stack = container.getItem(i)
            if (stack.isEmpty) continue
            if (OerConfig.calculateEssenceInstead) {
                val item = SkyblockItem.ITEMS_BY_ID[Utils.getSkyblockId(stack)] ?: continue
                if (item.crimsonEssence != 0) essence.merge(item, 1, Int::plus)
            } else {
                val value = ItemValueUtils.getStackValue(stack)
                if (value != 0.0) {
                    val name = Utils.truncate(TextCompat.formattedText(stack.hoverName), 18).trim()
                    items.add(ChestProfit(name + " §a- " + HudRenderable.formatCompact(value), value, stack))
                }
                total += value
            }
        }
        if (OerConfig.calculateEssenceInstead) {
            for ((item, count) in essence) {
                val name = Utils.truncate("§7${count}x " + (item.rarity?.chatColor?.toString() ?: "") + item.name, 22).trim()
                val value = item.crimsonEssence.toLong() * count.toDouble()
                items.add(ChestProfit(name + " §a- " + HudRenderable.formatCompact(value), value, null))
                total += value
            }
            profitText = "§aEssence: " + HudRenderable.formatCompact(total)
        } else {
            profitText = "§aTotal: " + HudRenderable.formatCompact(total)
        }
        chestProfits = items
        lastChest = chest
    }

    /** Takes a shot arrow off the quiver count, unless Infinite Quiver (3% a level) saved it. */
    private fun updateArrowCount(stack: ItemStack) {
        val now = System.currentTimeMillis()
        if (now - lastArrowUpdate < 180L) return
        lastArrowUpdate = now
        val extraAttributes = Utils.getExtraAttributes(stack) ?: return
        val infiniteQuiver = extraAttributes.getCompoundOrEmpty("enchantments").getIntOr("infinite_quiver", 0)
        if (1.0 - infiniteQuiver * 0.03 >= Math.random()) {
            CachedData.quiverArrows.computeIfPresent(SelectedArrowHud.selectedArrowName) { _, count -> maxOf(count - 1, 0) }
        }
    }

    /** The held item's ability and cooldown from its lore (the Conjuring Sword's is fixed at 25 s). */
    fun parseAbilityCooldown(heldItem: ItemStack) {
        var ability: String? = null
        var cooldown: Int? = null
        for (line in Utils.getLore(heldItem)) {
            if (line.startsWith("§6Ability:")) {
                val matcher = ABILITY_PATTERN.matcher(Utils.stripFormatting(line))
                if (matcher.find()) ability = matcher.group("ability")
            } else if (line.startsWith("§8Cooldown")) {
                val matcher = COOLDOWN_PATTERN.matcher(Utils.stripFormatting(line))
                if (matcher.find()) cooldown = matcher.group("time").toInt()
            }
        }
        if (cooldown != null && ability != null) {
            addAbilityCooldown(cooldown.toDouble(), ability, false)
        } else if (Utils.getSkyblockId(heldItem) == "CONJURING_SWORD") {
            addAbilityCooldown(25.0, "Guided Sheep", true)
        }
    }

    /**
     * A cooldown of [seconds] for [name]. A dungeon Mage's cooldowns are 25% + half their class
     * level % shorter, 25% more as the only Mage.
     */
    fun addAbilityCooldown(seconds: Double, name: String, messageSeen: Boolean) {
        val existing = abilityCooldowns.firstOrNull { it.name == name }
        val add = existing == null || (!messageSeen && OerConfig.trackAbilityMessages)
        var multiplier = 1.0
        if (MiscFeatures.inDungeon) {
            val self = DungeonScoreCalculator.self
            if (self != null && self.className == "Mage") {
                val mages = DungeonScoreCalculator.partyMembers.values.count { it.className == "Mage" }
                multiplier = 1.0 - (25 + self.level / 2 + (if (mages == 1) 25 else 0)) / 100.0
            }
        }
        if (add) abilityCooldowns = abilityCooldowns + AbilityCooldown(name, (System.currentTimeMillis() + 1000.0 * seconds * multiplier).toLong(), messageSeen)
    }

    private fun registerHighlighters() {
        SlotHighlighter.addBackgroundHighlighter(::hotmPerkColor)
        SlotHighlighter.addBackgroundHighlighter(::autopetColor)
        SlotHighlighter.addBackgroundHighlighter(::hubColor)
        SlotHighlighter.addBackgroundHighlighter(::commissionColor)
        SlotHighlighter.addBackgroundHighlighter(::armorColor)
        SlotHighlighter.addBackgroundHighlighter(::doorOpenerColor)
        SlotHighlighter.addBackgroundHighlighter(::hexColor)
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onItemTooltip(event: ItemTooltipEvent) {
        if (event.itemStack.isEmpty || !LocationTracker.onSkyblock) return
        try {
            val skyblockId = Utils.getSkyblockId(event.itemStack)
            val extraAttributes = Utils.getExtraAttributes(event.itemStack)
            if (OerConfig.fixCandyLore && skyblockId == "PET") addCandyLine(event, extraAttributes)
            if (OerConfig.showNpcSellPrice) {
                val item = SkyblockItem.ITEMS_BY_ID[skyblockId]
                if (item != null && item.npcSellPrice != 0.0) {
                    val index = event.toolTip.size - if (Minecraft.getInstance().options.advancedItemTooltips) 3 else 1
                    if (event.toolTip.isNotEmpty() && index >= 0 && event.itemStack.count > 0) {
                        event.toolTip.add(index, "§3NPC Price: §a" + HudRenderable.NUMBER_FORMAT.format(item.npcSellPrice * event.itemStack.count))
                    }
                }
            }
            if (OerConfig.extraTooltipInfo) addEndDates(event)
            if (OerConfig.displayMasterSouls && extraAttributes != null && extraAttributes.contains("necromancer_souls")) markMasterSouls(event, extraAttributes)
        } catch (_: Exception) {
        }
    }

    /** "(n/10) Pet Candy Used" above the level progress, if Hypixel left it out. */
    private fun addCandyLine(event: ItemTooltipEvent, extraAttributes: net.minecraft.nbt.CompoundTag?) {
        var index = 100
        for (i in event.toolTip.indices.reversed()) {
            val cleanText = Utils.stripFormatting(event.toolTip[i])
            if (cleanText.contains("Pet Candy Used")) return
            if (cleanText.contains("MAX LEVEL") || cleanText.contains("Progress to Level") || cleanText.contains("Right-click")) index = i
        }
        if (extraAttributes == null || !extraAttributes.contains("petInfo")) return
        val json = JsonParser.parseString(extraAttributes.getStringOr("petInfo", "")).asJsonObject
        if (!json.has("candyUsed")) return
        val candyUsed = json.get("candyUsed").asInt
        if (candyUsed != 0 && index != 100 && index >= 2) {
            event.toolTip.add(index, "")
            event.toolTip.add(index, "§a($candyUsed/10) Pet Candy Used")
        }
    }

    /** Lines with a time left get the date and time it ends instead. */
    private fun addEndDates(event: ItemTooltipEvent) {
        for (i in event.toolTip.indices) {
            val text = Utils.stripFormatting(event.toolTip[i])
            val matcher = DURATION_PATTERN.matcher(text)
            if (!matcher.find()) continue
            val label = when (matcher.group("type")) {
                "Duration" -> "§aExpires At"
                " in" -> text.replace(DURATION_PATTERN.pattern().toRegex(), "") + " at"
                else -> "§aEnds At"
            }
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = System.currentTimeMillis()
            matcher.group("days")?.let { calendar.add(Calendar.DATE, parseDigits(it)) }
            matcher.group("hours")?.let { calendar.add(Calendar.HOUR, parseDigits(it)) }
            matcher.group("minutes")?.let { calendar.add(Calendar.MINUTE, parseDigits(it)) }
            matcher.group("seconds")?.let { calendar.add(Calendar.SECOND, parseDigits(it)) }
            event.toolTip[i] = label + ": §f" + SimpleDateFormat("MM/dd/yy hh:mm:ss a").format(calendar.time)
        }
    }

    /** "(Master)" in front of the absorbed souls that came from Master Mode. */
    private fun markMasterSouls(event: ItemTooltipEvent, extraAttributes: net.minecraft.nbt.CompoundTag) {
        val souls = extraAttributes.getListOrEmpty("necromancer_souls")
        val master = BooleanArray(souls.size) { souls.getCompoundOrEmpty(it).getStringOr("mob_id", "").contains("MASTER") }
        var firstSoulLine = -1
        for (i in event.toolTip.indices) {
            val line = event.toolTip[i]
            if (firstSoulLine < 0) {
                if (line.contains("Absorbed Souls:")) firstSoulLine = i + 1
                continue
            }
            val soul = i - firstSoulLine
            if (soul in master.indices && master[soul] && line.startsWith("§5§o§8- ")) {
                event.toolTip[i] = "§5§o§8- §d(Master) " + line.split("§5§o§8- ", limit = 2)[1]
            }
        }
    }

    @SubscribeEvent
    fun onTabListUpdate(event: TabListUpdateEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.bestiaryTracker) return
        for (entry in event.entries) {
            val cleanText = Utils.stripFormatting(entry)
            if (!cleanText.startsWith(" ")) continue
            val matcher = BESTIARY_FAMILY_PATTERN.matcher(cleanText)
            if (!matcher.find()) continue
            val family = matcher.group("family")
            val progress = BestiaryUtils.PROGRESS_BY_MOB.values.firstOrNull { it.mob.displayName == family } ?: continue
            val level = matcher.group("level").toIntOrNull() ?: return
            val current = matcher.group("curr")
            if (current != null) {
                try {
                    progress.set(level, current.replace(",", "").toInt(), matcher.group("max").replace(",", "").toInt(), false)
                } catch (_: NumberFormatException) {
                }
            } else {
                progress.set(level, 0, 0, true)
            }
        }
    }

    override fun onTick() {
        val mc = Minecraft.getInstance()
        while (ChatUtils.pendingMessages.isNotEmpty()) ChatUtils.displayMessage(ChatUtils.pendingMessages.poll())
        val player = mc.player ?: return
        lowHealthVignette = 2.0f * ((player.maxHealth - player.health) / player.maxHealth)
        val now = System.currentTimeMillis()
        // Cooldowns whose "used" message never came within a second are dropped.
        abilityCooldowns = abilityCooldowns.filter { !it.isExpired && !(now - 1000L > it.startTime && !it.messageSeen) }
        var widest = 0
        for (cooldown in abilityCooldowns) {
            if (!OerConfig.trackAbilityMessages || cooldown.messageSeen) widest = maxOf(mc.font.width(cooldown.name), widest)
        }
        itemCooldownHud.displayWidth = maxOf(120, widest + mc.font.width(" : Ready!"))
        ScoreboardUtils.updateTabList()
        if (LocationTracker.onSkyblock && (OerConfig.dungeonPlayerTracking || OerConfig.showLegionCounter || OerConfig.showDolphinPetDisplay)) {
            updateDungeonPlayers()
        }
    }

    /** Matches "r:regex", "s:prefix", "a&b&c" (all of) or plain text against [cleanText]. */
    private fun matchesRule(rule: String, cleanText: String): Pair<Boolean, Matcher?> {
        when {
            rule.startsWith("r:") -> {
                try {
                    val matcher = Pattern.compile(rule.substring(2)).matcher(cleanText)
                    return matcher.find() to matcher
                } catch (_: PatternSyntaxException) {
                    return false to null
                }
            }
            rule.startsWith("s:") -> return cleanText.startsWith(rule.substring(2)) to null
            !rule.contains("&") -> return cleanText.contains(rule) to null
            else -> return rule.split("&").all { cleanText.contains(it) } to null
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH, receiveCanceled = true)
    fun onChatNotification(event: ClientChatReceivedEvent) {
        val cleanText = Utils.stripFormatting(TextCompat.unformattedText(event.message))
        for (notification in OerConfig.customChatNotifications) {
            if (!notification.isEnabled) continue
            val (matched, matcher) = matchesRule(notification.key, cleanText)
            if (!matched) continue
            var text = (notification.value ?: "").replace("&", "§")
            // A regex's named groups fill the {name} placeholders.
            if (matcher != null) {
                val placeholders = PLACEHOLDER_PATTERN.matcher(text)
                while (placeholders.find()) {
                    val value = try {
                        matcher.group(placeholders.group("name"))
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                    if (value != null) text = text.replace(placeholders.group(), value)
                }
            }
            HudManager.showTitle(text, 3)
            if (OerConfig.chatNotificationSounds) OeSounds.warning()
        }
        if (OerConfig.hidePlayerInformation && event.type != 2.toByte() && !event.isCanceled) {
            // The header is already in chat; it and every line up to a blank one are hidden.
            if (!cleanText.contains(":") && cleanText.contains("[PLAYER INFORMATION]")) {
                ChatUtils.removeNewestLine()
                hidingPlayerInfo = true
            }
            if (hidingPlayerInfo) {
                event.isCanceled = true
                val raw = TextCompat.unformattedText(event.message)
                if (raw.isEmpty() || raw == " ") hidingPlayerInfo = false
            }
        }
        if ((OerConfig.jerryWarning || OerConfig.jerryTimer) && !cleanText.contains(":") && cleanText.contains("☺") &&
            cleanText.matches(Regex(".*(Green|Blue|Purple|Golden) Jerry.*")) && !cleanText.contains("Talisman")
        ) {
            if (OerConfig.jerryTimer) JerryTimerHud.lastJerryTime = System.currentTimeMillis()
            if (OerConfig.jerryWarning) HudManager.showWarningTitle("Jerry Spawned", 3)
        }
    }

    /** Chat offering free "beta" access along with a party, duel or crack is flagged, with a report link. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onScamChat(event: ClientChatReceivedEvent) {
        if (event.type == 2.toByte() || !LocationTracker.onSkyblock || !OerConfig.notifyScamMessages) return
        val matcher = COLORED_CHAT_PATTERN.matcher(TextCompat.unformattedText(event.message))
        if (!matcher.find()) return
        val cleanMsg = Utils.stripFormatting(matcher.group("msg")).lowercase()
        val cleanName = Utils.stripFormatting(matcher.group("name"))
        if (cleanMsg.contains("beta") && Utils.containsAny(cleanMsg, "free", "party", "duel", "want", "crack")) {
            val report = Component.literal("§eClick Here §ato report the user!").withStyle { it.withClickEvent(ClickEvent.RunCommand("cr $cleanName")) }
            ChatUtils.addMessage(Component.literal(OpenExtrasReborn.CHAT_PREFIX + "The following message is likely a scam. ").append(report))
        }
    }

    /** Wither Impact's action bar message confirms the shield; abilities are confirmed by name. */
    @SubscribeEvent
    fun onWitherImpactChat(event: ClientChatReceivedEvent) {
        if (event.type != 2.toByte()) return
        val text = TextCompat.unformattedText(event.message)
        if (!witherShieldHud.readyNotified) {
            if (text.contains("Wither Impact") && text.contains("-")) {
                witherShieldHud.readyNotified = true
            } else if (text.contains("NOT ENOUGH MANA")) {
                witherShieldHud.readyNotified = true
                witherShieldHud.shieldEndTime = -1L
                witherShieldHud.cooldownDone = true
            }
        }
        val confirmed = ArrayList<AbilityCooldown>()
        val seenBefore = ArrayList<AbilityCooldown>()
        for (cooldown in abilityCooldowns) {
            when {
                cooldown.messageSeen -> seenBefore.add(cooldown)
                text.contains(cooldown.name) -> {
                    cooldown.messageSeen = true
                    confirmed.add(cooldown)
                }
                text.contains("NOT ENOUGH MANA") -> {
                    cooldown.messageSeen = true
                    cooldown.expired = true
                    confirmed.add(cooldown)
                }
            }
        }
        val remaining = ArrayList(abilityCooldowns)
        // A newly confirmed use replaces the older timer for the same ability.
        if (OerConfig.trackAbilityMessages && confirmed.isNotEmpty()) {
            for (old in seenBefore) {
                for (new in confirmed) if (old.name == new.name && new.startTime < old.endTime) remaining.remove(old)
            }
        }
        abilityCooldowns = remaining
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onChatFilter(event: ClientChatReceivedEvent) {
        val cleanText = Utils.stripFormatting(TextCompat.unformattedText(event.message))
        if (OerConfig.useChatFilters) {
            for (filter in OerConfig.customChatFilters) {
                if (filter.isEnabled && matchesRule(filter.value ?: "", cleanText).first) event.isCanceled = true
            }
        }
        if (OerConfig.hideSeaCreatureMessages && isSeaCreatureMessage(cleanText)) event.isCanceled = true
        if (OerConfig.hideHubMessages && LocationTracker.onSkyblock && LocationTracker.areaName == "Hub" && RANKED_CHAT_PATTERN.matcher(cleanText).find()) {
            event.isCanceled = true
        }
        if (OerConfig.autoConfirmReports && cleanText == "Please type /report confirm to log your report for staff review.") {
            ChatUtils.queueCommand("/report confirm")
            event.isCanceled = true
        }
    }

    /** Right-clicking air starts the Wither Shield timer (5 s with all three scrolls) and the ability cooldown. */
    @SubscribeEvent(receiveCanceled = true)
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (event.entityPlayer !== player || !LocationTracker.onSkyblock || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR) return
        if (!OerConfig.showItemCooldown && !OerConfig.showWitherShieldDuration) return
        val heldItem = player.mainHandItem
        if (heldItem.isEmpty) return
        if (OerConfig.showWitherShieldDuration) {
            val scrolls = Utils.getExtraAttributes(heldItem)?.getListOrEmpty("ability_scroll")
            if (scrolls != null && (0 until scrolls.size).any { scrolls.getStringOr(it, "") == "WITHER_SHIELD_SCROLL" }) {
                val now = System.currentTimeMillis()
                if (witherShieldHud.shieldEndTime < now) {
                    witherShieldHud.shieldEndTime = now + if (scrolls.size != 3) 10000 else 5000
                    witherShieldHud.cooldownDone = false
                }
            }
        }
        if (OerConfig.showItemCooldown) parseAbilityCooldown(heldItem)
    }

    @SubscribeEvent
    fun onArrowLoose(event: ArrowLooseEvent) {
        if (LocationTracker.onSkyblock && OerConfig.showSelectedArrowCount) updateArrowCount(event.bow)
    }

    /** Shortbows shoot on click instead of on release. */
    private fun onShortbowUse() {
        if (!LocationTracker.onSkyblock) return
        val heldItem = Minecraft.getInstance().player?.mainHandItem ?: return
        if (heldItem.item !is BowItem) return
        val skyblockId = Utils.getSkyblockId(heldItem)
        if ((skyblockId.contains("SHORTBOW") || skyblockId in MULTI_HIT_WEAPONS) && OerConfig.showSelectedArrowCount) updateArrowCount(heldItem)
    }

    @SubscribeEvent
    fun onLeftClick(@Suppress("UNUSED_PARAMETER") event: LeftClickEvent) = onShortbowUse()

    @SubscribeEvent
    fun onArrowNock(@Suppress("UNUSED_PARAMETER") event: ArrowNockEvent) = onShortbowUse()

    @SubscribeEvent
    fun onChestSlotDraw(event: ChestSlotDrawEvent) {
        val slot = event.slot
        if (OerConfig.showNamesInGuis && event.chestName in setOf("Spirit Leap", "Revive A Teammate", "Teleport to Player")) {
            drawPlayerName(event)
        }
        if (OerConfig.showPartyFinderInfo && event.chestName.contains("Party Finder")) highlightParty(event, slot)
    }

    /** A teammate's name (first 7 letters) above or below their head, alternating by slot. */
    private fun drawPlayerName(event: ChestSlotDrawEvent) {
        val slot = event.slot
        val stack = slot.item
        if (!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) || slot.index > 35) return
        if (isStainedGlassPane(stack)) event.isCanceled = true
        val name = RepartyHandler.stripRank(TextCompat.formattedText(stack.hoverName))
        val text = if (name.length < 7) name else name.substring(0, 7)
        val offset = if (slot.index % 2 == 0) 16 else -16
        val g = event.graphics ?: return
        val font = Minecraft.getInstance().font
        // TODO(port): 1.8.9 drew this at z 300 over the items; check it isn't hidden by the next slots.
        LegacyGui.drawString(g, text, (slot.x + 9 - font.width(text) / 2).toFloat(), offset.toFloat() + slot.y + font.lineHeight / 2.0f, 16777215)
    }

    private fun isStainedGlassPane(stack: ItemStack) = (stack.item as? BlockItem)?.block is StainedGlassPaneBlock

    /**
     * Party Finder parties: orange when the requirements are well below the player, green when
     * they are close (bright on the class level too), red when out of reach; dark when the note
     * misses a required word or has an excluded one.
     */
    private fun highlightParty(event: ChestSlotDrawEvent, slot: net.minecraft.world.inventory.Slot) {
        val stack = slot.item
        if (!TextCompat.formattedText(stack.hoverName).contains("Party")) return
        var note = ""
        var dungeonLevel = 0
        var classLevel = 0
        for (line in Utils.getLore(stack)) {
            if (line.contains("Required")) {
                if (line.contains("Class")) {
                    classLevel = Utils.stripFormatting(line).split(":")[1].trim().toInt()
                } else if (line.contains("Dungeon")) {
                    dungeonLevel = Utils.stripFormatting(line).split(":")[1].trim().toInt()
                }
            } else if (line.contains("Note")) {
                note = Utils.stripFormatting(line).split(":")[1].trim()
            }
        }
        val catacombs = PartyFinderFilter.catacombsLevel
        val playerClass = PartyFinderFilter.classLevel
        if (dungeonLevel <= catacombs && classLevel <= playerClass) {
            when {
                dungeonLevel == 0 || catacombs - OerConfig.cataLevelLowerBound > dungeonLevel -> event.highlightSlotRgba(slot, 252, 142, 68, 170)
                classLevel != 0 && playerClass - OerConfig.classLevelLowerBound <= classLevel -> event.highlightSlotRgba(slot, 0, 255, 0, 255)
                else -> event.highlightSlotRgba(slot, 0, 255, 0, 170)
            }
        } else {
            event.highlightSlotRgba(slot, 255, 0, 0, 255)
        }
        val lowerNote = note.lowercase(Locale.ROOT)
        val required = PartyFinderFilter.requiredNoteWords
        if (required.isNotEmpty()) {
            val words = if (required.contains(",")) required.lowercase(Locale.ROOT).split(",") else listOf(required.lowercase(Locale.ROOT))
            if (words.any { !lowerNote.contains(it) }) event.highlightSlotRgba(slot, 0, 0, 0, 140)
        }
        val excluded = PartyFinderFilter.excludedNoteWords
        if (excluded.isNotEmpty()) {
            val words = if (excluded.contains(",")) excluded.lowercase(Locale.ROOT).split(",") else listOf(excluded.lowercase(Locale.ROOT))
            if (words.any { lowerNote.contains(it) }) event.highlightSlotRgba(slot, 0, 0, 0, 140)
        }
    }

    @SubscribeEvent
    fun onSlotDraw(event: SlotDrawEvent) {
        val g = event.graphics ?: return
        val slot = event.slot
        if (OerConfig.renderItemRarities && !OerConfig.renderRaritiesEverywhere) RenderUtils.drawRarityBackground(g, slot.item, slot.x, slot.y)
        if (OerConfig.renderSoulboundBookmark) RenderUtils.drawMuseumDonatedMarker(g, slot.item, slot.x, slot.y)
    }

    @SubscribeEvent
    fun onInitGuiPost(event: GuiScreenEvent.InitGuiEvent.Post) {
        if (!LocationTracker.onSkyblock || !OerConfig.calculateProfits || event.gui !is ContainerScreen) return
        val checkBox = profitCheckBox ?: LegacyCheckBox(0, 5, event.gui.height - 16, "Calculate Profits", false).also { profitCheckBox = it }
        checkBox.yPosition = event.gui.height - 16
        checkBox.displayString = if (OerConfig.calculateEssenceInstead) "Calculate Essence" else "Calculate Profits"
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        val checkBox = profitCheckBox ?: return
        val gui = event.gui
        if (!LocationTracker.onSkyblock || gui !is ContainerScreen || !OerConfig.calculateProfits) return
        if (event.buttonState && checkBox.mousePressed(event.mouseX.toInt(), event.mouseY.toInt())) {
            if (checkBox.isChecked && lastChest !== gui) calculateChestProfit(gui)
            event.isCanceled = true
        }
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        val screen = event.screen
        if (LocationTracker.onSkyblock && screen is ContainerScreen && OerConfig.calculateProfits && profitCheckBox != null && lastChest !== screen) {
            calculateChestProfit(screen)
        }
    }

    /** The checkbox, and when checked the ten most valuable stacks beside the chest with the total. */
    @SubscribeEvent
    fun onDrawScreenPost(event: GuiScreenEvent.DrawScreenEvent.Post) {
        val checkBox = profitCheckBox ?: return
        val gui = event.gui
        if (!LocationTracker.onSkyblock || event.isCanceled || gui !is ContainerScreen) return
        val g = event.graphics
        if (OerConfig.calculateProfits) checkBox.drawButton(g, event.mouseX, event.mouseY)
        if (!OerConfig.calculateProfits || !checkBox.isChecked) return
        val accessor = gui as AccessorAbstractContainerScreen
        val x = accessor.oerLeftPos + 176 + 15
        val top = accessor.oerTopPos
        LegacyGui.drawGradientRect(g, x, top + 15, x + 180, top + 40 + 10 * 10, Color(10, 10, 10, 140).rgb, Color(10, 10, 10, 80).rgb)
        var row = 0
        for (profit in chestProfits) {
            if (row == 10) break
            row++
            LegacyGui.drawString(g, profit.text, (x + 10).toFloat(), (top + 10 + 10 * row).toFloat(), 65280)
        }
        LegacyGui.drawString(g, profitText, (x + 10).toFloat(), (top + 15 + 10 * ++row).toFloat(), 65280)
    }

    /** Revert Health And Defense: Hypixel's abbreviated health and defense shown in full. */
    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!LocationTracker.onSkyblock || !OerConfig.revertHealthAndDefense) return
        var matcher = ACTION_BAR_HEALTH_PATTERN.matcher(formattedText)
        if (matcher.find()) {
            val health = "§c" + matcher.group("curr").replace(",", "") + "/" + matcher.group("max").replace(",", "") + "❤"
            event.message = TextCompat.fromLegacy(TextCompat.formattedText(event.message).replace(matcher.group(), health))
        }
        matcher = DEFENSE_PATTERN.matcher(formattedText)
        if (matcher.find()) {
            val defense = "§a" + matcher.group("def").replace(",", "") + "§a❈ Defense"
            event.message = TextCompat.fromLegacy(TextCompat.formattedText(event.message).replace(matcher.group(), defense))
        }
    }

    // ---------------------------------------------------------------- slot highlighters

    private fun loreText(stack: ItemStack) = Utils.getLore(stack).joinToString("\n")

    /** The Hex and the Hexatorum: how much of each upgrade's requirements the player has. */
    private fun hexColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.drawHexBackground) return 0
        if (!(chestName.contains("The Hex") || (chestName.contains("➜") && LocationTracker.subLocation == "Hexatorum"))) return 0
        if (slot > 54 || isStainedGlassPane(stack)) return 0
        var buyable = false
        var applied = false
        var cannotAfford = false
        var have = 0
        var need = 0
        for (line in Utils.getLore(stack)) {
            when {
                line.contains("✔") -> {
                    have += 3
                    need += 3
                }
                line.contains("✖") -> need += 3
                line.contains("Click to buy on the Bazaar") || line.contains("but you can buy it from") -> buyable = true
                line.contains("/") -> {
                    val matcher = PROGRESS_PATTERN.matcher(Utils.stripFormatting(line))
                    if (matcher.find()) {
                        have += matcher.group("curr").toInt()
                        need += matcher.group("max").toInt()
                    }
                }
                chestName.contains("The Hex") && line.contains("Gemstones") -> {
                    val matcher = COLOR_BRACKET_PATTERN.matcher(line)
                    while (matcher.find()) {
                        need++
                        if (matcher.group("color") != "8") have++
                    }
                }
                line.contains("You don't have enough") || line.contains("Not enough supply") -> cannotAfford = true
                Utils.containsAny(line, "has already", "have already", "have applied", "is already", "may only apply") -> applied = true
            }
        }
        return when {
            applied -> ColorUtils.rgbaToInt(0, 255, 0, 127)
            buyable -> if (cannotAfford) ColorUtils.rgbaToInt(255, 90, 8, 127) else ColorUtils.rgbaToInt(255, 152, 8, 127)
            need == 0 -> 0
            have == need -> ColorUtils.rgbaToInt(0, 255, 0, 127)
            else -> {
                val ratio = have.toDouble() / need
                when {
                    ratio >= 1.0 -> ColorUtils.rgbaToInt(0, 255, 0, 127)
                    ratio > 0.8 -> ColorUtils.rgbaToInt(199, 235, 40, 127)
                    ratio > 0.25 -> ColorUtils.rgbaToInt(255, 255, 0, 127)
                    else -> ColorUtils.rgbaToInt(255, 0, 0, 127)
                }
            }
        }
    }

    /** Spirit Leap: red behind whoever opened the last wither door. */
    private fun doorOpenerColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.showDoorOpener || chestName != "Spirit Leap") return 0
        val opener = lastDoorOpener
        if (!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) || opener.isEmpty()) return 0
        return if (Utils.stripFormatting(TextCompat.formattedText(stack.hoverName)) == opener) ColorUtils.rgbaToInt(255, 0, 0, 255) else 0
    }

    /** Dungeon armour by its stat boost: red at 50%, then orange, yellow, lime, cyan and pale blue. */
    private fun armorColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!OerConfig.showArmorColor) return 0
        val boost = Utils.getExtraAttributes(stack)?.getIntOr("baseStatBoostPercentage", 0) ?: 0
        if (boost == 0) return 0
        return when {
            boost == 50 -> ColorUtils.rgbaToInt(255, 0, 0, 127)
            boost in 45 until 50 -> ColorUtils.rgbaToInt(230, 166, 31, 127)
            boost in 40 until 45 -> ColorUtils.rgbaToInt(247, 237, 56, 127)
            boost in 25 until 40 -> ColorUtils.rgbaToInt(183, 247, 56, 127)
            boost in 6 until 25 -> ColorUtils.rgbaToInt(56, 247, 192, 127)
            else -> ColorUtils.rgbaToInt(176, 234, 247, 127)
        }
    }

    /** Completed commissions in red. */
    private fun commissionColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest) return 0
        val done = chestName.contains("Commissions") && TextCompat.formattedText(stack.hoverName).contains("Commission") && loreText(stack).contains("COMPLETED")
        return if (done) ColorUtils.rgbaToInt(255, 0, 0, 127) else 0
    }

    /** Hub selectors by how full each hub is: red at 85-99%, yellow (fainter) over 60%, else green. */
    private fun hubColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.hubColors || (chestName != "SkyBlock Hub Selector" && chestName != "Dungeon Hub Selector")) return 0
        val lore = loreText(stack)
        if (!lore.contains("Players:")) return 0
        val players = lore.split("Players: ")[1].split("\n")[0]
        if (!players.contains("/")) return 0
        val fullness = Utils.stripFormatting(players).split("/").let { it[0].trim().toDouble() / it[1].trim().toDouble() }
        return when {
            fullness > 0.85 && fullness < 0.99 -> ColorUtils.rgbaToInt(255, 0, 0, 255)
            fullness > 0.6 && fullness <= 0.85 -> ColorUtils.rgbaToInt(255, 255, 0, 200)
            else -> ColorUtils.rgbaToInt(0, 255, 0, 255)
        }
    }

    /** Autopet rules: green when on, red for the grey dye (off). */
    private fun autopetColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.autoPetEnabledColors || !chestName.contains("Autopet") || slot > 45) return 0
        if (Utils.getLore(stack).none { it.contains("Autopet Rule") }) return 0
        val grayDye = stack.item is net.minecraft.world.item.DyeItem && stack.get(net.minecraft.core.component.DataComponents.DYE) == net.minecraft.world.item.DyeColor.GRAY
        return if (grayDye) ColorUtils.rgbaToInt(255, 0, 0, 127) else ColorUtils.rgbaToInt(0, 255, 0, 127)
    }

    /** Heart of the Mountain perks: green when enabled, red when disabled. */
    private fun hotmPerkColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!inChest || !OerConfig.showEnabledDisabledPerks || !chestName.contains("Heart of the Mountain")) return 0
        val lore = loreText(stack)
        return when {
            lore.contains("§a§lENABLED") -> ColorUtils.rgbaToInt(0, 255, 0, 100)
            lore.contains("§c§lDISABLED") -> ColorUtils.rgbaToInt(255, 0, 0, 100)
            else -> 0
        }
    }
}
