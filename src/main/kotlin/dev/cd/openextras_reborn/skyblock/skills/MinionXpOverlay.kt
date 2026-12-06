package dev.cd.openextras_reborn.skyblock.skills

import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.EventPriority
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.game.GuiScreenEvent
import dev.cd.openextras_reborn.features.MiscFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.screens.guieditor.OerButton
import dev.cd.openextras_reborn.screens.menus.OerTextField
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import java.awt.Color

/**
 * Show Exp In Minions: in a minion's menu on the Private Island, a panel left of the chest shows
 * roughly what the stored items sell for, and a panel to the right holds the Cookie Buff, Skill
 * Boost and Pet Buff toggles with the "Total %" multiplier field.
 *
 * Ported from OpenExtras skyblock.skills.MinionXpOverlay.
 */
object MinionXpOverlay {
    private val PANEL_TOP = Color(10, 10, 10, 140).rgb
    private val PANEL_BOTTOM = Color(10, 10, 10, 80).rgb

    private var minionScreen: Screen? = null
    private var totalItemValue = 0.0
    private var lines: List<String> = emptyList()
    private var customMultiplier = -1.0

    private var cookieBuffButton: OerButton? = null
    private var skillBoostButton: OerButton? = null
    private var petBuffButton: OerButton? = null
    private var percentField: OerTextField? = null
    private val buttons = ArrayList<OerButton>()

    /** Pet Buff only toggles while Show Active Pet is on. */
    private class PetBuffButton(id: Int, x: Int, y: Int, text: String) : OerButton(id, x, y, text, false) {
        override fun mousePressed(mouseX: Int, mouseY: Int): Boolean {
            if (OerConfig.showActivePet) return super.mousePressed(mouseX, mouseY)
            if (enabled && visible && mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height) {
                ChatUtils.sendError("You must have §aShow Active Pet§c enabled to use this calculation!")
            }
            return false
        }
    }

    private fun initButtons(screen: Screen) {
        val gui = screen as AccessorAbstractContainerScreen
        val x = gui.oerLeftPos + 196
        val top = gui.oerTopPos
        if (buttons.isEmpty()) {
            percentField = OerTextField(0, x, top + 80, 80, 20, "Total %: ")
            OerButton(1, x, top + 20, "Cookie Buff", false).also { cookieBuffButton = it; buttons += it }
            OerButton(2, x, top + 40, "Skill Boost", false).also { skillBoostButton = it; buttons += it }
            PetBuffButton(3, x, top + 60, "Pet Buff").also { petBuffButton = it; buttons += it }
        } else {
            buttons.forEachIndexed { i, button ->
                button.xPosition = x
                button.yPosition = top + 20 + 20 * i
            }
            percentField?.let {
                it.xPosition = x
                it.yPosition = top + 80
            }
        }
    }

    /** The field shows the multiplier the toggles give, unless a custom one was typed. */
    private fun recalculate() {
        if (customMultiplier == -1.0) {
            var multiplier = 1.0
            if (cookieBuffButton?.toggled == true) multiplier *= 1.2
            if (skillBoostButton?.toggled == true) multiplier *= 1.2
            percentField?.setText(HudRenderable.formatCompact(multiplier * 100.0))
        }
        lines = listOf("Profit: ~" + HudRenderable.formatCompact(totalItemValue))
    }

    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        val screen = event.screen as? ContainerScreen ?: return
        val name = screen.title.string
        if (!name.contains("Minion") || !LocationTracker.areaName.contains("Private Island") ||
            name.contains("Recipe") || name.contains("Crafted") || name.contains("Oddities") || name.contains("➜") ||
            !OerConfig.showExpInMinions
        ) return
        // A minion chest is its first three rows; a minion's storage is the 3×5 block from slot 20,
        // skipping the second column.
        val chest = name.contains("Chest")
        val range = if (chest) 0 until 27 else 20 until 46
        totalItemValue = 0.0
        val prices = MiscFeatures.itemPrices
        for (i in range) {
            val stack = event.items.getOrNull(i) ?: continue
            if (stack.isEmpty || (!chest && i % 9 == 1)) continue
            val id = Utils.getSkyblockId(stack)
            if (id.isEmpty()) continue
            prices?.get(id)?.let { totalItemValue += it * stack.count }
        }
        minionScreen = screen
        initButtons(screen)
        recalculate()
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onMouseInputPre(event: GuiScreenEvent.MouseInputEvent.Pre) {
        if (!OerConfig.showExpInMinions || event.gui !== minionScreen || buttons.isEmpty() || !event.buttonState) return
        val field = percentField ?: return
        val x = event.mouseX.toInt()
        val y = event.mouseY.toInt()
        val pressed = buttons.any { it.mousePressed(x, y) }
        if (pressed) {
            event.isCanceled = true
        } else {
            field.mouseClicked(x, y, 0)
        }
        if (pressed || field.text.isEmpty()) {
            customMultiplier = -1.0
            recalculate()
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onKeyboardInputPre(event: GuiScreenEvent.KeyboardInputEvent.Pre) {
        if (handleKey(0.toChar(), LegacyInput.keyCode(event.key))) event.isCanceled = true
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    fun onCharTypedPre(event: GuiScreenEvent.CharTypedEvent.Pre) {
        if (handleKey(event.typedChar, LegacyInput.KEY_NONE)) event.isCanceled = true
    }

    /** Every key goes to the focused field; Escape unfocuses it, and a typed number sets the multiplier. */
    private fun handleKey(typedChar: Char, keyCode: Int): Boolean {
        val field = percentField ?: return false
        if (!OerConfig.showExpInMinions || !field.focused) return false
        val before = field.text
        if (keyCode == LegacyInput.KEY_ESCAPE) field.setFocused(false)
        if (field.textboxKeyTyped(typedChar, keyCode)) {
            val after = field.text
            if (before.isEmpty() && after.isEmpty()) customMultiplier = -1.0
            after.toDoubleOrNull()?.let { customMultiplier = it / 100.0 }
            recalculate()
        }
        return true
    }

    @SubscribeEvent
    fun onInitGuiPost(event: GuiScreenEvent.InitGuiEvent.Post) {
        if (OerConfig.showExpInMinions && event.gui === minionScreen) initButtons(event.gui)
    }

    @SubscribeEvent
    fun onDrawScreenPost(event: GuiScreenEvent.DrawScreenEvent.Post) {
        if (!OerConfig.showExpInMinions || event.gui !== minionScreen || lines.isEmpty()) return
        val g = event.graphics
        val gui = event.gui as AccessorAbstractContainerScreen
        val left = gui.oerLeftPos - 150
        val top = gui.oerTopPos
        LegacyGui.drawGradientRect(g, left, top + 15, left + 120, top + 30 + 20, PANEL_TOP, PANEL_BOTTOM)
        lines.forEachIndexed { i, line -> LegacyGui.drawString(g, line, left + 10, top + 30 + 20 * i, 65280) }
        LegacyGui.drawGradientRect(g, gui.oerLeftPos + 191, top + 15, gui.oerLeftPos + 311, top + 105, PANEL_TOP, PANEL_BOTTOM)
        buttons.forEach { it.drawButton(g, event.mouseX, event.mouseY) }
        percentField?.drawTextBox(g)
    }
}
