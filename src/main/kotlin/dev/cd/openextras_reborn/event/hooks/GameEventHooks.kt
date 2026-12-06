package dev.cd.openextras_reborn.event.hooks

import net.minecraft.client.Minecraft
import dev.cd.openextras_reborn.skyblock.skills.combat.crimson.CrimsonIsleFeatures
import net.minecraft.world.entity.player.Inventory
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.BlockChangeEvent
import dev.cd.openextras_reborn.event.EventBus
import dev.cd.openextras_reborn.event.GuiOpenChangeEvent
import dev.cd.openextras_reborn.event.LeftClickEvent
import dev.cd.openextras_reborn.event.MiddleClickEvent
import dev.cd.openextras_reborn.event.PlaySoundEvent
import dev.cd.openextras_reborn.event.SpawnParticleEvent
import dev.cd.openextras_reborn.event.container.ContainerTooltipEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandEquipEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.entity.EntityDeathStatusEvent
import dev.cd.openextras_reborn.event.entity.EntityHurtStatusEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.GuiOpenEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.InputEvent
import dev.cd.openextras_reborn.event.game.LivingDeathEvent
import dev.cd.openextras_reborn.event.game.LivingUpdateEvent
import dev.cd.openextras_reborn.event.game.RenderLivingEvent
import java.util.Optional
import dev.cd.openextras_reborn.common.util.Utils
import net.minecraft.world.item.Items
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SyncedDataHolder
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

/**
 * The bodies of OpenExtras Reborn's event mixins, so the Java mixins stay one call long.
 *
 * Ported from the event-posting parts of OpenExtras's mixins (system.MixinMinecraft,
 * MixinSoundManager, game.MixinDataWatcher, MixinWorld, render.MixinEntityLivingBase,
 * MixinGuiContainer) and from the Forge hooks they relied on.
 */
object GameEventHooks {
    /** The player let go of the item in use; a bow fires ArrowLooseEvent. */
    @JvmStatic
    fun onReleaseUsingItem(player: net.minecraft.world.entity.player.Player) {
        val stack = player.useItem
        if (stack.item !is net.minecraft.world.item.BowItem) return
        val charge = stack.getUseDuration(player) - player.useItemRemainingTicks
        EventBus.post(dev.cd.openextras_reborn.event.game.ArrowLooseEvent(player, stack, charge))
    }

    /** After the main-hand swing of an attack. */
    @JvmStatic
    fun onLeftClick() {
        try {
            EventBus.post(LeftClickEvent())
        } catch (_: Exception) {
        }
        if (OerConfig.leftClickZapperUndo) {
            val player = Minecraft.getInstance().player ?: return
            val held = player.mainHandItem
            if (held.`is`(Items.FLINT) && Utils.getSkyblockId(held) == "BLOCK_ZAPPER") player.connection.sendCommand("undozap")
        }
    }

    /** Before the middle-click pick. Returns true to cancel it. */
    @JvmStatic
    fun onMiddleClick(): Boolean = EventBus.post(MiddleClickEvent())

    /**
     * Before a screen change: OpenExtras's GuiOpenChangeEvent, then Forge's GuiOpenEvent. Returns
     * the event; when it was cancelled the current screen stays, otherwise its `gui` is shown.
     *
     * TODO(port): 1.8.9 replaced a null screen with the title or game-over screen before these
     * events; 26.3 does that inside setScreen, so handlers see null there.
     */
    @JvmStatic
    fun onSetScreen(current: Screen?, screen: Screen?): GuiOpenEvent {
        if (current !== screen) EventBus.post(GuiOpenChangeEvent(current, screen))
        val event = GuiOpenEvent(screen)
        EventBus.post(event)
        return event
    }

    /** Before a screen is drawn. Returns true when a handler cancelled the screen's own drawing. */
    @JvmStatic
    fun onDrawScreenPre(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float): Boolean =
        EventBus.post(GuiScreenEvent.DrawScreenEvent.Pre(screen, graphics, mouseX, mouseY, partialTicks))

    /** A character typed in [screen]; true when a handler took it (the screen then doesn't get it). */
    @JvmStatic
    fun onCharTyped(screen: Screen, codepoint: Int): Boolean =
        codepoint <= 0xFFFF && EventBus.post(GuiScreenEvent.CharTypedEvent.Pre(screen, codepoint.toChar()))

    /** Forge's RenderLivingEvent.Pre: [entity] is about to be drawn. */
    @JvmStatic
    fun onRenderLivingPre(entity: LivingEntity) {
        EventBus.post(RenderLivingEvent.Pre(entity))
    }

    /**
     * Forge's ClientChatReceivedEvent, before a system message or action bar text is shown.
     * Returns the message to show, or null to drop it.
     */
    @JvmStatic
    fun onChatReceived(type: Byte, message: Component): Component? {
        val event = ClientChatReceivedEvent(type, message)
        if (EventBus.post(event)) return null
        return event.message
    }

