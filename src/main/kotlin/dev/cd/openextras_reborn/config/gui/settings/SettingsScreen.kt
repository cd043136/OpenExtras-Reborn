package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyGui.FONT_HEIGHT
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.util.DelayedTask
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.NewFeature
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.screens.PatchNotesScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color
import java.lang.reflect.Field
import java.util.Locale

/**
 * The settings screen: category tabs, a search box, the scrolling list of settings with their
 * switches, sliders, edit buttons and colour wheels, favourites, and the Profiles and Updater
 * buttons.
 *
 * Everything is laid out for GUI scale 2 (half the window's pixel size) and drawn under a
 * `2 / scale` transform, so it looks the same at every GUI scale, as in OpenExtras.
 *
 * Ported from OpenExtras config.gui.settings.SettingsScreen.
 */
class SettingsScreen : LegacyScreen() {
    private val categories = ArrayList<SettingsCategory>()
    private lateinit var searchField: SettingsSearchField
    private var allEntries = ArrayList<SettingEntry>()
    private val newEntries = ArrayList<SettingEntry>()
    private var favoriteEntries = ArrayList<SettingEntry>()
    var sliderDragging = false
    private lateinit var searchCategory: SettingsCategory
    private var newFeaturesCategory: SettingsCategory? = null
    private lateinit var selectedCategory: SettingsCategory
    private var favoritesCategory: SettingsCategory? = null
    private var listPanel: SettingsListPanel? = null
    var openTime = System.currentTimeMillis()
        private set

    init {
        for (field in OerConfig::class.java.fields) {
            val option = field.getAnnotation(ConfigOption::class.java) ?: continue
            if (!OerConfig.disabledFeatures.contains(option.name)) addOption(option, field)
        }
    }

    private val virtualWidth: Int get() = (LegacyGui.displayWidth / 2.0).toInt()
    private val virtualHeight: Int get() = LegacyGui.displayHeight / 2

    private fun newListPanel(category: SettingsCategory): SettingsListPanel {
        val left = minOf(60, (LegacyGui.displayWidth / 20.0).toInt())
        return SettingsListPanel(virtualWidth - left - 30, 45, virtualHeight - 35, left, 15, category)
    }

