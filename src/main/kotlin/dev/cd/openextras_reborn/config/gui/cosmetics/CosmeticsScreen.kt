package dev.cd.openextras_reborn.config.gui.cosmetics

import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.common.gui.LegacyGui.FONT_HEIGHT
import dev.cd.openextras_reborn.common.gui.LegacyInput
import dev.cd.openextras_reborn.common.gui.LegacyScreen
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.config.gui.settings.SettingsFlatButton
import dev.cd.openextras_reborn.config.gui.settings.SettingsListPanel
import dev.cd.openextras_reborn.config.gui.settings.SettingsSearchField
import dev.cd.openextras_reborn.screens.PatchNotesScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color
import java.util.Locale

/**
 * The cosmetics screen (`/oe cosmetics`): the Colored Names and Particle Cloaks tabs, a search box,
 * favourites, New Features (every cosmetic) and the Updater button. Built like the settings screen:
 * laid out at GUI scale 2 and drawn under a `2 / scale` transform.
 *
 * Only what OpenExtras offered without its server is here: the fourteen name colours, none of them
 * owned (owning, choosing and the store all went through the server). Its particle cloaks were
 * Default and Icy, which were never offered, so the Particle Cloaks tab is empty.
 *
 * Ported from OpenExtras config.gui.cosmetics.CosmeticsScreen.
 */
class CosmeticsScreen : LegacyScreen() {
    private val categories = ArrayList<CosmeticCategory>()
    private lateinit var searchField: SettingsSearchField
    private var allEntries = ArrayList<CosmeticEntry>()
    private var favoriteEntries = ArrayList<CosmeticEntry>()
    private lateinit var selectedCategory: CosmeticCategory
    private var favoritesCategory: CosmeticCategory? = null
    private var newFeaturesCategory: CosmeticCategory? = null
    private var listPanel: SettingsListPanel? = null
    var openTime = System.currentTimeMillis()
        private set

    init {
        for ((name, ids) in OFFERED) {
            val category = CosmeticCategory(name)
            if (!categories.contains(category)) categories.add(category)
            for (id in ids) category.entries.add(CosmeticEntry(name, id))
            category.entries.sortBy { it.displayName }
        }
    }

    private val virtualWidth: Int get() = (LegacyGui.displayWidth / 2.0).toInt()
    private val virtualHeight: Int get() = LegacyGui.displayHeight / 2

    private fun newListPanel(category: CosmeticCategory): SettingsListPanel {
        val left = minOf(60, (LegacyGui.displayWidth / 20.0).toInt())
        return SettingsListPanel(
            virtualWidth - left - 30, 45, virtualHeight - 35, left, 15, rowsOf(category), null,
            { OerConfig.cosmeticsScreen.openTime }, { false },
        )
    }

    private fun flatButton(id: Int, x: Int, y: Int, width: Int, text: String) =
        SettingsFlatButton(id, x, y, width, 20, text) { scale }

