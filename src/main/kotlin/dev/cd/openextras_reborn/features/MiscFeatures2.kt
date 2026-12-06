package dev.cd.openextras_reborn.features

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.command.CustomCommand
import dev.cd.openextras_reborn.command.DamageCalculator
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyBindings
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.SkillXpTracker
import dev.cd.openextras_reborn.common.data.TrackedClickEvent
import dev.cd.openextras_reborn.common.data.waypoint.SpiderRelic
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.tracker.SlayerTracker
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.DungeonScoreCalculator
import dev.cd.openextras_reborn.common.util.InventoryChangeTracker
import dev.cd.openextras_reborn.common.util.ItemValueUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.IntensiveFeature
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.burrow.BurrowGuessSolver
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.core.PersistentValues
import dev.cd.openextras_reborn.config.gui.settings.KeyValueListEditorScreen
import dev.cd.openextras_reborn.config.gui.settings.SettingsScreen
import dev.cd.openextras_reborn.config.gui.settings.TextListEditorScreen
import dev.cd.openextras_reborn.config.gui.settings.ToggleableKeyValueListEditorScreen
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.GuiOpenChangeEvent
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.InputEvent
import dev.cd.openextras_reborn.event.game.LivingUpdateEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.features.dungeons.DungeonFeatures
import dev.cd.openextras_reborn.features.dungeons.F7BossFeatures
import dev.cd.openextras_reborn.features.dungeons.WitherDragon
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.screens.guieditor.GuiEditorScreen
import dev.cd.openextras_reborn.screens.menus.pets.PetsMenuHandler
import dev.cd.openextras_reborn.service.CustomNameData
import dev.cd.openextras_reborn.service.ProfileSync
import dev.cd.openextras_reborn.skyblock.hud.TextStyle
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.skills.combat.DianaHelper
import dev.cd.openextras_reborn.skyblock.skills.combat.RiftEffigyTimer
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonIsleFeatures
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonMinibossTracker
import dev.cd.openextras_reborn.skyblock.skills.farming.GlowingMushroomHighlighter
import dev.cd.openextras_reborn.skyblock.skills.fishing.FishingUtilitiesHud
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.BookViewScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.item.BlockItem
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.block.Blocks

/**
 * Assorted features: what is reset on joining a world (and the first-run guide), slayer miniboss
 * alerts, hiding pet names, falling gold blocks and some damage tags, shortening big damage
 * numbers, chat timestamps, the key bindings, the skull retexture key, and the settings screen's
 * buttons (they set a flag that is acted on here, a tick later).
 *
 * Ported from OpenExtras features.MiscFeatures2.
 */