    override fun initGui() {
        openTime = System.currentTimeMillis()
        allEntries = ArrayList()
        searchField = SettingsSearchField(0, 0, 0)
        searchField.highlighted = true
        searchField.canLoseFocus = true
        searchField.setFocused(false)
        categories.remove(favoritesCategory)
        val favorites = SettingsCategory("Favorites")
        favoritesCategory = favorites
        categories.remove(newFeaturesCategory)
        val newFeatures = SettingsCategory("New Features")
        newFeaturesCategory = newFeatures
        favoriteEntries = ArrayList()
        refreshEntries()
        scaleFactor = LegacyGui.scaleFactor
        selectedCategory = categories[0]
        listPanel = newListPanel(selectedCategory)

        val size = categories.size
        val widest = categories.maxOfOrNull { font.width(it.name) }?.coerceAtLeast(0) ?: 0
        val buttonWidth = widest + 10
        var spacing = buttonWidth * 0.2
        if (buttonWidth * size + spacing * (size - 1) > virtualWidth) {
            spacing = (virtualWidth - buttonWidth * size).toDouble() / (size - 1) - 5.0
        }
        for (category in categories) {
            category.assignIndex()
            buttonList.add(
                SettingsFlatButton(
                    category.index,
                    (virtualWidth / 2 - buttonWidth / 2 + (category.index - size / 2) * (buttonWidth + spacing)).toInt(),
                    20, buttonWidth, 20, category.name,
                ),
            )
            for (subcategory in category.subcategories) {
                for (entry in subcategory.entries) {
                    val control: LegacyButton = if (entry.type == OptionType.SLIDER) {
                        SettingSliderButton(
                            entry.id, (LegacyGui.displayWidth / 2.0 * 3.0 / 4.0 - 40.0 + 5.0).toInt(),
                            virtualHeight / 2 - FONT_HEIGHT * 3, 120, 20, entry,
                        )
                    } else {
                        SettingToggleButton(
                            entry.id, virtualWidth * 3 / 4 - 40 + 28,
                            virtualHeight / 2 - FONT_HEIGHT * 3, 64, 36, entry,
                        )
                    }
                    entry.setControlButton(control)
                    if (!allEntries.contains(entry)) allEntries.add(entry)
                    entry.displayName = subcategory.name
                    buttonList.add(control)
                    val star = SettingFavoriteButton(
                        entry.id + 1000, virtualWidth / 6 - 22,
                        (virtualHeight / 2 - FONT_HEIGHT * 2.0).toInt(), 16, 16, entry,
                    )
                    entry.favoriteButton = star
                    buttonList.add(star)
                    entry.setVisible(false)
                }
            }
        }

        val newOnes = ArrayList<SettingEntry>()
        for (entry in allEntries) {
            if (entry.isFavoriteKeySaved()) {
                entry.setVisible(false)
                entry.favorite = true
                favoriteEntries.add(entry)
            } else {
                entry.setVisible(false)
                entry.favorite = false
            }
            if (entry.field.isAnnotationPresent(NewFeature::class.java)) newOnes.add(entry)
        }
        addToCategory(favorites, favoriteEntries)
        categories.add(favorites)
        favorites.assignIndex()
        addToCategory(newFeatures, newOnes)
        categories.add(newFeatures)
        newFeatures.assignIndex()
        buttonList.add(SettingsFlatButton(favorites.index, 20, virtualHeight - 30, buttonWidth, 20, favorites.name))
        buttonList.add(
            SettingsFlatButton(newFeatures.index, (LegacyGui.displayWidth / 2.0 - 20.0 - buttonWidth).toInt(), virtualHeight - 30, buttonWidth, 20, newFeatures.name),
        )
        buttonList.forEach { it.enabled = it.id != selectedCategory.index }
        buttonList.add(SettingsFlatButton(-200, 25 + buttonWidth, virtualHeight - 30, font.width("  Profiles  "), 20, "Profiles"))
        val updaterWidth = font.width("  Updater  ")
        buttonList.add(
            SettingsFlatButton(-201, (LegacyGui.displayWidth / 2.0 - 20.0 - buttonWidth).toInt() - updaterWidth - 5, virtualHeight - 30, updaterWidth, 20, "Updater"),
        )
    }