    override fun initGui() {
        openTime = System.currentTimeMillis()
        allEntries = ArrayList()
        searchField = SettingsSearchField(0, 0, 0)
        searchField.highlighted = true
        searchField.canLoseFocus = true
        searchField.setFocused(false)
        categories.remove(favoritesCategory)
        val favorites = CosmeticCategory("Favorites")
        favoritesCategory = favorites
        categories.remove(newFeaturesCategory)
        val newFeatures = CosmeticCategory("New Features")
        newFeaturesCategory = newFeatures
        favoriteEntries = ArrayList()
        scaleFactor = LegacyGui.scaleFactor
        selectedCategory = categories[0]
        showCategory(selectedCategory)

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
                flatButton(
                    category.index,
                    (virtualWidth / 2 - buttonWidth / 2 + (category.index - size / 2) * (buttonWidth + spacing)).toInt(),
                    20, buttonWidth, category.name,
                ),
            )
            for (entry in category.entries) {
                val buy = CosmeticToggleButton(entry.id, virtualWidth * 3 / 4 - 40 + 28, virtualHeight / 2 - FONT_HEIGHT * 3, 64, 36)
                entry.toggleButton = buy
                if (!allEntries.contains(entry)) allEntries.add(entry)
                buttonList.add(buy)
                val star = CosmeticFavoriteButton(
                    entry.id + 1000, virtualWidth / 6 - 22,
                    (virtualHeight / 2 - FONT_HEIGHT * 2.0).toInt(), 16, 16, entry,
                )
                entry.favoriteButton = star
                buttonList.add(star)
                entry.setVisible(false)
            }
        }

        for (entry in allEntries) {
            entry.setVisible(false)
            entry.favorite = entry.isFavoriteKeySaved()
            if (entry.favorite) favoriteEntries.add(entry)
        }
        addToCategory(favorites, favoriteEntries)
        categories.add(favorites)
        favorites.assignIndex()
        // every cosmetic counts as new, as in OpenExtras
        addToCategory(newFeatures, allEntries)
        categories.add(newFeatures)
        newFeatures.assignIndex()
        buttonList.add(flatButton(favorites.index, 20, virtualHeight - 30, buttonWidth, favorites.name))
        buttonList.add(flatButton(newFeatures.index, (LegacyGui.displayWidth / 2.0 - 20.0 - buttonWidth).toInt(), virtualHeight - 30, buttonWidth, newFeatures.name))
        buttonList.forEach { it.enabled = it.id != selectedCategory.index }
        val updaterWidth = font.width("  Updater  ")
        buttonList.add(flatButton(-201, (LegacyGui.displayWidth / 2.0 - 20.0 - buttonWidth).toInt() - updaterWidth - 5, virtualHeight - 30, updaterWidth, "Updater"))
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
            val category = panelCategory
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

    /** The category the list panel was made for (the panel itself only keeps its size). */
    private lateinit var panelCategory: CosmeticCategory

    private fun drawEntries(g: GuiGraphicsExtractor, panel: SettingsListPanel, category: CosmeticCategory) {
        // no cosmetic is owned, so "Only Show Owned Cosmetics" leaves the list empty (and the
        // buttons as they were: hidden, as every tab change hides them)
        if (OerConfig.onlyShowOwnedCosmetics) return
        val pose = g.pose()
        val listTop = maxOf((0.0884086444 * virtualHeight).toInt(), 45)
        val listBottom = minOf((virtualHeight * 0.9115913555992141).toInt(), virtualHeight - 35)
        val scroll = (listTop * 2 - panel.scrollDistance).toInt()
        var y = (FONT_HEIGHT * 4 / 3.0).toInt()
        for (entry in category.entries) {
            val entryY = y + scroll - FONT_HEIGHT / 2.0
            if (entryY >= listTop - 2 + FONT_HEIGHT * 1.0 && entryY <= listBottom - 17 - FONT_HEIGHT * 2) {
                pose.pushMatrix()
                pose.translate((virtualWidth / 6.0).toFloat(), entryY.toFloat())
                pose.scale(2.0f, 2.0f)
                LegacyGui.drawString(g, entry.displayName, 0, -4, 16109890)
                pose.scale(0.4857142857142857f, 0.4857142857142857f)
                LegacyGui.drawString(g, entry.example, 0, 15, 16579836)
                pose.popMatrix()
                entry.setY(entryY.toInt() - FONT_HEIGHT)
                entry.setVisible(true)
            } else {
                entry.setVisible(false)
            }
            y += FONT_HEIGHT * 16 / 3
        }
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
            showCategory(selectedCategory)
            return
        }
        val search = CosmeticCategory("Search")
        val query = searchField.text.lowercase(Locale.ROOT)
        val matches = ArrayList<CosmeticEntry>()
        for (entry in allEntries) {
            entry.setVisible(false)
            if (entry.displayName.lowercase().contains(query) || entry.example.lowercase().contains(query)) matches.add(entry)
        }
        addToCategory(search, matches)
        showCategory(search)
        for (category in categories) {
            for (button in buttonList) if (button.id == category.index) button.enabled = true
        }
        // stays unhighlighted until the screen is laid out again, as in OpenExtras
        searchField.highlighted = false
    }

    private fun showCategory(category: CosmeticCategory) {
        panelCategory = category
        listPanel = newListPanel(category)
    }

    override fun actionPerformed(button: LegacyButton) {
        when {
            button.id == -201 -> displayGuiScreen(PatchNotesScreen.instance)
            button.id < 100 -> selectCategory(button)
            // Buy: OpenExtras opened its store, which is gone
            button.id < 1000 -> {}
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
            showCategory(selectedCategory)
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
        // the box is drawn at GUI scale 2, but OpenExtras tested the click in screen coordinates
        val inside = !field.focused && mouseX >= field.xPosition && mouseY >= field.yPosition &&
            mouseX < field.xPosition + field.width && mouseY < field.yPosition + field.height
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

    private fun addToCategory(category: CosmeticCategory, entries: List<CosmeticEntry>) {
        for (entry in entries) {
            category.entries.add(entry)
            entry.setVisible(false)
        }
    }

    /** Marks the favourites again and adds them to the Favorites tab, which isn't cleared first:
     *  favourites pile up there until the screen is reopened, as in OpenExtras. */
    private fun rebuildFavorites() {
        val favorites = favoritesCategory ?: return
        favoriteEntries = ArrayList()
        for (entry in allEntries) {
            entry.favorite = entry.isFavoriteKeySaved()
            entry.setVisible(entry.favorite)
            if (entry.favorite) favoriteEntries.add(entry)
        }
        addToCategory(favorites, favoriteEntries)
        favorites.assignIndex()
    }

    companion object {
        const val COLORED_NAMES = "Colored Names"
        private const val PARTICLE_CLOAKS = "Particle Cloaks"

        /** The cosmetics offered in each tab, by id (OpenExtras's built-in list). */
        private val OFFERED = linkedMapOf(
            COLORED_NAMES to listOf("0", "1", "2", "3", "5", "6", "7", "8", "9", "a", "b", "d", "e", "f"),
            PARTICLE_CLOAKS to emptyList(),
        )

        /** The GUI scale when the screen was last laid out (1.8.9's static `ScaledResolution`). */
        var scaleFactor = 2

        /** The transform from GUI coordinates to the screen's GUI-scale-2 layout. */
        val scale: Float get() = 2.0f / scaleFactor

        /** An estimate of the list's height in rows, from the number of cosmetics shown. */
        private fun rowsOf(category: CosmeticCategory): Int {
            var rows = 2.15
            if (!OerConfig.onlyShowOwnedCosmetics) rows += category.entries.size * 3.24
            return rows.toInt() + 5
        }
    }
}
