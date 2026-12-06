package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyTextField
import dev.cd.openextras_reborn.common.util.TextCompat
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import dev.cd.openextras_reborn.skyblock.hud.SavedHudElement
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.ClickEvent
import java.awt.Color
import java.lang.reflect.Field
import java.math.BigInteger

/**
 * Settings as one line of text, to copy between installs: the version, the switches packed four
 * to a hex digit, the sliders and colours, and each HUD element's scale and position, joined
 * by `=-=`.
 *
 * Ported from OpenExtras config.core.DebugInfoDump.
 */
object DebugInfoDump {
    private const val SEPARATOR = "=-="

    /** What the last import set, one line per option (`/oe displaySettings`). */
    var debugLines: Array<String> = emptyArray()
        private set

    /**
     * The exports carry the mod's version (OpenExtras wrote its own), so settings from another
     * version, whose options may differ, are refused.
     */
    private val VERSION: String = FabricLoader.getInstance().getModContainer(OpenExtrasReborn.MOD_ID)
        .map { it.metadata.version.friendlyString }.orElse("")

    private fun options(vararg types: OptionType): List<Pair<Field, ConfigOption>> =
        OerConfig::class.java.fields.mapNotNull { field ->
            val option = field.getAnnotation(ConfigOption::class.java) ?: return@mapNotNull null
            if (option.type in types) field to option else null
        }

    private fun switches() = options(OptionType.SWITCH).filter { it.second.name !in OerConfig.disabledFeatures }

    private val huds get() = HudManager.guiElements.values.filter { it !is SavedHudElement }

    fun buildDebugInfo(): String {
        try {
            val builder = StringBuilder(VERSION).append(SEPARATOR)
            val bits = switches().map { (field, _) -> if (field.getBoolean(null)) 1 else 0 }
            builder.append(bits.size).append(SEPARATOR)
            // Each group of four switches, written as binary digits ("1011"), becomes a hex digit.
            for (start in 0..bits.size step 4) {
                if (start >= bits.size) break
                var digits = 0
                for (j in start until start + 4) digits = digits * 10 + (bits.getOrNull(j) ?: 0)
                builder.append(Integer.toString(Integer.parseInt(digits.toString(), 2), 16).uppercase())
            }
            builder.append(SEPARATOR)
            val values = options(OptionType.SLIDER, OptionType.COLOR).map { (field, _) -> field.getInt(null) }
            builder.append(values.size).append(SEPARATOR)
            values.forEach { builder.append(it).append(',') }
            builder.deleteCharAt(builder.length - 1)
            builder.append(SEPARATOR)
            for (hud in huds) {
                builder.append(if (hud.scale == 1.0f) "1" else hud.scale.toString()).append(',')
                builder.append(ratio(hud.xRatio)).append(',')
                builder.append(ratio(hud.yRatio)).append('@')
            }
            builder.deleteCharAt(builder.length - 1)
            return builder.toString()
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.error("Catching", e.cause)
            return "Error. An Error was caught while exporting settings. " + e.javaClass.toString().replace("class ", "")
        }
    }

    private fun ratio(value: Float): String = when (value) {
        1.0f -> "1"
        0.0f -> "0"
        else -> String.format("%,.3f", value)
    }

    fun importSettings(text: String) {
        try {
            if (text.contains("Error.") || !text.contains(SEPARATOR)) return
            val parts = text.split(SEPARATOR, limit = 6)
            if (parts[0] != VERSION) {
                ChatUtils.sendError(
                    "These settings are for a different version. If you would like to force load these (which may cause wrong settings to be enabled), manually change the value.",
                )
                return
            }
            val count = parts[1].toInt()
            val bits = StringBuilder()
            for (c in parts[2].lowercase()) bits.append(BigInteger(c.toString(), 16).toString(2).padStart(4, '0'))
            val switches = BooleanArray(count) { it < bits.length && bits[it] == '1' }
            val log = StringBuilder()
            for ((index, entry) in switches().take(count).withIndex()) {
                val (field, option) = entry
                val value = switches[index]
                field.setBoolean(null, value)
                log.append("§e").append(option.name).append(" §f- §").append(if (value) 'a' else 'c').append(value).append('\n')
            }
            // Values missing from the text are set to 0; extra ones fail the import.
            val values = IntArray(parts[3].toInt())
            for ((index, part) in parts[4].split(",").withIndex()) values[index] = part.toInt()
            for ((index, entry) in options(OptionType.SLIDER, OptionType.COLOR).take(values.size).withIndex()) {
                val (field, option) = entry
                field.setInt(null, values[index])
                log.append("§e").append(option.name).append(" §f- §a").append(values[index]).append('\n')
            }
            val hudParts = parts[5].split("@")
            for ((index, hud) in huds.withIndex()) {
                val part = hudParts[index]
                if (!part.contains(",")) continue
                val (scale, x, y) = part.split(",", limit = 3)
                hud.scale = scale.toFloat()
                hud.moveTo(x.toFloat(), y.toFloat())
            }
            ConfigManager.save()
            debugLines = log.toString().split("\n").toTypedArray()
            ChatUtils.addMessage(
                TextCompat.fromLegacy(OpenExtrasReborn.CHAT_PREFIX + "Imported Settings.").append(
                    TextCompat.fromLegacy(" §eClick Here to View.").withStyle { it.withClickEvent(ClickEvent.RunCommand("oe displaySettings")) },
                ),
            )
        } catch (e: Exception) {
            OpenExtrasReborn.LOGGER.error("Catching", e.cause)
            ChatUtils.sendError("An Error was caught while importing settings. " + e.javaClass.toString().replace("class ", ""))
        }
    }
}

/**
 * `/oe settings`: a box for the settings text, Export to fill it and Import to load it (and
 * close). OpenExtras showed this as a separate desktop window, which the game can't open any
 * more (it runs headless); this screen has the same controls and texts.
 *
 * Ported from OpenExtras config.core.DebugInfoDump.showSettingsTransferWindow.
 */
class SettingsTransferScreen : OerScreen() {
    private lateinit var textField: LegacyTextField

    override fun initGui() {
        super.initGui()
        val text = if (::textField.isInitialized) textField.text else ""
        textField = LegacyTextField(0, width / 2 - 150, height / 2 - 38, 300, 20).apply {
            maxStringLength = Int.MAX_VALUE
            setText(text)
            setFocused(true)
        }
        buttonList.add(LegacyButton(1, width / 2 - 150, height / 2 - 8, 145, 20, "Import"))
        buttonList.add(LegacyButton(2, width / 2 + 5, height / 2 - 8, 145, 20, "Export"))
    }

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 128).rgb, Color(0, 0, 0, 192).rgb)
        LegacyGui.drawCenteredString(g, "§fImport / Export Settings", width / 2, 24, 0)
        LegacyGui.drawString(g, "Settings:", width / 2 - 150, height / 2 - 50, Color.white.rgb)
        textField.drawTextBox(g)
    }

    override fun actionPerformed(button: LegacyButton) {
        when (button.id) {
            1 -> {
                DebugInfoDump.importSettings(textField.text)
                displayGuiScreen(null)
            }
            2 -> textField.setText(DebugInfoDump.buildDebugInfo())
        }
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            displayGuiScreen(null)
            return
        }
        textField.textboxKeyTyped(typedChar, keyCode)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        textField.mouseClicked(mouseX, mouseY, mouseButton)
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun updateScreen() {
        textField.updateCursorCounter()
    }
}
