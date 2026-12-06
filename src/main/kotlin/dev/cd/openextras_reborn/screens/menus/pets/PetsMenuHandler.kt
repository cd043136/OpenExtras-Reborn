package dev.cd.openextras_reborn.screens.menus.pets

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.PetData
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.GuiOpenEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderLivingEvent
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.screens.menus.custommenu.forwardMouseInput
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock
import java.util.Collections
import java.util.WeakHashMap
import java.util.regex.Pattern
import kotlin.math.abs

/**
 * Replaces Hypixel's "Pets" menu with the [PetsMenuScreen] (Custom Pets Menu): while [active] the
 * chest stays open underneath but the custom screen (or a colour picker over it, [customScreen])
 * is drawn instead and gets the mouse and keys. It also keeps the pet list current when a pet item
 * is used (Reorganize Pets Menu), and puts custom skins on pets in the world (Custom Pet Skins),
 * picked with O over another head in a menu.
 *
 * Ported from OpenExtras screens.menus.pets.PetsMenuHandler.
 */
object PetsMenuHandler : ChatListener {
    private val TITLE_PATTERN = Pattern.compile("(?:Pets \\((?<current>\\d+)/(?<max>\\d+)\\)|Pets)")
    private val retexturedEntities: MutableSet<Entity> = Collections.newSetFromMap(WeakHashMap())

    // made on first use: a screen needs the client's font
    val screen: PetsMenuScreen by lazy { PetsMenuScreen(this) }

    /** A colour picker drawn over the menu, or null. */
    var customScreen: PetsColorPickerScreen? = null

    /** The chest screen underneath. */
    var originalScreen: Screen? = null

    /** Whether the custom screen covers the chest. */
    var active = false
        private set

    private var pendingPet: PetData? = null
    private var lastPetUseTime = -1L

    /** The head texture whose replacement is being picked, and when picking started. */
    var skinTargetOwner: String? = null
    var skinPickStartTime = -1L

    /** The chest's slots (null when empty) and the page's 28 pets. */
    var items: Array<ItemStack?>? = null
    var pets: Array<PetEntry?>? = null
    var windowId = -1
    var maxPage = 1
    var page = 1

    /** Where the favourites bar sits; it is never drawn as a HUD element itself. */
    val favoritesBar: HudElement = object : HudElement("Favorite Pets Bar", 0.5f, 0.2f) {
        override fun getHeight() = 0
        override fun getWidth() = 0
        override fun isEnabled() = false
        override fun render() {}
        override fun renderPreview() {}
    }

    init {
        ChatDispatcher.register(this)
    }

    /** Using a pet item adds it to the pet list (Reorganize Pets Menu). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onPlayerInteract(event: PlayerInteractEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.reorganizePetsMenu) return
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR && event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return
        val held = event.entityPlayer.mainHandItem
        if (held.isEmpty || held.item != Items.PLAYER_HEAD) return
        if (Utils.getSkyblockId(held) != "PET") return
        val pet = PetData.fromItemStack(held, true) ?: return
        pendingPet = pet
        pet.uuid = Utils.getItemUuid(held)
        lastPetUseTime = System.currentTimeMillis()
        PetData.refreshDisplayOrder()
        ConfigManager.save()
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!active) return
        // 1.8.9's Hypixel filled the menu slot by slot; a modern client may get the whole chest at
        // once, so it is read the same way
        for (slot in 0 until minOf(event.items.size, 54)) storeSlot(slot, event.items[slot])
        screen.refreshButtons()
        screen.initGui()
    }

    @SubscribeEvent
    fun onSetSlot(event: SetSlotEvent) {
        if (active) storeSlot(event.slot, event.stack)
    }

    /** Keeps chest slot [slot] (0 to 53) and, for the 7×4 middle, the pet in it. */
    private fun storeSlot(slot: Int, stack: ItemStack) {
        if (slot !in 0..53) return
        val item = stack.takeUnless { it.isEmpty }
        if (slot == 52) warnIfNotRaritySort(item)
        val items = items ?: return
        if (slot >= items.size) return
        items[slot] = item
        val index = slot - 9
        if (index < 0) return
        val row = index / 9
        var column = index % 9
        if (column == 0 || column == 8) return
        column--
        val petIndex = row * 7 + column
        if (petIndex > 27) return
        pets?.set(petIndex, PetEntry(item, slot))
    }

