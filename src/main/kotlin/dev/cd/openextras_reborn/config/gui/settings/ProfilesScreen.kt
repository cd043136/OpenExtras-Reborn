package dev.cd.openextras_reborn.config.gui.settings

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.gui.LegacyButton
import dev.cd.openextras_reborn.common.gui.LegacyGui
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.screens.guieditor.AutoWidthFlatButton
import dev.cd.openextras_reborn.screens.menus.custommenu.OerScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Saved copies of the config ("profiles", `<data dir>/profiles/` files ending in `.cfg`): load, delete, save the
 * current config as a new one, paged. Ported from OpenExtras config.gui.settings.ProfilesScreen.
 */
class ProfilesScreen private constructor() : OerScreen() {
    private val profileFiles = ArrayList<File>()
    private lateinit var previousButton: AutoWidthFlatButton
    private lateinit var saveButton: AutoWidthFlatButton
    private lateinit var nextButton: AutoWidthFlatButton

    override fun initGui() {
        super.initGui()
        val loadWidth = font.width("     Load        -")
        val deleteWidth = font.width("   Delete   ")
        val perPage = (height - 65) / 23
        previousButton = AutoWidthFlatButton(-1, width / 5, height - 30, " Previous ")
        buttonList.add(previousButton)
        previousButton.enabled = page != 0
        saveButton = AutoWidthFlatButton(-2, width * 2 / 5, height - 30, " Save Profile ")
        buttonList.add(saveButton)
        nextButton = AutoWidthFlatButton(-3, 4 * width / 5, height - 30, " Next ")
        buttonList.add(nextButton)
        lastPage = profileFiles.size / perPage
        nextButton.enabled = page != lastPage
        val first = perPage * page
        var i = first
        while (i < perPage * (page + 1) && i < profileFiles.size) {
            val row = i - first
            buttonList.add(ProfileButton(i, width / 2, 30 + row * 23, profileFiles[i]))
            buttonList.add(AutoWidthFlatButton(100 + i, width / 2 + loadWidth + deleteWidth / 2 + 5, 30 + row * 23, "   Delete   "))
            i++
        }
    }

    override fun drawBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {}

    override fun actionPerformed(button: LegacyButton) {
        when {
            button is ProfileButton -> {
                ConfigManager.loadFromFile(button.file.toPath())
                ChatUtils.sendInfo("Loaded " + button.file.name + " profile.")
                displayGuiScreen(null)
            }
            button.id >= 100 -> {
                val index = button.id - 100
                if (index < profileFiles.size) {
                    if (profileFiles[index].delete()) refreshProfiles()
                    initGui()
                }
            }
            button === previousButton -> {
                page--
                if (page <= 0) {
                    page = 0
                    previousButton.enabled = false
                }
                initGui()
            }
            button === saveButton -> {
                val names = arrayListOf("OpenExtras Reborn (" + profileFiles.size + ")")
                displayGuiScreen(CreateProfileScreen(this, names, "Create Config Name", names[0]))
            }
            button === nextButton -> {
                if (page++ >= lastPage) {
                    page = lastPage
                    nextButton.enabled = false
                }
                initGui()
            }
        }
    }

    private fun createProfile(name: String) {
        val file = profilesDir.resolve("$name.cfg")
        try {
            Files.copy(ConfigManager.configFile, file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            ChatUtils.sendError("Unable to create new profile. Aborting.")
        }
    }

    private fun refreshProfiles() {
        val dir = profilesDir
        if (!dir.exists()) return
        profileFiles.clear()
        profileFiles.addAll(dir.listFiles { _, name -> name.endsWith(".cfg") }!!)
    }

    /** One profile's Load button, with its name in front. Ported from OpenExtras config.gui.settings.ProfileButton. */
    private class ProfileButton(id: Int, x: Int, y: Int, val file: File) :
        AutoWidthFlatButton(id, x, y, LegacyGui.font.width("     Load     "), 20, "Load") {
        private val label = file.name.replace(".cfg", "") + ":  "

        override fun drawButton(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
            super.drawButton(g, mouseX, mouseY)
            if (!visible) return
            LegacyGui.drawString(g, label, xPosition - LegacyGui.font.width(label), yPosition + 5, 3437803)
        }
    }

    /**
     * Asks for the new profile's name; the profile is written when the screen closes, unless
     * Cancel was pressed (Escape saves it too). Ported from OpenExtras config.gui.settings.CreateProfileScreen.
     */
    private class CreateProfileScreen(private val profiles: ProfilesScreen, private val result: MutableList<String>, label: String, text: String) :
        TextEntryScreen(profiles, result, label, text) {

        override fun actionPerformed(button: LegacyButton) {
            if (button.id == 100) result.clear()
            super.actionPerformed(button)
        }

        override fun onGuiClosed() {
            if (result.isEmpty()) return
            profiles.createProfile(result[0])
            profiles.refreshProfiles()
        }
    }

    companion object {
        private var page = 0
        private var lastPage = 1
        private val profilesDir: File get() = OpenExtrasReborn.dataDir.resolve("profiles").toFile()

        private val INSTANCE = ProfilesScreen()

        val instance: ProfilesScreen
            get() {
                INSTANCE.refreshProfiles()
                return INSTANCE
            }
    }
}