    override fun drawScreen(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        if (RenderUtils.animateNextGuiOpen) {
            val elapsed = System.currentTimeMillis() - openTime
            var fade = 0.5f
            if (elapsed <= 1000) fade = elapsed.toFloat() / (1000 * 2)
            val alpha = (127.0f * fade).toInt()
            LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, alpha).rgb, Color(0, 0, 0, alpha + 32).rgb)
            if (elapsed <= 500L) return
        } else if (mc.level != null) {
            LegacyGui.drawGradientRect(g, 0, 0, width, height, Color(0, 0, 0, 64).rgb, Color(0, 0, 0, 96).rgb)
        }
        val pose = g.pose()
        pose.pushMatrix()
        val s = scale
        pose.scale(s, s)
        val panel = listPanel
        if (panel != null) {
            panel.drawScreen(g, (mouseX / s).toInt(), (mouseY / s).toInt())
            searchField.drawTextBox(g)
            val category = panel.category!!
            if (category == favoritesCategory && favoriteEntries.isEmpty()) {
                pose.pushMatrix()
                pose.translate(
                    (virtualWidth / 2.0 - font.width("No Favorites :(")).toFloat(),
                    (virtualHeight / 2.0 - FONT_HEIGHT).toFloat(),
                )
                pose.scale(2.0f, 2.0f)
                LegacyGui.drawString(g, "No Favorites :(", 0, 0, Color.RED.brighter().rgb)
                pose.popMatrix()
            }
            drawEntries(g, panel, category)
        }
        super.drawScreen(g, mouseX, mouseY, partialTicks)
        pose.popMatrix()
    }

    private fun drawEntries(g: GuiGraphicsExtractor, panel: SettingsListPanel, category: SettingsCategory) {
        val pose = g.pose()
        val listTop = maxOf((0.0884086444 * virtualHeight).toInt(), 45)
        val listBottom = minOf((virtualHeight * 0.9115913555992141).toInt(), virtualHeight - 35)
        val scroll = (listTop * 2 - panel.scrollDistance).toInt()
        var y = 0
        for (subcategory in category.subcategories) {
            val name = subcategory.name
            y = (y + FONT_HEIGHT * 4 / 3.0).toInt()
            val headerY = y + scroll - FONT_HEIGHT / 2.0
            if (headerY >= listTop - 2 + FONT_HEIGHT * 4 / 3.0 && headerY <= virtualHeight - 48 - FONT_HEIGHT * 4 / 3.0) {
                pose.pushMatrix()
                pose.translate((virtualWidth / 2.0 - font.width(name) * 4.0 / 3.0).toFloat(), headerY.toFloat())
                pose.scale(2.6666666666666665f, 2.6666666666666665f)
                LegacyGui.drawString(g, name, 0, -4, "28e072".toInt(16))
                pose.popMatrix()
            }
            y += FONT_HEIGHT * 10 / 3
            for (entry in subcategory.entries) {
                val entryY = y + scroll - FONT_HEIGHT / 2.0
                if (entryY >= listTop - 2 + FONT_HEIGHT * 1.0 && entryY <= listBottom - 17 - FONT_HEIGHT * 2) {
                    pose.pushMatrix()
                    pose.translate((virtualWidth / 6.0).toFloat(), entryY.toFloat())
                    pose.scale(2.0f, 2.0f)
                    LegacyGui.drawString(g, entry.name, 0, -4, if (entry.useAtOwnRisk) 14372917 else 16109890)
                    pose.scale(0.4857142857142857f, 0.4857142857142857f)
                    val description = entry.description
                    if (description.contains("\n")) {
                        var offset = 0
                        for (line in description.split("\n")) {
                            LegacyGui.drawString(g, line, 0, 15 + offset, 16579836)
                            offset += FONT_HEIGHT
                        }
                        // only a visible entry's extra lines move the ones below it, as in OpenExtras
                        y += offset
                    } else {
                        LegacyGui.drawString(g, description, 0, 15, 16579836)
                    }
                    pose.popMatrix()
                    entry.setY(entryY.toInt() - FONT_HEIGHT)
                    entry.setVisible(true)
                } else {
                    entry.setVisible(false)
                }
                y += FONT_HEIGHT * 16 / 3
            }
        }
    }

    override fun onGuiClosed() {
        ConfigManager.save()
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == LegacyInput.KEY_ESCAPE) {
            if (searchField.focused) {
                searchField.setFocused(false)
            } else {
                displayGuiScreen(null)
            }
        }
        if (!searchField.focused && keyCode == LegacyInput.KEY_F &&
            LegacyInput.isCtrlKeyDown() && !LegacyInput.isShiftKeyDown() && !LegacyInput.isAltKeyDown()
        ) {
            searchField.setFocused(true)
            return
        }
        if (!searchField.textboxKeyTyped(typedChar, keyCode)) return
        if (searchField.text == "") {
            selectedCategory = categories[0]
            buttonList.forEach { if (it.id == selectedCategory.index) it.enabled = false }
            allEntries.forEach { it.setVisible(false) }
            listPanel = newListPanel(selectedCategory)
            return
        }
        val search = SettingsCategory("Search")
        searchCategory = search
        val query = searchField.text.lowercase(Locale.ROOT)
        val matches = ArrayList<SettingEntry>()
        for (entry in allEntries) {
            entry.setVisible(false)
            if (entry.name.lowercase().contains(query) || entry.description.lowercase().contains(query) ||
                entry.displayName.lowercase().contains(query)
            ) {
                matches.add(entry)
            }
        }
        addToCategory(search, matches)
        listPanel = newListPanel(search)
        for (category in categories) {
            for (button in buttonList) if (button.id == category.index) button.enabled = true
        }
        searchField.highlighted = !(search.subcategories.isEmpty() && searchField.text != "")
    }

    override fun actionPerformed(button: LegacyButton) {
        when {
            button.id == -200 -> displayGuiScreen(ProfilesScreen.instance)
            button.id == -201 -> displayGuiScreen(PatchNotesScreen.instance)
            button.id < 100 -> selectCategory(button)
            button.id < 1000 -> {
                for (entry in allEntries) {
                    if (entry.id != button.id) continue
                    when (entry.type) {
                        OptionType.SWITCH -> entry.toggleSwitch()
                        OptionType.BUTTON -> {
                            entry.toggleSwitch()
                            DelayedTask({ entry.toggleSwitch() }, 3)
                        }
                        OptionType.COLOR -> DelayedTask({ displayGuiScreen(ColorPickerScreen(entry)) }, 1)
                        OptionType.SLIDER -> {}
                    }
                }
            }
            else -> {
                val id = button.id - 1000
                for (entry in allEntries) {
                    if (entry.id != id) continue
                    entry.toggleFavorite()
                    rebuildFavorites()
                }
            }
        }
    }

    private fun selectCategory(button: LegacyButton) {
        var found = false
        for (category in categories) {
            if (button.id != category.index) continue
            selectedCategory = category
            listPanel = newListPanel(selectedCategory)
            button.enabled = false
            found = true
        }
        if (!found) return
        if (searchField.text != "") searchField.setText("")
        for (category in categories) {
            if (category == selectedCategory) continue
            for (other in buttonList) if (other.id == category.index) other.enabled = true
        }
        allEntries.forEach { it.setVisible(false) }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        val field = searchField
        // the box is drawn at GUI scale 2, so test the click there
        val vx = (mouseX / scale).toInt()
        val vy = (mouseY / scale).toInt()
        val inside = !field.focused && vx >= field.xPosition && vy >= field.yPosition &&
            vx < field.xPosition + field.width && vy < field.yPosition + field.height
        field.setFocused(inside)
        var i = 0
        while (i < buttonList.size) {
            val button = buttonList[i]
            if (button.mousePressed(mouseX, mouseY)) {
                selectedButton = button
                button.playPressSound()
                actionPerformed(button)
            }
            i++
        }
    }

    override fun mouseWheel(mouseX: Int, mouseY: Int, dWheel: Int) {
        listPanel?.mouseWheel(dWheel)
    }

    override fun updateScreen() {}

    private fun addToCategory(category: SettingsCategory, entries: List<SettingEntry>) {
        val seen = HashSet<String>()
        for (entry in entries) {
            val key = entry.option.category + " - " + entry.displayName
            if (seen.add(key)) {
                val subcategory = SettingsSubcategory(key)
                category.subcategories.add(subcategory)
                subcategory.entries.add(entry)
            } else {
                for (subcategory in category.subcategories) {
                    if (subcategory.name == key) subcategory.entries.add(entry)
                }
            }
            entry.setVisible(false)
        }
    }

    private fun rebuildFavorites() {
        val favorites = favoritesCategory ?: return
        favorites.subcategories.clear()
        favoriteEntries = ArrayList()
        for (entry in allEntries) {
            if (entry.isFavoriteKeySaved()) {
                entry.setVisible(true)
                entry.favorite = true
                favoriteEntries.add(entry)
            } else {
                entry.favorite = false
                entry.setVisible(false)
            }
        }
        addToCategory(favorites, favoriteEntries)
        favorites.assignIndex()
    }

    private fun refreshEntries() {
        for (category in categories) {
            for (subcategory in category.subcategories) {
                for (entry in subcategory.entries) {
                    try {
                        entry.reloadValue()
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
    }

    private fun addOption(option: ConfigOption, field: Field) {
        var category = SettingsCategory(option.category)
        var subcategory = SettingsSubcategory(option.subcategory)
        if (!categories.contains(category)) {
            categories.add(category)
            category.subcategories.add(subcategory)
        } else {
            category = categories[categories.indexOf(category)]
            if (!category.subcategories.contains(subcategory)) {
                category.subcategories.add(subcategory)
            } else {
                subcategory = category.subcategories[category.subcategories.indexOf(subcategory)]
            }
        }
        try {
            val entry = SettingEntry(option, field)
            newEntries.add(entry)
            subcategory.entries.add(entry)
        } catch (_: Exception) {
        }
    }

    companion object {
        /** The GUI scale when the screen was last laid out (1.8.9's static `ScaledResolution`). */
        var scaleFactor = 2

        /** The transform from GUI coordinates to the screen's GUI-scale-2 layout. */
        val scale: Float get() = 2.0f / scaleFactor
    }
}