    /** Some features only work with the menu sorted by rarity. */
    fun warnIfNotRaritySort(stack: ItemStack?) {
        if (stack == null || stack.item != Items.HOPPER || !stack.hoverName.legacyText.contains("Sort")) return
        if (Utils.getLore(stack).none { it.contains("▶ Rarity") }) {
            ChatUtils.sendError("Currently certain Pet Features only work on §aRarity Sort. §c There may be issues on this sort mode!")
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!active) return
        event.isCanceled = true
        try {
            (customScreen ?: screen).forwardMouseInput(event, PetsMenuScreen.guiScale)
        } catch (_: Exception) {
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    fun onKeyboardInputPre(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        if (!active) return
        event.isCanceled = true
        try {
            (customScreen ?: screen).keyTyped(0.toChar(), LegacyInput.keyCode(event.key))
        } catch (_: Exception) {
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    fun onCharTypedPre(event: GuiScreenEvent.CharTypedEvent.Pre) {
        if (!active) return
        event.isCanceled = true
        try {
            (customScreen ?: screen).keyTyped(event.typedChar, LegacyInput.KEY_NONE)
        } catch (_: Exception) {
        }
    }

    /**
     * Lays the custom screen out at GUI scale 2, drawn at [PetsMenuScreen.guiScale] times that; with
     * Default Pets Menu at the chest's own size.
     */
    @SubscribeEvent
    fun onInitGuiPre(event: GuiScreenEvent.InitGuiEvent.Pre) {
        if (!active || event.gui !is AbstractContainerScreen<*>) return
        if (!OerConfig.defaultPetsMenu) {
            PetsMenuScreen.guiScale = 2.0f / LegacyGui.scaleFactor
            screen.width = LegacyGui.displayWidth / 2
            screen.height = LegacyGui.displayHeight / 2
        } else {
            PetsMenuScreen.guiScale = 1.0f
            screen.width = event.gui.width
            screen.height = event.gui.height
        }
        originalScreen = event.gui
    }

    @SubscribeEvent
    fun onOpenWindow(event: OpenWindowEvent) {
        active = false
        if (!LocationTracker.onSkyblock || event.guiId != "minecraft:chest" || !OerConfig.customPetsMenu) return
        val cleanText = TextCompat.stripFormatting(event.title.string)
        if (!cleanText.contains("Pets")) return
        val matcher = TITLE_PATTERN.matcher(cleanText)
        if (!matcher.find()) return
        active = true
        maxPage = matcher.group("max")?.toInt() ?: 1
        page = matcher.group("current")?.toInt() ?: 1
        windowId = event.windowId
        items = arrayOfNulls(event.slotCount)
        pets = arrayOfNulls(28)
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onGuiOpen(event: GuiOpenEvent) {
        if (!active) return
        if (event.gui !is ContainerScreen || !OerConfig.customPetsMenu) active = false
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    fun onDrawScreenPre(event: GuiScreenEvent.DrawScreenEvent.Pre) {
        if (!OerConfig.customPetsMenu) active = false
        if (!active) return
        event.isCanceled = true
        (customScreen ?: screen).drawScreen(event.graphics, event.mouseX, event.mouseY, event.renderPartialTicks)
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        // the pet used last didn't go into the menu after all
        if (cleanText.contains("You may only have up to 100 pets in your pet menu!") && System.currentTimeMillis() - lastPetUseTime < 2000L) {
            pendingPet?.let { PetData.pets.remove(it) }
            lastPetUseTime = -1L
            PetData.refreshDisplayOrder()
            ConfigManager.save()
        }
        if (cleanText.contains("Hide Pets is now disabled!")) retexturedEntities.clear()
    }

    /**
     * Custom Pet Skins: an armour stand holding a head whose texture has a replacement takes it when
     * a named stand near it, facing the same way, carries the player's name (so only the player's own
     * pet changes). Each stand is looked at until that happens or it turns out to hold no head.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    fun onRenderLivingPre(event: RenderLivingEvent.Pre) {
        val entity = event.entity
        val pitch = entity.xRot
        if (!OerConfig.customPetSkins || entity !is ArmorStand) return
        val mc = Minecraft.getInstance()
        val name = mc.player?.name?.string ?: return
        if (entity in retexturedEntities) return
        val stack = entity.getItemBySlot(EquipmentSlot.MAINHAND)
        val texture = if (stack.item == Items.PLAYER_HEAD) stack.skullTexture() else null
        if (texture == null) {
            retexturedEntities.add(entity)
            return
        }
        val level = mc.level ?: return
        for (stand in level.getEntitiesOfClass(ArmorStand::class.java, entity.boundingBox.inflate(1.0))) {
            val yawDifference = abs(entity.yRot - stand.yRot) % 360.0f
            if (stand.xRot == pitch &&
                (yawDifference < 20.0f || yawDifference > 340.0f) &&
                stand.hasCustomName() &&
                stand.name.string.contains(name)
            ) {
                val replacement = CachedData.customSkullsByName[texture] ?: continue
                stack.set(DataComponents.PROFILE, replacement)
                retexturedEntities.add(entity)
                retexturedEntities.add(stand)
                break
            }
        }
    }

    /** Within 15 seconds of "Edit Pet Skins", O over a head in a menu takes its texture for the pet's. */
    @SubscribeEvent
    fun onKeyboardInput(event: GuiScreenEvent.KeyboardInputEvent) {
        if (System.currentTimeMillis() - skinPickStartTime >= 15000L || LegacyInput.keyCode(event.key) != LegacyInput.KEY_O) return
        if (Minecraft.getInstance().player == null) return
        val gui = event.gui as? AbstractContainerScreen<*> ?: return
        val slot = (gui as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
        val stack = slot.item
        if (stack.isEmpty || ((stack.item as? BlockItem)?.block !is AbstractSkullBlock)) return
        skinPickStartTime = -1L
        val texture = stack.get(DataComponents.PROFILE)?.partialProfile()?.properties()?.get("textures")?.firstOrNull()?.value()
        if (texture == null) {
            ChatUtils.sendError("This is not a valid skull to copy data for!")
            return
        }
        val key = skinTargetOwner ?: return
        OerConfig.customPetSkull.removeIf { it.key == key }
        OerConfig.customPetSkull.add(KeyValueEntry(key, texture))
        ConfigManager.save()
        ChatUtils.sendInfo("Added new pet skin texture. You may need to swap lobbies to see effects.")
        pets?.forEach { it?.applyCustomSkin() }
    }

    fun clearRetexturedEntities() {
        retexturedEntities.clear()
    }
}