    /** Before a sound plays. Returns true to cancel it. */
    @JvmStatic
    fun onPlaySound(sound: SoundInstance): Boolean = EventBus.post(PlaySoundEvent(sound))

    /** Before a client particle is created. Returns true to cancel it. */
    @JvmStatic
    fun onSpawnParticle(
        options: ParticleOptions, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double,
    ): Boolean = EventBus.post(SpawnParticleEvent(options, x, y, z, dx, dy, dz))

    /** Before a block changes in the client level. */
    @JvmStatic
    fun onSetBlock(level: Level, pos: BlockPos, state: BlockState, flags: Int) {
        if (!level.isClientSide) return
        val old = level.getBlockState(pos)
        if (state !== old) EventBus.post(BlockChangeEvent(pos, old, state, flags))
    }

    /**
     * Before an entity data value from the server is stored. Armour stand names go through
     * [ArmorStandRenameEvent], compared as legacy `§` strings like 1.8.9's string names.
     * Returns the value to store.
     */
    @JvmStatic
    fun onAssignValue(owner: SyncedDataHolder, value: SynchedEntityData.DataValue<*>): SynchedEntityData.DataValue<*> {
        if (!LocationTracker.onSkyblock) return value
        if (owner !is ArmorStand || value.id != Entity.DATA_CUSTOM_NAME.id) return value
        val name = (value.value as? Optional<*>)?.orElse(null) as? Component
        val text = name.legacyText
        val current = owner.customName.legacyText
        if (text == current) return value
        val event = if (current.isEmpty()) ArmorStandRenameEvent(owner, text) else ArmorStandRenameEvent(owner, text, current)
        if (EventBus.post(event)) owner.discard()
        if (event.newName == text) return value
        return SynchedEntityData.DataValue(
            value.id, EntityDataSerializers.OPTIONAL_COMPONENT, Optional.of<Component>(TextCompat.fromLegacy(event.newName)),
        )
    }

    /** Before an entity is added to the client level; true if it is kept out. */
    @JvmStatic
    fun onEntityJoin(level: ClientLevel, entity: Entity): Boolean =
        EventBus.post(EntityJoinWorldEvent(entity, level))

    /** Before a client living entity ticks; true if the tick is skipped. */
    @JvmStatic
    fun onLivingUpdate(entity: LivingEntity): Boolean =
        entity.level().isClientSide && EventBus.post(LivingUpdateEvent(entity))

    /** Before a slot of the player's inventory changes from [old] to [stack]: thunder bottle charges. */
    @JvmStatic
    fun onInventorySetItem(inventory: Inventory, old: ItemStack, stack: ItemStack) {
        if (!LocationTracker.onSkyblock || !OerConfig.displayThunderBottles || inventory.player !== Minecraft.getInstance().player) return
        CrimsonIsleFeatures.updateThunderBottle(old, stack)
    }

    /** Before an item is put in an armour stand's slot. */
    @JvmStatic
    fun onSetItemSlot(entity: LivingEntity, slot: EquipmentSlot, stack: ItemStack) {
        if (entity !is ArmorStand) return
        val legacySlot = when (slot) {
            EquipmentSlot.MAINHAND -> 0
            EquipmentSlot.FEET -> 1
            EquipmentSlot.LEGS -> 2
            EquipmentSlot.CHEST -> 3
            EquipmentSlot.HEAD -> 4
            else -> return
        }
        EventBus.post(ArmorStandEquipEvent(entity, legacySlot, stack))
    }

    /**
     * The server reported damage to [entity]. In 1.8.9 this was entity status 2; 26.3 sends a
     * damage event packet instead.
     */
    @JvmStatic
    fun onDamageEvent(entity: LivingEntity) {
        if (OerConfig.showDamageCalculations) EventBus.post(EntityHurtStatusEvent(entity))
    }

    /** Entity status [id] from the server; 3 is a death. */
    @JvmStatic
    fun onEntityEvent(entity: LivingEntity, id: Byte) {
        if (id.toInt() != 3) return
        if (OerConfig.showDamageCalculations) EventBus.post(EntityDeathStatusEvent(entity))
        EventBus.post(LivingDeathEvent(entity))
    }

    /** Before a container screen draws its tooltip. Returns true to skip the tooltip. */
    @JvmStatic
    fun onContainerTooltip(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int): Boolean =
        EventBus.post(ContainerTooltipEvent(mouseX, mouseY, screen, graphics))

    /** After a key event that arrived while no screen was open. */
    @JvmStatic
    fun onKeyInput(key: Int, scanCode: Int, action: Int, modifiers: Int) {
        EventBus.post(InputEvent.KeyInputEvent(key, scanCode, action, modifiers))
    }
}
