package dev.cd.openextras_reborn.event

import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.event.game.AttackEntityEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.event.game.ItemTooltipEvent
import dev.cd.openextras_reborn.event.game.PlayerInteractEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.event.game.TickEvent
import dev.cd.openextras_reborn.event.game.WorldEvent
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag

/**
 * Posts OpenExtras Reborn's stand-ins for the Forge events OpenExtras listened to, from Fabric
 * API callbacks. Events that need a mixin are posted from `event.hooks` instead.
 */
object FabricBridge {
    private var lastLevel: ClientLevel? = null

    fun init() {
        ClientTickEvents.START_CLIENT_TICK.register { EventBus.post(TickEvent.ClientTickEvent(TickEvent.Phase.START)) }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            // Fabric has no event for leaving a level, so notice it here.
            if (mc.level == null) lastLevel?.let { unloadLevel(it) }
            EventBus.post(TickEvent.ClientTickEvent(TickEvent.Phase.END))
        }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, level ->
            lastLevel?.let { if (it !== level) unloadLevel(it) }
            lastLevel = level
            EventBus.post(WorldEvent.Load(level))
        }
        ClientEntityEvents.ENTITY_LOAD.register { entity, level -> EventBus.post(EntityJoinWorldEvent(entity, level)) }
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            val partialTicks = Minecraft.getInstance().deltaTracker.getGameTimeDeltaPartialTick(false)
            RenderUtils.beginLevelRender(context)
            try {
                EventBus.post(RenderWorldLastEvent(context, partialTicks))
            } finally {
                RenderUtils.endLevelRender()
            }
        }

        ScreenEvents.BEFORE_INIT.register { _, screen, _, _ ->
            registerScreen(screen)
            EventBus.post(GuiScreenEvent.InitGuiEvent.Pre(screen))
        }
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ -> EventBus.post(GuiScreenEvent.InitGuiEvent.Post(screen)) }

        ItemTooltipCallback.EVENT.register { stack, _, flag, lines -> onTooltip(stack, flag, lines) }

        UseItemCallback.EVENT.register { player, level, _ ->
            if (!level.isClientSide) return@register InteractionResult.PASS
            interact(PlayerInteractEvent(player, PlayerInteractEvent.Action.RIGHT_CLICK_AIR, level, null, null))
        }
        UseBlockCallback.EVENT.register { player, level, _, hit ->
            if (!level.isClientSide) return@register InteractionResult.PASS
            interact(PlayerInteractEvent(player, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK, level, hit.blockPos, hit.direction))
        }
        AttackBlockCallback.EVENT.register { player, level, _, pos, direction ->
            if (!level.isClientSide) return@register InteractionResult.PASS
            interact(PlayerInteractEvent(player, PlayerInteractEvent.Action.LEFT_CLICK_BLOCK, level, pos, direction))
        }
        AttackEntityCallback.EVENT.register { player, level, _, target, _ ->
            if (!level.isClientSide) return@register InteractionResult.PASS
            if (EventBus.post(AttackEntityEvent(player, target))) InteractionResult.FAIL else InteractionResult.PASS
        }
    }

    private fun unloadLevel(level: ClientLevel) {
        lastLevel = null
        EventBus.post(WorldEvent.Unload(level))
    }

    private fun interact(event: PlayerInteractEvent): InteractionResult =
        if (EventBus.post(event)) InteractionResult.FAIL else InteractionResult.PASS

    /** Screen callbacks are per screen, and Fabric clears them on every init. */
    private fun registerScreen(screen: Screen) {
        ScreenEvents.beforeExtract(screen).register { s, graphics, mouseX, mouseY, partialTicks ->
            EventBus.post(GuiScreenEvent.DrawScreenEvent.Pre(s, graphics, mouseX, mouseY, partialTicks))
        }
        ScreenEvents.afterExtract(screen).register { s, graphics, mouseX, mouseY, partialTicks ->
            EventBus.post(GuiScreenEvent.DrawScreenEvent.Post(s, graphics, mouseX, mouseY, partialTicks))
        }

        ScreenKeyboardEvents.allowKeyPress(screen).register { s, key ->
            !EventBus.post(GuiScreenEvent.KeyboardInputEvent.Pre(s, key.key, key.keycode, key.modifiers))
        }
        ScreenKeyboardEvents.afterKeyPress(screen).register { s, key ->
            EventBus.post(GuiScreenEvent.KeyboardInputEvent.Post(s, key.key, key.keycode, key.modifiers))
        }

        ScreenMouseEvents.allowMouseClick(screen).register { s, click -> !postMouse(s, click, pressed = true, pre = true) }
        ScreenMouseEvents.afterMouseClick(screen).register { s, click, consumed ->
            postMouse(s, click, pressed = true, pre = false)
            consumed
        }
        ScreenMouseEvents.allowMouseRelease(screen).register { s, click -> !postMouse(s, click, pressed = false, pre = true) }
        ScreenMouseEvents.afterMouseRelease(screen).register { s, click, consumed ->
            postMouse(s, click, pressed = false, pre = false)
            consumed
        }
        ScreenMouseEvents.allowMouseScroll(screen).register { s, x, y, _, vertical ->
            !EventBus.post(GuiScreenEvent.MouseInputEvent.Pre(s, -1, false, wheel(vertical), x, y))
        }
        ScreenMouseEvents.afterMouseScroll(screen).register { s, x, y, _, vertical, consumed ->
            EventBus.post(GuiScreenEvent.MouseInputEvent.Post(s, -1, false, wheel(vertical), x, y))
            consumed
        }
    }

    /** LWJGL 2 reported 120 per wheel notch. */
    private fun wheel(amount: Double): Int = Math.round(amount * 120).toInt()

    private fun postMouse(screen: Screen, click: MouseButtonEvent, pressed: Boolean, pre: Boolean): Boolean {
        val button = LegacyInput.mouseButton(click.buttonInfo.button)
        val event = if (pre) {
            GuiScreenEvent.MouseInputEvent.Pre(screen, button, pressed, 0, click.x, click.y)
        } else {
            GuiScreenEvent.MouseInputEvent.Post(screen, button, pressed, 0, click.x, click.y)
        }
        return EventBus.post(event)
    }

    /**
     * Forge's ItemTooltipEvent. The lines are handed to handlers as 1.8.9 built them (see
     * [ItemTooltipEvent]); if a handler changed them, the tooltip is rebuilt the way 1.8.9 drew
     * it: the first line with the rarity colour (white for Skyblock items) in front, the rest grey.
     */
    private fun onTooltip(stack: ItemStack, flag: TooltipFlag, lines: MutableList<Component>) {
        if (lines.isEmpty()) return
        val lore = stack.get(DataComponents.LORE)
        val legacy = lines.mapIndexedTo(ArrayList(lines.size)) { i, line ->
            if (i == 0) {
                val name = line.legacyText
                if (stack.has(DataComponents.CUSTOM_NAME)) "§o$name§r" else "$name§r"
            } else {
                val loreIndex = lore?.styledLines()?.indexOf(line) ?: -1
                if (loreIndex >= 0) "§5§o" + lore!!.lines()[loreIndex].legacyText else line.legacyText
            }
        }
        val before = ArrayList(legacy)
        EventBus.post(ItemTooltipEvent(stack, Minecraft.getInstance().player, legacy, flag.isAdvanced))
        if (legacy == before) return
        lines.clear()
        legacy.forEachIndexed { i, text -> lines.add(TextCompat.fromLegacy((if (i == 0) "§f" else "§7") + text)) }
    }
}