object MiscFeatures2 {
    private val COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-f]")
    private val PLAIN_DAMAGE_PATTERN = Pattern.compile("[\\d,]+")
    private val CALENDAR: Calendar = Calendar.getInstance()

    private val mc: Minecraft get() = Minecraft.getInstance()

    /** When the player last joined a world (-1 before the first time). */
    @JvmField var lastWorldJoinTime = -1L
    private var lastPlayerJoinTime = System.currentTimeMillis()

    /** Minibosses already announced. */
    private val trackedEntities = ArrayList<Entity>()

    /** A list editor of waypoints was opened from the settings; closing it rebuilds the waypoints. */
    private var listGuiOpened = false

    /**
     * `/skull`: hovering a skull and pressing O within 15 seconds then gives the held skull's
     * texture to all skulls of the hovered one's texture (step 0), gives the hovered texture to
     * the held item (step 1), selects the hovered skull as the one to retexture (step 2, which
     * moves on to step 0), or clears the hovered skull's texture (step 3).
     */
    var skullRetextureActive = false
    var skullRetextureStep = 0

    /** Step 0: the texture to replace (OpenExtras kept the whole item tag). */
    var skullRetextureTarget: String? = null

    /** Step 1: the held item's UUID. */
    var skullRetextureItemUuid: String? = null

    fun startSkullRetexture(step: Int, target: String? = null, itemUuid: String? = null) {
        skullRetextureActive = true
        skullRetextureStep = step
        if (target != null) skullRetextureTarget = target
        if (itemUuid != null) skullRetextureItemUuid = itemUuid
    }

    /** Ends a pending skull retexture after 15 seconds. */
    fun expireSkullRetexture() {
        DelayedTask({
            if (skullRetextureActive) {
                ChatUtils.sendInfo("Timer expired!")
                skullRetextureActive = false
            }
        }, 300)
    }

    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        val player = mc.player
        if (event.entity === player && player != null) {
            val sinceLastJoin = System.currentTimeMillis() - lastPlayerJoinTime
            lastPlayerJoinTime = System.currentTimeMillis()
            if (sinceLastJoin > 2500L) {
                try {
                    resetOnWorldJoin()
                } catch (_: Exception) {
                }
            }
        }
        if (OerConfig.hideStaffFallingBlocks && (event.entity as? FallingBlockEntity)?.blockState?.`is`(Blocks.GOLD_BLOCK) == true) {
            event.isCanceled = true
        }
    }

    private fun resetOnWorldJoin() {
        DelayedTask(Thread { ProfileSync.loadProfileData(OpenExtrasReborn.sessionUuid) }, 40)
        MiscFeatures.attackedEntities.clear()
        MiscFeatures.inDungeon = false
        MiscFeatures.changedBlocks.clear()
        PetsMenuHandler.clearRetexturedEntities()
        ItemValueUtils.rarityCache.clear()
        CrimsonIsleFeatures.thunderBottles.clear()
        if (OerConfig.customColorNames && !OerConfig.showAllCustomColors &&
            System.currentTimeMillis() - CustomNameData.lastRankFetchTime > 600000L
        ) {
            refreshNameOverrides()
        }
        DungeonScoreCalculator.reloadSplits()
        MiscFeatures.treasureLocation = null
        ContainerFeatures.rewardChestProfits.clear()
        DungeonFeatures.lastDoorOpener = ""
        MiscFeatures.giantKillPending = false
        if (lastWorldJoinTime == -1L) {
            SlayerTracker.dirty = true
            InventoryChangeTracker.resetPreviousInventory()
            showFirstRunGuide()
            if (OerConfig.showActivePet) {
                if (PersistentValues.tamingLevel == 0) {
                    DelayedTask({ ChatUtils.addMessage("${OpenExtrasReborn.CHAT_PREFIX}§eNo Taming Level Set. Set your taming level by typing /oe taming <level>") }, 20)
                }
                if (PersistentValues.crestBonus == 0.0) {
                    DelayedTask({
                        ChatUtils.addMessage(
                            "${OpenExtrasReborn.CHAT_PREFIX}§eNo BeastMaster Crest Bonus Set. Set your crest bonus by typing /oe crest <percent>. Discard this message if you have inventory api on and crest in your inventory.",
                        )
                    }, 20)
                }
            }
        }
        lastWorldJoinTime = System.currentTimeMillis()
        if (ConfigManager.autoSaveEnabled) ConfigManager.save()
        if (OerConfig.autoSelectCounter && OerConfig.showFishingCounter) {
            OerConfig.showFishingCounter = false
            OerConfig.showGeneralCounter = false
            OerConfig.toggleWinterCounter = false
            OerConfig.toggleSpookyCounter = false
            OerConfig.toggleSharkCounter = false
            OerConfig.showGeneralStats = false
            OerConfig.showWinterStats = false
            OerConfig.showSpookyStats = false
            OerConfig.showSharkStats = false
            ConfigManager.save()
        }
        if (System.currentTimeMillis() - MiscFeatures.lastPriceDownloadTime > 360000L) {
            MiscFeatures.lastPriceDownloadTime = System.currentTimeMillis()
            Thread(ConfigManager::downloadPriceData).start()
        }
        F7BossFeatures.dragonTypes.clear()
        F7BossFeatures.simonSaysSequence = ArrayList()
        WitherDragon.resetAll()
        GlowingMushroomHighlighter.glowingMushrooms.clear()
        CrimsonMinibossTracker.resetMinibossTimers()
        RiftEffigyTimer.reset()
        BurrowGuessSolver.burrowGuess = null
    }

    /**
     * The coloured names drawn are those of players named in chat: from the first 20 chat lines, or
     * every line while there are fewer than 20 (only one name per line is picked up then).
     */
    private fun refreshNameOverrides() {
        CustomNameData.customNameOverrides.clear()
        val lines = mc.gui.hud.chat.allMessages
        if (lines.size < 20) {
            for (line in lines) {
                val text = line.content().string
                CustomNameData.customNames.keys.firstOrNull { text.contains(it) }?.let {
                    CustomNameData.customNameOverrides[it] = CustomNameData.customNames[it]!!
                }
            }
            return
        }
        for (i in 0 until 20) {
            val text = lines[i].content().string
            CustomNameData.customNames.keys.firstOrNull { text.contains(it) }?.let {
                CustomNameData.customNameOverrides[it] = CustomNameData.customNames[it]!!
            }
        }
    }

    private fun showFirstRunGuide() {
        if (!PersistentValues.firstUsed) return
        DelayedTask({
            if (mc.gui.screen() != null) {
                showFirstRunGuide()
                return@DelayedTask
            }
            ChatUtils.addMessage("§d§m--------------------------------------")
            ChatUtils.sendInfo(
                "This appears to be your first time using the mod!\n§aTo access the features within the mod, use the command §c/oe§a. You can get a list of all commands by using §3/oe help§a! To use all features of the method, type /setkey HYPIXEL_API_KEY",
            )
            ChatUtils.addMessage("§d§m--------------------------------------")
            PersistentValues.firstUsed = false
            val book = Utils.createWrittenBook(
                "Guide",
                "This appears to be your first time using the mod! (Or your configs reset D:) \n\nTo access the features within the mod, use the command §c/oe§0. You can get a list of all commands by using §3/oe help§0!\n\n§4§lNEXT PAGE",
                "If you are a DEVELOPER and want to use your own Hypixel API Application key, please toggle the setting §a'Use Developer Key' §0in /oe",
            )
            BookViewScreen.BookAccess.fromItem(book)?.let { mc.gui.setScreen(BookViewScreen(it)) }
            ConfigManager.save()
        }, 20)
    }

    /** Miniboss alerts and hidden pet names (and Sven Pups), from armour stand names. */
    @SubscribeEvent
    fun onLivingUpdate(event: LivingUpdateEvent) {
        val player = mc.player ?: return
        mc.level ?: return
        val entity = event.entity
        if (trackedEntities.any { it === entity }) return
        if (entity !is ArmorStand || !entity.hasCustomName()) return
        try {
            val name = entity.customName!!.legacyText
            if (OerConfig.showMinibossSpawn) {
                val alert = when {
                    name.contains("Sven Follower") -> "§cA Sven Follower has spawned!".also { SlayerTracker.svenFollowers++ }
                    name.contains("Sven Alpha") -> "§4An Alpha Packmaster has spawned!".also { SlayerTracker.alphas++ }
                    name.contains("Deformed Revenant") -> "§4A Deformed Revenant has spawned!".also { SlayerTracker.deformed++ }
                    name.contains("Revenant Champion") -> "§cA Revenant Champion has spawned!".also { SlayerTracker.champions++ }
                    name.contains("Tarantula Beast") -> "§cA Tarantula Beast has spawned!".also { SlayerTracker.beasts++ }
                    name.contains("Mutant Tarantula") -> "§4A Mutant Tarantula has spawned!".also { SlayerTracker.mutants++ }
                    name.contains("Sven Pup") -> {
                        event.isCanceled = true
                        null
                    }
                    name.contains("Atoned Revenant") -> "§4An Atoned Revenant has spawned!"
                    name.contains("Atoned Champion") -> "§cAn Atoned Champion has spawned!"
                    name.contains("Voidling Devotee") -> "§cA Voidling Devotee has spawned!"
                    name.contains("Voidling Radical") -> "§cA Voidling Radical has spawned!"
                    name.contains("Voidcrazed Maniac") -> "§4A Voidcrazed Maniac has spawned!"
                    else -> null
                }
                if (alert != null) {
                    trackedEntities.add(entity)
                    ChatUtils.addMessage(alert)
                }
            }
            if (name.contains("Lv") && name.contains("'s") && OerConfig.hidePetNames) event.isCanceled = true
        } catch (_: Exception) {
        }
    }

    /** O over a skull while a `/skull` retexture waits. */
    @SubscribeEvent
    fun onKeyboardInput(event: GuiScreenEvent.KeyboardInputEvent) {
        if (!skullRetextureActive || event.key != LegacyInput.KEY_O || mc.player == null) return
        val screen = event.gui as? AbstractContainerScreen<*> ?: return
        val slot = (screen as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
        if (!slot.hasItem() || (slot.item.item as? BlockItem)?.block !is AbstractSkullBlock) return
        val hovered = slot.item
        val texture = Utils.getSkullTexture(hovered)
        if (texture == null) {
            ChatUtils.sendError("This is not a valid skull to copy data for!")
            return
        }
        skullRetextureActive = false
        when (skullRetextureStep) {
            0 -> {
                val target = skullRetextureTarget ?: return
                OerConfig.customGenericSkull.removeIf { it.value == target }
                OerConfig.customGenericSkull.add(KeyValueEntry(target, texture))
                ConfigManager.save()
                ChatUtils.sendInfo("Added new texture")
            }
            1 -> {
                val itemUuid = skullRetextureItemUuid ?: return
                OerConfig.customUuidSkull.removeIf { it.key == itemUuid }
                OerConfig.customUuidSkull.add(KeyValueEntry(itemUuid, texture))
                ConfigManager.save()
                ChatUtils.sendInfo("Added new texture")
            }
            2 -> DelayedTask({
                ChatUtils.sendInfo("Hover over another skull and hit 'o' within 15 seconds to retexture this skull!")
                startSkullRetexture(0, target = texture)
                expireSkullRetexture()
            }, 5)
            3 -> {
                val itemUuid = Utils.getItemUuid(hovered)
                val cleared = OerConfig.customUuidSkull.removeIf { it.key == itemUuid } ||
                    OerConfig.customGenericSkull.removeIf { it.value == texture }
                ConfigManager.save()
                if (cleared) ChatUtils.sendInfo("Cleared texture for skull") else ChatUtils.sendError("Unable to clear texture for skull")
            }
        }
    }

    @SubscribeEvent
    fun onKeyInput(event: InputEvent.KeyInputEvent) {
        if (KeyBindings.config.consumeClick()) {
            RenderUtils.animateNextGuiOpen = true
            mc.gui.setScreen(OerConfig.settingsScreen)
            DungeonFeatures.pendingSolverCheck = true
        }
        if (OerConfig.fishingTimer && KeyBindings.fishingTimer.consumeClick()) {
            FishingUtilitiesHud.lastCatchTime = if (FishingUtilitiesHud.lastCatchTime == 0L) System.currentTimeMillis() else 0L
        }
        if (KeyBindings.dwarvenMap.consumeClick()) {
            OerConfig.showMineMap = !OerConfig.showMineMap
            ConfigManager.save()
        }
        if (KeyBindings.waypointToggle.consumeClick()) {
            OerConfig.showAreaWaypoints = !OerConfig.showAreaWaypoints
            ConfigManager.save()
        }
        if (OerConfig.dianaWaypointWarp && KeyBindings.warpKey.consumeClick()) {
            DianaHelper.nearestWarp?.let { warp -> Minecraft.getInstance().player?.connection?.sendCommand("warp $warp") }
        }
    }

    /**
     * Pet names and some damage tags hidden, damage numbers of 1,000 and up shortened ("✧12.3K✧",
     * each character keeping its colour, the dot pink), and nameless dungeon mob tags removed.
     */
    @SubscribeEvent
    fun onArmorStandRename(event: ArmorStandRenameEvent) {
        if (mc.level == null || mc.player == null || !LocationTracker.onSkyblock || !event.firstName) return
        val newName = event.newName
        val cleanText = Utils.stripFormatting(newName)
        if (OerConfig.hidePetNames && newName.contains("Lv") && newName.contains("'s")) event.isCanceled = true
        if (OerConfig.truncateDamageMarkings && (cleanText.contains("✯") || cleanText.contains("✧")) &&
            !cleanText.contains("M") && !cleanText.contains("K")
        ) {
            try {
                val colors = ArrayList<String>()
                val matcher = COLOR_CODE_PATTERN.matcher(newName)
                while (matcher.find()) colors.add(matcher.group())
                val crit = cleanText.contains("✯")
                val number = formatCompactNumber(cleanText.replace(Regex("[^0-9]"), "").toInt())
                val text = if (crit) "✯$number✯" else "✧$number✧"
                val builder = StringBuilder()
                var dots = 0
                for ((i, c) in text.withIndex()) {
                    if (c == '.') {
                        builder.append("§d").append(c)
                        dots++
                    } else {
                        builder.append(colors[i - dots]).append(c)
                    }
                }
                event.newName = builder.toString()
            } catch (_: Exception) {
            }
        }
        if (OerConfig.hideNonCrits && PLAIN_DAMAGE_PATTERN.matcher(cleanText).matches()) event.isCanceled = true
        if (OerConfig.removeArmorStands && MiscFeatures.inDungeon && !cleanText.contains("✯") && !newName.contains("Blaze")) {
            if (DamageCalculator.MOB_NAMETAG_PATTERN.matcher(newName).find()) event.isCanceled = true
        }
        if (OerConfig.hideZeroDamageNametags && newName == "§f✧§f0§e✧") event.isCanceled = true
    }

    /** "<mm:ss> " in front of chat messages (minutes and seconds); clicking the message copies it with Ctrl held. */
    @SubscribeEvent(priority = EventPriority.LOW)
    fun onChatReceived(event: ClientChatReceivedEvent) {
        val text = event.message.string
        if (!OerConfig.timestamps || text.length <= 5 || event.type == 2.toByte() || event.isCanceled) return
        CALENDAR.timeInMillis = System.currentTimeMillis()
        val minute = CALENDAR.get(Calendar.MINUTE)
        val second = CALENDAR.get(Calendar.SECOND)
        val stamp = "§b<§c" + minute / 10 + minute % 10 + ":" + second / 10 + second % 10 + "§b> "
        val component = Component.literal("")
            .append(TextCompat.fromLegacy(stamp).copy().withStyle(ChatFormatting.AQUA))
            .append(event.message)
        val copied = TextCompat.formattedText(component).replace("§", "&")
        val click = TrackedClickEvent("/copynotify " + TrackedClickEvent.nextId, copied)
        event.message = component.withStyle(Style.EMPTY.withClickEvent(click.clickEvent))
    }

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.START || mc.player == null) return
        handleSettingsButtons()
        if (listGuiOpened) {
            val screen = mc.gui.screen()
            if (screen == null || screen is SettingsScreen) listGuiOpened = false
            // Rebuilt every tick while the editor is open, as in OpenExtras.
            WaypointFeatures.reloadAreaWaypoints()
        }
    }

    private fun open(screen: Screen) = mc.gui.setScreen(screen)

    private val current: Screen? get() = mc.gui.screen()

    private fun handleSettingsButtons() {
        if (OerConfig.editGuiButton) {
            OerConfig.editGuiButton = false
            open(GuiEditorScreen())
        }
        if (OerConfig.makeAllElementsDefaultButton) {
            OerConfig.makeAllElementsDefaultButton = false
            HudManager.guiElements.values.forEach { it.textStyle = TextStyle.DEFAULT }
            ConfigManager.save()
        }
        if (OerConfig.makeAllElementsShadowedButton) {
            OerConfig.makeAllElementsShadowedButton = false
            HudManager.guiElements.values.forEach { it.textStyle = TextStyle.SHADOWED }
            ConfigManager.save()
        }
        if (OerConfig.endSessionButton) {
            OerConfig.endSessionButton = false
            SkillXpTracker.deactivateAll()
        }
        if (OerConfig.startSessionButton) {
            OerConfig.startSessionButton = false
            DataFileManager.startSessions()
        }
        if (OerConfig.stopSessionButton) {
            OerConfig.stopSessionButton = false
            DataFileManager.stopSessions()
        }
        if (OerConfig.customizeColorEnchantsButton) {
            OerConfig.customizeColorEnchantsButton = false
            open(KeyValueListEditorScreen("Custom Enchant Colors", current, "Enchant Name (Supports Regex!)", "Color (Use & for colors)", OerConfig.enchants))
        }
        if (OerConfig.customizeCustomCommandsButton) {
            OerConfig.customizeCustomCommandsButton = false
            val commands = ArrayList(OerConfig.commands)
            open(
                ToggleableKeyValueListEditorScreen("Custom Commands Aliases", current, "Command Name (No spaces!)", "Replacing:", commands)
                    .withSaveCallback { saveCustomCommands(commands) },
            )
        }
        if (OerConfig.customizeEnderchestPagesButton) {
            OerConfig.customizeEnderchestPagesButton = false
            open(KeyValueListEditorScreen("Enderchest Page Names", current, "Page Name", "Replacing:", OerConfig.echestPage))
        }
        if (OerConfig.playerItemOverviewButton) {
            OerConfig.playerItemOverviewButton = false
            open(TextListEditorScreen("Party Finder Overview", current, "Use Skyblock IDS", null, OerConfig.partyFinderItems))
        }
        if (OerConfig.editBackpackNamesButton) {
            OerConfig.editBackpackNamesButton = false
            open(KeyValueListEditorScreen("Backpack Names", current, "Page Number", "Replacing:", OerConfig.backpackNames))
        }
        if (OerConfig.editChatFiltersButton) {
            OerConfig.editChatFiltersButton = false
            open(
                ToggleableKeyValueListEditorScreen(
                    "Custom Chat Filters", current, "Classifier Type", "Use r: for regex, & for multiple matches, s: for starts with",
                    OerConfig.customChatFilters,
                ),
            )
        }
        if (OerConfig.customChatNotificationsButton) {
            OerConfig.customChatNotificationsButton = false
            open(
                ToggleableKeyValueListEditorScreen(
                    "Custom Chat Notifications", current, "Use r: for regex, & for multiple matches, s: for starts with",
                    "Text Displayed (Use & for color)", OerConfig.customChatNotifications,
                ),
            )
        }
        if (OerConfig.editVisualWordsButton) {
            OerConfig.editVisualWordsButton = false
            open(ToggleableKeyValueListEditorScreen("Custom Changed Words", current, "Word being replaced", "New Word. Use & for colors", OerConfig.visualWords))
        }
        if (OerConfig.editCustomSplitMessagesButton) {
            OerConfig.editCustomSplitMessagesButton = false
            val splits = ArrayList(OerConfig.customSplitMessages)
            open(
                KeyValueListEditorScreen("Custom Time Splits", current, "Description Name (& for Colors)", "Chat Message", splits)
                    .withSaveCallback {
                        OerConfig.customSplitMessages = splits
                        DungeonScoreCalculator.reloadSplits()
                        DataFileManager.saveAll()
                    },
            )
        }
        if (OerConfig.editMineWaypointsButton) {
            OerConfig.editMineWaypointsButton = false
            @Suppress("UNCHECKED_CAST")
            open(KeyValueListEditorScreen("Dwarven Mine Waypoints", current, "Location Name", "Position (x,y,z)", PersistentValues.mineWaypoints as MutableList<KeyValueEntry>))
            listGuiOpened = true
        }
        if (OerConfig.editDenWaypointsButton) {
            OerConfig.editDenWaypointsButton = false
            open(KeyValueListEditorScreen("Spider's Den Waypoints", current, "Location Name", "Position (x,y,z)", OerConfig.spiderDenWaypoints))
            listGuiOpened = true
        }
        if (OerConfig.editCrystalHollowWaypointsButton) {
            OerConfig.editCrystalHollowWaypointsButton = false
            open(
                ToggleableKeyValueListEditorScreen("Crystal Hollow Waypoints", current, "Location Name", "Position (x,y,z)", OerConfig.hollowWaypoints)
                    .withSaveCallback(WaypointFeatures::reloadCrystalHollowWaypoints),
            )
            listGuiOpened = true
        }
        if (OerConfig.resetDenWaypointsButton) {
            OerConfig.resetDenWaypointsButton = false
            val entries = ArrayList<KeyValueEntry>()
            for (relic in SpiderRelic.entries) {
                entries.add(KeyValueEntry(relic))
                WaypointFeatures.spiderDenWaypoints.add(LabeledWaypoint(relic))
            }
            OerConfig.spiderDenWaypoints = entries
            ConfigManager.save()
        }
        if (OerConfig.resetCrystalHollowWaypointsButton) {
            OerConfig.resetCrystalHollowWaypointsButton = false
            WaypointFeatures.resetCrystalHollowWaypoints()
            ConfigManager.save()
        }
        if (OerConfig.turnOffAllFeaturesButton) {
            OerConfig.turnOffAllFeaturesButton = false
            setSwitches(false) { true }
            ConfigManager.save()
            mc.gui.setScreen(null)
        }
        if (OerConfig.turnOffIntensiveFeaturesButton) {
            OerConfig.turnOffIntensiveFeaturesButton = false
            setSwitches(false) { it.isAnnotationPresent(IntensiveFeature::class.java) }
            HudManager.guiElements.values.forEach { if (it.textStyle == TextStyle.CHROMA) it.textStyle = TextStyle.DEFAULT }
            ConfigManager.save()
            mc.gui.setScreen(null)
        }
        if (OerConfig.resetAllFeaturesButton) {
            OerConfig.resetAllFeaturesButton = false
            setSwitches(true) { it.getAnnotation(ConfigOption::class.java).name !in OerConfig.disabledFeatures }
            ConfigManager.save()
            mc.gui.setScreen(null)
        }
    }

    /** Sets every on/off setting that [filter] picks to [value]. */
    private fun setSwitches(value: Boolean, filter: (java.lang.reflect.Field) -> Boolean) {
        for (field in OerConfig::class.java.declaredFields) {
            val option = field.getAnnotation(ConfigOption::class.java) ?: continue
            if (option.type != OptionType.SWITCH || !filter(field)) continue
            try {
                field.isAccessible = true
                field.set(OerConfig, value)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Saves the edited custom commands: slashes are taken out, a command named "oe" is refused,
     * and the enabled ones are registered. 1.8.9 also unregistered the old ones at once; here
     * removed commands stay until the next world join rebuilds the command list.
     */
    private fun saveCustomCommands(newCommands: ArrayList<KeyValueEntry>) {
        OerConfig.commands.forEach { it.replaceInBoth("/", "") }
        if (newCommands.removeIf { it.key == "oe" }) {
            ChatUtils.sendError("You just tried to make a command override the default /oe command. This action has been blocked. Maybe you need to reverse the order?")
        }
        val dispatcher = ClientCommands.getActiveDispatcher()
        if (dispatcher != null) {
            newCommands.filter { it.isEnabled }.forEach { CustomCommand(it).register(dispatcher) }
            ClientCommands.refreshCommandCompletions()
        }
        OerConfig.commands.clear()
        OerConfig.commands.addAll(newCommands)
    }

    /** Closing the settings with a different split floor picked loads that floor's splits. */
    @SubscribeEvent
    fun onGuiOpenChange(event: GuiOpenChangeEvent) {
        if (event.newScreen != null || event.oldScreen !is SettingsScreen) return
        if (OerConfig.autoDungeonSplitFloor != OerConfig.editCustomSplitFloor) {
            DungeonFeatures.loadFloorSplits(OerConfig.editCustomSplitFloor)
        }
        OerConfig.autoDungeonSplitFloor = OerConfig.editCustomSplitFloor
    }

    /** 1,234,567 → "1.2M", 12,345 → "12.3K", smaller numbers with commas. */
    fun formatCompactNumber(value: Int): String = when {
        value / 1000000 >= 1 -> (value / 100000 / 10.0).toString() + "M"
        value / 1000 < 1 -> NumberFormat.getInstance(Locale.US).format(value.toLong())
        else -> (value / 100 / 10.0).toString() + "K"
    }
}
