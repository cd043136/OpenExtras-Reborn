package dev.cd.openextras_reborn.config.core

import dev.cd.openextras_reborn.common.data.KeyValueEntry
import dev.cd.openextras_reborn.common.data.Rarity
import dev.cd.openextras_reborn.config.annotation.ConfigOption
import dev.cd.openextras_reborn.config.annotation.CustomEntryList
import dev.cd.openextras_reborn.config.annotation.CustomList
import dev.cd.openextras_reborn.config.annotation.EntrySeparator
import dev.cd.openextras_reborn.config.annotation.IntensiveFeature
import dev.cd.openextras_reborn.config.annotation.NewFeature
import dev.cd.openextras_reborn.config.annotation.OptionType
import dev.cd.openextras_reborn.config.annotation.PersistentValue
import dev.cd.openextras_reborn.config.annotation.RequiresApiKey
import dev.cd.openextras_reborn.config.annotation.UseAtOwnRisk
import dev.cd.openextras_reborn.config.gui.cosmetics.CosmeticsScreen
import dev.cd.openextras_reborn.config.gui.settings.SettingsScreen

/**
 * Every OpenExtras Reborn setting, with its default. The settings screen and the config file read
 * the fields by reflection through their annotations, in declaration order, as OpenExtras did, so
 * the fields stay static (`@JvmField` on an object) and keep OpenExtras's names and order.
 *
 * Ported from OpenExtras config.core.SbeConfig.
 */
@Suppress("unused")
object OerConfig {
    /** The settings screen, made once the client has started (see [ConfigManager.openSettingsScreen]). */
    lateinit var settingsScreen: SettingsScreen

    /** The cosmetics screen, made with the settings screen. */
    lateinit var cosmeticsScreen: CosmeticsScreen

    // TODO(port): MiningFeatures.precursorParts once skyblock.skills.mining is ported.
    private val PRECURSOR_PARTS = listOf(
        "Electron Transmitter", "FTX 3070", "Robotron Reflector", "Superlite Motor", "Control Switch", "Synthetic Heart",
    )

    @JvmField val disabledFeatures: MutableSet<String> = hashSetOf(
        "Show Optimal Hires",
        "Show Time to Upgrade",
        "Rabbit Catch Warning",
        "Hoppity's Hunt Solver",
        "Rabbit Barn Warning",
        "Lock Slayer Tier",
        "Lock Slayer Quests",
        "Lock Slayer Type",
        "Chocolate Display",
    )
    @JvmField var lastChocolateFactoryUpdate: Long = -1L
    @PersistentValue("favoriteCosmetics")
    @JvmField var favoriteCosmetics: MutableList<String> = ArrayList()
    @CustomList("favorites")
    @JvmField var favorites: MutableList<String> = ArrayList()
    @PersistentValue("miningPass")
    @JvmField var miningPass: Long = -1L
    @PersistentValue("activeSlayer")
    @JvmField var activeSlayer: Boolean = false
    @PersistentValue("devMode")
    @JvmField var devMode: Boolean = false
    @PersistentValue("alternate")
    @JvmField var alternate: Boolean = false
    @PersistentValue("selectedArrow")
    @JvmField var selectedArrow: String = "§fNone"
    @PersistentValue("autoDungeonSplitFloor")
    @JvmField var autoDungeonSplitFloor: Int = -1
    @PersistentValue("scoreAnnouncement")
    @JvmField var scoreAnnouncement: String = "{score} Score Reached!"
    @PersistentValue("lastMatriarch")
    @JvmField var lastMatriarch: Long = -1L
    @PersistentValue("rabbitCurrent")
    @JvmField var rabbitCurrent: Int = 0
    @PersistentValue("rabbitMax")
    @JvmField var rabbitMax: Int = 0
    @PersistentValue("hubWarps")
    @JvmField var hubWarps: Int = 0
    @CustomList("commands")
    @CustomEntryList
    @JvmField var commands: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("rp", "reparty"),
        KeyValueEntry("catacombs", "cata"),
        KeyValueEntry("pt", "party transfer"),
        KeyValueEntry("sc", "oechat"),
    )
    @CustomList("enchants")
    @EntrySeparator(
        keyValueSeparator = "=",
        escapeChar = "\\"
    )
    @CustomEntryList
    @JvmField var enchants: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("\\D+ (VI|6)", "&6"),
        KeyValueEntry("\\D+ (VII|7)", "&c"),
    )
    @CustomList("visualWords")
    @CustomEntryList
    @JvmField var visualWords: MutableList<KeyValueEntry> = mutableListOf(KeyValueEntry("Smarty Pants", "Big PP"))
    @CustomList("echestPage")
    @CustomEntryList
    @JvmField var echestPage: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("1", "&bExample"),
        KeyValueEntry("2", "&cExample"),
    )
    @CustomList("backpackNames")
    @CustomEntryList
    @JvmField var backpackNames: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("1", "&bBackpack One"),
        KeyValueEntry("2", "&cExample Name"),
    )
    @CustomList("customArmor")
    @CustomEntryList
    @JvmField var customArmor: MutableList<KeyValueEntry> = mutableListOf<KeyValueEntry>()
    @CustomList("customUuidSkull")
    @CustomEntryList
    @JvmField var customUuidSkull: MutableList<KeyValueEntry> = mutableListOf<KeyValueEntry>()
    @CustomList("customGenericSkull")
    @CustomEntryList
    @JvmField var customGenericSkull: MutableList<KeyValueEntry> = mutableListOf<KeyValueEntry>()
    @CustomList("customPetSkull")
    @CustomEntryList
    @JvmField var customPetSkull: MutableList<KeyValueEntry> = mutableListOf<KeyValueEntry>()
    @CustomList("petOrder")
    @CustomEntryList
    @JvmField var petOrder: MutableList<KeyValueEntry> = mutableListOf(KeyValueEntry(1, 3))
    @CustomList("customChatNotifications")
    @EntrySeparator(
        keyValueSeparator = "=",
        escapeChar = "\\"
    )
    @CustomEntryList
    @JvmField var customChatNotifications: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("s:You uncovered a treasure chest!", "&aTreasure Chest!", false),
        KeyValueEntry("s:A Vanquisher is spawning nearby!", "Vanquisher!", false),
    )
    @CustomList("museumItems")
    @JvmField var museumItems: MutableSet<String> = HashSet()
    @CustomList("customChatFilters")
    @EntrySeparator(
        keyValueSeparator = "=",
        escapeChar = "\\"
    )
    @CustomEntryList
    @JvmField var customChatFilters: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("Ability Cooldown", "s:This ability is on cooldown for", false),
        KeyValueEntry("Kill Combo", "r:\\+\\d+ Kill Combo", false),
        KeyValueEntry("Damage Dealt", "Your &enem&for&damage.", false),
        KeyValueEntry("Not enough mana", "NOT ENOUGH MANA", false),
        KeyValueEntry("Auto-Recomb Messages", "s:Your Auto-Recomb", false),
        KeyValueEntry("Healing Messages", "healed you for&health!", false),
        KeyValueEntry("Stash Messages", "You have&stashed away!!", false),
    )
    @CustomList("blockedAbilities")
    @JvmField var blockedAbilities: MutableList<String> = mutableListOf("ASPECT_OF_THE_DRAGON")
    @CustomList("partyFinderItems")
    @JvmField var partyFinderItems: MutableList<String> = mutableListOf(
        "TERMINATOR",
        "HYPERION",
        "VALKYRIE",
        "SCYLLA",
        "ASTRAEA",
        "BONE_BOOMERANG",
        "NECRON_BLADE",
    )
    @CustomList("autoRejoinList")
    @JvmField var autoRejoinList: MutableList<String> = ArrayList()
    @CustomList("petOrder")
    @JvmField var petOrderList: MutableList<String> = ArrayList()
    @CustomList("favoritePetsList")
    @JvmField var favoritePetsList: MutableList<String> = ArrayList()
    @CustomList("bestiaryFamilies")
    @JvmField var bestiaryFamilies: MutableList<String> = ArrayList()
    @CustomList("customPetColors")
    @CustomEntryList
    @JvmField var customPetColors: MutableList<KeyValueEntry> = ArrayList()
    @CustomList("customSplitMessages")
    @CustomEntryList
    @JvmField var customSplitMessages: MutableList<KeyValueEntry> = mutableListOf(
        KeyValueEntry("&2Blood Open", "The BLOOD DOOR has been opened!"),
        KeyValueEntry("&bBlood Clear", "You have proven yourself. You may pass."),
        KeyValueEntry("&dBoss Entry", "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"),
        KeyValueEntry("&5Maxor Kill", "[BOSS] Storm: Pathetic Maxor, just like expected."),
        KeyValueEntry("&3Storm Kill", "[BOSS] Goldor: Who dares trespass into my domain?"),
        KeyValueEntry("&6Terminals", "The Core entrance is opening!"),
        KeyValueEntry("&6Goldor Kill", "[BOSS] Necron: You went further than any human before, congratulations."),
        KeyValueEntry("&cNecron Kill", "[BOSS] Necron: All this, for nothing..."),
        KeyValueEntry("&4Cleared", "EXTRA STATS"),
    )
    @CustomList("backpackSlots")
    @CustomEntryList
    @JvmField var backpackSlots: MutableList<KeyValueEntry> = ArrayList()
    @CustomList("backpackCache")
    @CustomEntryList
    @JvmField var backpackCache: MutableList<KeyValueEntry> = ArrayList()
    @JvmField var spiderDenWaypoints: MutableList<KeyValueEntry> = ArrayList()
    @CustomList("hollowWaypoints")
    @CustomEntryList
    @JvmField var hollowWaypoints: MutableList<KeyValueEntry> = ArrayList()
    @CustomList("bingoGoals")
    @JvmField var bingoGoals: MutableList<String> = ArrayList()
    @CustomList("communityBingoGoals")
    @JvmField var communityBingoGoals: MutableList<String> = ArrayList()
    @CustomList("precursorComponents")
    @JvmField var precursorComponents: MutableList<String> = ArrayList(PRECURSOR_PARTS)
    @CustomList("favoritedPets")
    @JvmField var favoritedPets: MutableList<String> = ArrayList()
    @NewFeature
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "§bEdit Gui",
        category = "General",
        subcategory = "-----",
        description = "Allows for editing gui locations, and text display types.",
        buttonText = "Edit"
    )
    @JvmField var editGuiButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Make all Elements Default",
        description = "Reverts all text rendered in gui elements back to default font.",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var makeAllElementsDefaultButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Make all Elements Shadowed",
        description = "Changes all elements to be shadowed, regardless of if they have already been edited",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var makeAllElementsShadowedButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Gui Display",
        description = "Turn on or off all Gui Display Elements.",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var guiDisplay: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Only in Skyblock",
        description = "Hides Gui Elements Outside of SkyBlock",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var showOnlyInSkyblock: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Menu Theme",
        description = "Edits custom menu theme.",
        category = "General",
        subcategory = "-----",
        max = 3,
        sliderNames = ["Generic", "Modern", "Purple", "Space"]
    )
    @JvmField var editMenuTheme: Int = 1
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Error Message",
        description = "Adds error messages to chat to inform the user of possible issues",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var showErrorMessage: Boolean = true
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Developer Key",
        description = "Routes requests through Hypixel's API, which may be faster and have higher rate limit.",
        category = "General",
        subcategory = "-----"
    )
    @JvmField var useDeveloperKey: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Custom Color Names",
        description = "Shows Custom Color Names",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var customColorNames: Boolean = true
    @JvmField var showAllCustomColors: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Own Custom Color",
        description = "Shows Own Custom Color even if showing custom colors option is toggled off",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var showOwnCustomColor: Boolean = true
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Particle Cosmetics",
        description = "Shows custom particle trails",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var showParticleCosmetics: Boolean = true
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Particles in First Person",
        description = "Shows custom particle trails while in first person",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var showParticlesInFirstPerson: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Only Show Owned Cosmetics",
        description = "Only show owned cosmetics in the Cosmetics Menu",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var onlyShowOwnedCosmetics: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Techno Tribute",
        description = "Displays crowns and wings on pigs",
        category = "General",
        subcategory = "Cosmetics"
    )
    @JvmField var technoTribute: Boolean = true
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Customize Custom Commands",
        description = "Allows for the customization of custom (shorter) commands",
        category = "General",
        subcategory = "Commands",
        buttonText = "Edit"
    )
    @JvmField var customizeCustomCommandsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Networth in Player Cmd",
        description = "Shows total networth in /player. Will result in command taking longer",
        category = "General",
        subcategory = "Commands"
    )
    @JvmField var showNetworthInPlayerCmd: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Revert Health and Defense",
        description = "Reverts health and defense displays. Probably allows other mods to work again.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var revertHealthAndDefense: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Revert Master Stars",
        description = "Revert's master stars displayed in item names.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var revertMasterStars: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Blaze Slayer Mobs",
        description = "Colors blaze/skeleton/pigmen based on weapon type",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var colorBlazeSlayerMobs: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Blaze Pillar Warning",
        description = "Displays a warning when a pillar is spawning (may trigger too often)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var blazePillarWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Attunement Display",
        description = "Displays if current swords match the current (and next) attunement needed.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var showAttunementDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Kuudra Shop Background",
        description = "Colors Kuudra shop background different colors based on cost",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var colorKuudraShopBackground: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Kuudra Health",
        description = "Displays Kuudra Health on screen",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayKuudraHealth: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Supply Waypoints",
        description = "Display waypoints for kuudra supplies and fuel crates",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displaySupplyWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dropship Warning",
        description = "Display a warning for Kuudra dropships",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var dropshipWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "First Dropship Only",
        description = "If §aDropship Warning§f enabled, shows for only first Kuudra dropship",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var firstDropshipOnly: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Dropship Warning Radius",
        description = "Minimum radius before triggering §aDropship Warning",
        category = "General",
        subcategory = "WIP",
        max = 10,
        min = 1
    )
    @JvmField var dropshipWarningRadius: Int = 7
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Miniboss Timer",
        description = "Displays timers for respawn times for different minibosses",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayMinibossTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Miniboss List",
        description = "Displays most recent minibosses killed",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayMinibossList: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Crimson Miniboss Warning",
        description = "Display warning if four bosses in a row are the same",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var crimsonMinibossWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Ashfang Timer",
        description = "Displays timers between phases for Ashfang",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayAshfangTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Gravity Wells",
        description = "Draws a waypoint at spawned gravity orb locations",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayGravityWells: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Ashfang Durations",
        description = "Renders a timer for gravity wells and burning souls",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayAshfangDurations: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Ashfang Blazes",
        description = "Colors different Ashfang blazes based on type",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var colorAshfangBlazes: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dojo Helper",
        description = "(Currently) displays timer for Archery task.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var dojoHelper: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Matriarch Reminder",
        description = "Reminds the player if they have not yet done their daily matriarch quest (WIP)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var matriarchReminder: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Trophy Fishing Tracker",
        description = "Displays a tracker for trophy fish caught.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var trophyFishingTracker: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Trophy Fishing Count",
        description = "If §aTrophy Fishing Tracker§f enabled, displays count instead of completion",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var trophyFishingCount: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Copy Rare Fishes",
        description = "Copies rare trophy fish messages to clipboard. Option dictates minimum rarity",
        category = "General",
        subcategory = "Notifications",
        max = 5,
        sliderNames = ["None", "New", "Bronze", "Silver", "Gold", "Diamond"]
    )
    @JvmField var copyRareFishes: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Change Lava Texture",
        description = "Changes lava textures to water textures (less bright)\nMay require refreshing chunks to work (F3 + A)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var changeLavaTexture: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Change Lava in Crimson",
        description = "If §aChange Lava Texture§f enabled, only change lava in Crimson Isle\nMay require refreshing chunks to work (F3 + A)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var changeLavaInCrimson: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Fix Lava Bobbers",
        description = "Prevents bobbers from sinking client-side in lava",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var fixLavaBobbers: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Slugfish Timer",
        description = "Draws a timer over a fishing rod, showing how long it has been",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var showSlugfishTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Geyser Box",
        description = "Removes geyser particles and adds a box instead.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var showGeyserBox: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Geyser Outline Color",
        description = "Change color of box drawn for geyser box (if enabled)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var geyserOutlineColor: Int = -838926336
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Golden Fish Timer",
        description = "Displays a time until next golden fish (Very WIP)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var showGoldenFishTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Golden Fish Notification",
        description = "Displays a notification when rod should be cast, or fish spawned.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var goldenFishNotification: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Thunder Charges",
        description = "Draws a more visible box around Thunder fishing charges",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var showThunderCharges: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Thunder Charge Outline Color",
        description = "Change color of box drawn around thunder charge (if enabled)",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var thunderChargeOutlineColor: Int = -838926336
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Thunder Bottles",
        description = "Displays different thunder bottles on screen. Apparently this is useful.",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var displayThunderBottles: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Draw Hex Background",
        description = "Renders color behind upgrades in the Hex",
        category = "General",
        subcategory = "WIP"
    )
    @JvmField var drawHexBackground: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Start Session",
        description = "Starts session tracking for specific loot counters (/counter)",
        category = "Trackers",
        subcategory = "General",
        buttonText = "Start"
    )
    @JvmField var startSessionButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Stop Session",
        description = "Stop session tracking",
        category = "Trackers",
        subcategory = "General",
        buttonText = "Stop"
    )
    @JvmField var stopSessionButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Slayer Counter",
        description = "Turns on or off the Slayer Loot Counter",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var showSlayerCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Slayer Counter",
        description = "Edits which slayer counter is displayed",
        category = "Trackers",
        subcategory = "Slayer",
        max = 5,
        sliderNames = ["Revenant", "Tarantula", "Sven", "Enderman", "Blaze", "Vampire"]
    )
    @JvmField var editSlayerCounter: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Select Slayer",
        description = "Auto displays proper Slayer Counter, depending on Location",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var autoSelectSlayer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Reset Counter on Restart",
        description = "Resets Slayer Loot Counter on Restart",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var resetCounterOnRestart: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Miniboss Spawn",
        description = "Sends message when *any* miniboss spawns nearby",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var showMinibossSpawn: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Lock Slayer Quests",
        description = "Prevents activation of incorrect quests. Defaults to active slayer tracker\nThis is a Use At Your Own Risk feature, as it is cancelling clicks.",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var lockSlayerQuests: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Lock Slayer Type",
        description = "Chooses which type is allowed to be selected\nThis is a Use At Your Own Risk feature, as it is cancelling clicks.",
        category = "Trackers",
        subcategory = "Slayer",
        max = 4,
        sliderNames = ["Default", "Rev", "Tar", "Sven", "Enderman"]
    )
    @JvmField var lockSlayerType: Int = 0
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Lock Slayer Tier",
        description = "Chooses which tier is allowed to be selected\nThis is a Use At Your Own Risk feature, as it is cancelling clicks.",
        category = "Trackers",
        subcategory = "Slayer",
        max = 5,
        min = 1
    )
    @JvmField var lockSlayerTier: Int = 4
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Maddox Dial",
        description = "Allows you to click anywhere in chat to open Maddox",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var maddoxDial: Boolean = false
    @JvmField var maddoxCallTracking: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Inactive Quest Warning",
        description = "Show Warning when no Active Slayer Quest.",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var inactiveQuestWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Boss Soon Warning",
        description = "Show Warning when close to Spawning Boss.",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var bossSoonWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Boss Spawn Warning",
        description = "Show Warning when Boss has spawned.",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var bossSpawnWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Boss Slain Time",
        description = "Displays the approximate kill time needed.",
        category = "Trackers",
        subcategory = "Slayer"
    )
    @JvmField var showBossSlainTime: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Fishing Counter",
        description = "Turns on or off the Fishing Loot Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var showFishingCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show General Counter",
        description = "Shows general fishing counter, default on if none other are present",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var showGeneralCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Toggle Winter Counter",
        description = "Turns on or off the Winter Fishing Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var toggleWinterCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Toggle Shark Counter",
        description = "Turns on or off the Shark Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var toggleSharkCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Toggle Spooky Counter",
        description = "Turns on or off the Spooky Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var toggleSpookyCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Toggle Mining Fishing Counter",
        description = "Turns on or off the Mining/Lava Fishing Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var toggleMiningFishingCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Toggle Crimson Fishing Counter",
        description = "Turns on or off the Lava (Crimson) Fishing Counter",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var toggleCrimsonFishingCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Select Counter",
        description = "Automatically changes counters depending on location and rod",
        category = "Trackers",
        subcategory = "Fishing"
    )
    @JvmField var autoSelectCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show General Stats",
        description = "Shows Statistics for General Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showGeneralStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Winter Stats",
        description = "Shows Statistics for Winter Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showWinterStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Shark Stats",
        description = "Shows Statistics for Shark Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showSharkStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Spooky Stats",
        description = "Shows Statistics for Spooky Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showSpookyStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Mining Fishing Stats",
        description = "Shows Statistics for Mining Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showMiningFishingStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Crimson Fishing Stats",
        description = "Shows Statistics for Crimson Fishing",
        category = "Trackers",
        subcategory = "Fishing Statistics"
    )
    @JvmField var showCrimsonFishingStats: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Fishing Rods",
        description = "Hides Other Player's Fishing Bobbers",
        category = "Trackers",
        subcategory = "Fishing QOL"
    )
    @JvmField var hideFishingRods: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Expertise Kills",
        description = "Shows Expertise Kills on Rod",
        category = "Trackers",
        subcategory = "Fishing QOL"
    )
    @JvmField var showExpertiseKills: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Dolphin Pet Display",
        description = "Shows players and bonus of players nearby. Requires §aShow Active Pet",
        category = "Trackers",
        subcategory = "Fishing Utilities"
    )
    @JvmField var showDolphinPetDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Spider's Den Rain Timer",
        description = "Shows Rain Timer for Spiders Den",
        category = "Trackers",
        subcategory = "Fishing Utilities"
    )
    @JvmField var spidersDenRainTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Fishing Timer",
        description = "Allows KeyBind to start/stop Fishing Timer",
        category = "Trackers",
        subcategory = "Fishing Utilities"
    )
    @JvmField var fishingTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Fishing Delay",
        description = "Allows Customization for length of Fishing Timer  (in seconds)",
        category = "Trackers",
        subcategory = "Fishing Utilities",
        min = 20,
        max = 360,
        suffix = "seconds"
    )
    @JvmField var fishingDelay: Int = 300
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Restart Fishing Timer",
        description = "Toggles whether timer should automatically restart after 30 seconds",
        category = "Trackers",
        subcategory = "Fishing Utilities"
    )
    @JvmField var autoRestartFishingTimer: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Revert EXP Display",
        description = "Attempts to revert exp to old version (somewhat accurate). Requires Skill API to be enabled.",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var revertExpDisplay: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom Skill Display",
        description = "Shows current level (including those over 50), and exp in display. Requires skill API to be enabled\n§lWILL §roverride other mods",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showCustomSkillDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Skill Trackers",
        description = "Turns on or off the Skill Trackers",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showSkillTrackers: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Multiple",
        description = "Allows for handling of multiple trackers",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showMultiple: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Pause Time",
        description = "Changes how long until trackers auto pause. Change to 0 to never auto pause.",
        category = "Trackers",
        subcategory = "Skills",
        max = 360,
        suffix = "seconds"
    )
    @JvmField var pauseTime: Int = 180
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Time out Time",
        description = "Changes how long until trackers auto end. Change to 0 to never auto end.",
        category = "Trackers",
        subcategory = "Skills",
        max = 360,
        suffix = "seconds"
    )
    @JvmField var timeOutTime: Int = 180
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto-Pause Timer",
        description = "Automatically pauses timers on gui change",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var autoPauseTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Exp Rate",
        description = "Shows Approximate EXP per hour",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showExpRate: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Time Change",
        description = "Shows time counted and time elapsed during session",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showTimeChange: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Actions Needed",
        description = "Shows Actions needed for next level",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showActionsNeeded: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Time Needed",
        description = "Shows time needed to reach next level",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showTimeNeeded: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Total Information",
        description = "Shows time and actions needed to reach level 60. Requires skill api to be enabled",
        category = "Trackers",
        subcategory = "Skills"
    )
    @JvmField var showTotalInformation: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "End Session",
        description = "Ends all active sessions",
        category = "Trackers",
        subcategory = "Skills",
        buttonText = "End"
    )
    @JvmField var endSessionButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Mythos Counter",
        description = "Shows Mythos Counter, based on messages not kills",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showMythosCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Shows Rare Mythos Drops",
        description = "Shows rare drops, including shelmets and chimera",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showsRareMythosDrops: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Announce Mythos Loot",
        description = "Shows rare drops in chat, and plays a chime",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var announceMythosLoot: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Ping Nearby Particles",
        description = "Pings whenever a burrow is nearby.",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var pingNearbyParticles: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Red Footsteps",
        description = "Turns footstep particles to red.",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showRedFootsteps: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Red Gaias",
        description = "Turns Gaias to red when able to be damaged. Not always accurate.",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showRedGaias: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Diana Waypoint",
        description = "[WIP] Uses magic to predict next Diana Waypoint. Works best if clicked at horizontal.",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showDianaWaypoint: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Faster Diana Waypoint",
        description = "If §aShow Diana Waypoint§f on, allows users to get predictions faster (with lower accuracy).",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var fasterDianaWaypoint: Boolean = false
    @NewFeature
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Diana Waypoint Warp",
        description = "Allows users to set a keybind to warp to closets warp for Diana Waypoints. UAYOR\nOpen warp menu to load available warps",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var dianaWaypointWarp: Boolean = false
    @JvmField var allowDianaRefresh: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Waypoints Color",
        description = "Change waypoints color",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var waypointsColor: Int = color(50, 220, 230, 200)
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Refresh Duration",
        description = "Shows timer till next refresh",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var showRefreshDuration: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Golem Counter",
        description = "Turns on or off the Golem Loot Counter",
        category = "Trackers",
        subcategory = "Miscellaneous"
    )
    @JvmField var showGolemCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Dragon Counter",
        description = "Turns on or off the Dragon Loot Counter",
        category = "Trackers",
        subcategory = "Miscellaneous"
    )
    @JvmField var showDragonCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Farming Counter",
        description = "Turns on or off the Farming Counter",
        category = "Trackers",
        subcategory = "Miscellaneous"
    )
    @JvmField var showFarmingCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Ghost Counter",
        description = "Turns on or off the Ghost Counter",
        category = "Trackers",
        subcategory = "Miscellaneous"
    )
    @JvmField var showGhostCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Legion Counter",
        description = "Displays legion buff percent and player count nearby.",
        category = "Trackers",
        subcategory = "Miscellaneous"
    )
    @JvmField var showLegionCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Pet Colors",
        description = "Displays Pet Colors based on Level",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var petColors: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Selected Pet",
        description = "Renders a color for the current selected pet",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var showSelectedPet: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Selected Pet Color",
        description = "If §aShow Selected Pet §fenabled, allows the user to change the color of background",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var selectedPetColor: Int = -16056321
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Active Pet",
        description = "Shows Active Pet Display",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var showActivePet: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Exp-Shared Pets",
        description = "Shows Exp-Shared Pets.",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var showExpSharedPets: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "AutoPet Enabled Colors",
        description = "Colors autopet rules based on whether it is enabled or disabled",
        category = "Pets",
        subcategory = "-----"
    )
    @JvmField var autoPetEnabledColors: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Icon Display",
        description = "Shows Information about Active Pet in icon form rather than text form",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var useIconDisplay: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Add Pet Text Display",
        description = "If §aUse Icon Display§f enabled, Adds Information about Active Pet in text form",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var addPetTextDisplay: Boolean = false
    @IntensiveFeature
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Icon Chroma Percentage",
        description = "If §aUse Icon Display §fenabled, turns the percentage bar to rainbow. This is slightly laggy.",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var iconChromaPercentage: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Change Revolution per Min",
        description = "Changes how fast exp-shared pets move (with icon display)",
        category = "Pets",
        subcategory = "Pet Display",
        max = 20,
        min = -20
    )
    @JvmField var changeRevolutionPerMin: Int = 3
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Pet Exp",
        description = "Displays Pet Exp (only in text form)",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var showPetExp: Boolean = true
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Total Pet Exp",
        description = "Displays Total Pet Exp rather than Exp needed to next level",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var useTotalPetExp: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Percent Needed",
        description = "Displays Percent Needed (only in text form)",
        category = "Pets",
        subcategory = "Pet Display"
    )
    @JvmField var showPercentNeeded: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Allow Favoriting Pets",
        description = "Allows User to Favorite Pets, Applying Glow",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var allowFavoritingPets: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Favorites Color",
        description = "Allows User to choose glow color for favorite pets",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var favoritesColor: Int = color(64, 25, 255)
    @JvmField var highlightFavoritePets: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Pet Names",
        description = "Hide Pet Nametags.",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var hidePetNames: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide AutoPet Messages",
        description = "Hides chat flood from auto pet messages",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var hideAutoPetMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Pet Candies",
        description = "Hides pet candies in lore of pets",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var hidePetCandies: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mute Rat Pet",
        description = "Mutes the sound of rat pet",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var muteRatPet: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Fix Candy Lore",
        description = "Fixes lore not displaying candies on pets that contain it (Golden Dragon Egg)",
        category = "Pets",
        subcategory = "General"
    )
    @JvmField var fixCandyLore: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Custom Pets Menu",
        description = "Allows player to switch to a custom pet menu. Options below\nThese are Use At Your Own Risk features, as they are redirecting clicks.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var customPetsMenu: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Default Pets Menu",
        description = "Changes the menu back to vanilla (ish), while preserving new features",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var defaultPetsMenu: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Square Pet Icons",
        description = "Allows player to use square icons rather than circles.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var squarePetIcons: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Reorganize Pets Menu",
        description = "If §aCustom Pets Menu§f enabled, allows player to reorganize order of pets",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var reorganizePetsMenu: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Pet Favorites Bar",
        description = "If §aCustom Pets Menu§f enabled, allows player to add pets to a favorites bar",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var showPetFavoritesBar: Boolean = false
    @RequiresApiKey
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Only Pet Favorites Bar",
        description = "If §aShow Pet Favorites Bar§f enabled, only displays pets within the favorites bar",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var onlyPetFavoritesBar: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Lore in Menu",
        description = "Shows lore of pets when hovered in §aCustom Pets Menu.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var showLoreInMenu: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Custom Pet Skins",
        description = "Allows the player to modify the displayed pet skin.\nSkins editable only with §aCustom Pets Menu§f, but will be shown without it",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var customPetSkins: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Percentage in Menu",
        description = "Displays percentage behind pets in §aCustom Pets Menu.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var showPercentageInMenu: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Chroma Percentage",
        description = "If §aShow Percentage in Menu§f enabled, turns percentage to rainbow in §aCustom Pets Menu.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var useChromaPercentage: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Percentage Color",
        description = "If §aShow Percentage in Menu§f enabled, turns percentage to set color in §aCustom Pets Menu.\nOverriden by §aUse Chroma Percentage",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var percentageColor: Int = -799241498
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Custom Pet Colors",
        description = "Allows the user to select and choose custom background colors within Menu.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var customPetColorsEnabled: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Pet Rarities",
        description = "Changes colors behind pets in gui with color based on their rarities.",
        category = "Pets",
        subcategory = "Pet Menu §c(UAYOR)"
    )
    @JvmField var renderPetRarities: Boolean = false
    @JvmField var legacyPetSwapMenu: Boolean = false
    @JvmField var legacyPetMenuScan: Boolean = false
    @JvmField var showPetSwapButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Timestamps",
        description = "Add Chat Timestamps to Messages.",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var timestamps: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Announce Rare Drops",
        description = "Announce Certain Rare Drops.",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var announceRareDrops: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Copy Rare Drops",
        description = "Copies rare drop messages to clipboard. Option dictates minimum rarity",
        category = "General",
        subcategory = "Notifications",
        max = 4,
        sliderNames = ["None", "Rare", "Extraordinary", "Pray RNGesus", "RNGesus Incarnate"]
    )
    @JvmField var copyRareDrops: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dark Auction Warning",
        description = "Show Warning when close to Dark Auction.",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var darkAuctionWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Golem Warning",
        description = "Play Warning Sound when Golem Spawns",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var golemWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Jerry Warning",
        description = "Flash alert on screen when a Jerry is found",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var jerryWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Jerry Timer",
        description = "Displays a timer counting down since last Jerry",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var jerryTimer: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Custom Chat Notifications",
        description = "Flash alert on screen when a message in chat matches a filter (contains, regex, starts with)",
        category = "General",
        subcategory = "Notifications",
        buttonText = "Edit"
    )
    @JvmField var customChatNotificationsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Chat Notification Sounds",
        description = "Plays a sound when a match is found (customization in future)",
        category = "General",
        subcategory = "Notifications"
    )
    @JvmField var chatNotificationSounds: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Experimentation Helper",
        description = "Helps with experimentation",
        category = "General",
        subcategory = "Experimentation"
    )
    @JvmField var experimentationHelper: Boolean = false
    @JvmField var blockWrongExperimentClicks: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "First Experimentation Color",
        description = "Allows the user to change the color for the first slot",
        category = "General",
        subcategory = "Experimentation"
    )
    @JvmField var firstExperimentationColor: Int = color(51, 255, 255, 200)
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Second Experimentation Color",
        description = "Allows the user to change the color for the second slot",
        category = "General",
        subcategory = "Experimentation"
    )
    @JvmField var secondExperimentationColor: Int = color(51, 255, 255, 127)
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Third Experimentation Color",
        description = "Allows the user to change the color for the third slot",
        category = "General",
        subcategory = "Experimentation"
    )
    @JvmField var thirdExperimentationColor: Int = color(51, 255, 255, 63)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Milestones",
        description = "Show Milestone Data.",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var showMilestones: Boolean = false
    @JvmField var extraTooltipInfo: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show NPC Sell Price",
        description = "Shows sell prices of items, uses Hypixel's new endpoint",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var showNpcSellPrice: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Auction Data",
        description = "Shows Lowest Bin",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var showAuctionData: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Auction Data Everywhere",
        description = "If §aShow Auction Data§f enabled, displays lore on every item",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var showAuctionDataEverywhere: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Duplicate Items",
        description = "Marks items with duplicate UUIDS in the Auction House",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var showDuplicateItems: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mark Duplicates Everywhere",
        description = "If §aShow Duplicate Items§f enabled, marks items with duplicate UUIDs in every GUI",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var markDuplicatesEverywhere: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Calculate Profits Button",
        description = "Allows the user to view the total value of all items in a chest.\n(Toggleable in bottom left corner)",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var calculateProfits: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Calculate Essence Instead",
        description = "If §aCalculate Profits Button§f enabled, calculates CRIMSON ESSENCE instead.",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var calculateEssenceInstead: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Century Cake Timer",
        description = "Shows timer for century cake",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var centuryCakeTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Century Cake Text",
        description = "Draws text over century cake",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var centuryCakeText: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Larger Heads",
        description = "Displays Larger Heads (Like in 1.9+)",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var largerHeads: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Big Items",
        description = "Big Items.",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var bigItems: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Scale with Rarity",
        description = "Scale Items based on rarity.",
        category = "General",
        subcategory = "Miscellaneous"
    )
    @JvmField var scaleWithRarity: Boolean = true
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Big Item Size",
        description = "Allows Customization for size of Big Items  (%)",
        category = "General",
        subcategory = "Miscellaneous",
        min = 1,
        max = 100,
        suffix = "%"
    )
    @JvmField var bigItemSize: Int = 50
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Item Rarities",
        description = "Draws a box behind items in gui with color based on their rarities.",
        category = "General",
        subcategory = "Rarity Colors"
    )
    @JvmField var renderItemRarities: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Rarities Everywhere",
        description = "If §aRender Item Rarities§f enabled, renders rarity everywhere.",
        category = "General",
        subcategory = "Rarity Colors"
    )
    @JvmField var renderRaritiesEverywhere: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Rarities In Hotbar",
        description = "If §aRender Item Rarities§f enabled, renders rarity in hotbar.",
        category = "General",
        subcategory = "Rarity Colors"
    )
    @JvmField var renderRaritiesInHotbar: Boolean = true
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Rarity Color Alpha",
        description = "Allows Customization of alpha for item rarities  (%)",
        category = "General",
        subcategory = "Rarity Colors",
        max = 100,
        suffix = "%"
    )
    @JvmField var rarityColorAlpha: Int = 50
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Rarity Type",
        description = "Allows Customization of Rarity Design",
        category = "General",
        subcategory = "Rarity Colors",
        max = 5,
        sliderNames = ["Square", "Circle", "Inverse Circle", "Outline", "Shaded", "Filled"]
    )
    @JvmField var rarityType: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Mine Map",
        description = "Shows a still (approximate) map of the mines. Keybind available",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showMineMap: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Notify Events",
        description = "Notifies the player 1 minute before an event starts",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var notifyEvents: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mute Wind Changes",
        description = "Mutes the pings created by the Gone with the Wind event",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var muteWindChanges: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Raffle Time Warning",
        description = "Shows a warning for the last 15 seconds of Raffle event",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var raffleTimeWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Gourmand Time Warning",
        description = "Shows a warning for the last 15 seconds of Mithril Gourmand event",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var gourmandTimeWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Puzzler Solver",
        description = "Solves the puzzler's riddle",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var puzzlerSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Puzzler Timer",
        description = "Shows timer until the puzzler's riddle is refreshed",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var puzzlerTimer: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Mine Waypoints",
        description = "Allows for removing (and adding) custom waypoints",
        category = "General",
        subcategory = "Dwarven Mines",
        buttonText = "Edit"
    )
    @JvmField var editMineWaypointsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Area Waypoints",
        description = "Draws waypoints over different areas. Keybind available",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showAreaWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Target Waypoints",
        description = "Shows only the target waypoint for the current event.",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showTargetWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Notify Ability Cooldown",
        description = "Plays a sound when next mining ability is ready",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var notifyAbilityCooldown: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Fuel Display",
        description = "Shows the amount of fuel left in the drill",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showFuelDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Compact Features",
        description = "Shows counter since last compact proc",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showCompactFeatures: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Forge Timer",
        description = "Shows timer needed for Forge tasks",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showForgeTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Commissions Tracker",
        description = "Displays current commissions details onscreen",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showCommissionsTracker: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Gemstone Locations",
        description = "If §aShow Commisions Tracker§f enabled, draws certain gemstone waypoints in Glacite Tunnels",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showGemstoneLocations: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Format Commissions",
        description = "Attempts to show the values needed for each commission",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var formatCommissions: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Commission Icons",
        description = "Uses icons instead of text to separate details",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var useCommissionIcons: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Mining Tracker",
        description = "Displays simple information relating to mining",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showMiningTracker: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Star Cult Timer",
        description = "Displays when the next star cult meeting is",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showStarCultTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Events Display",
        description = "Displays information about current and next global events",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showEventsDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Titanium Warning",
        description = "Shows a warning if Titanium is detected",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showTitaniumWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Goblin Warning",
        description = "Shows a warning if a golden or diamond goblin has spawned",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showGoblinWarning: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Fossil Solver",
        description = "Shows an aid to predict the most likely fossil spots",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var fossilSolver: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Faster Fossil Solver",
        description = "If §aFossil Solver§f enabled, shows more potential locations.\n§cUse only if Big Brain.",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var fasterFossilSolver: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Avoid Helix",
        description = "If §aFossil Solver §fenabled, avoids selecting helices",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var avoidHelix: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Hide Fossil Tooltips",
        description = "Hides tooltips in Fossil Excavator",
        category = "General",
        subcategory = "Dwarven Mines",
        sliderNames = ["None", "Dirt", "All"],
        max = 2
    )
    @JvmField var hideFossilTooltips: Int = 0
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mineshaft Waypoint",
        description = "Draws a waypoint at entrance to mineshaft",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var mineshaftWaypoint: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Hollows Map",
        description = "Shows a representation of the crystal hollows map",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showHollowsMap: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Enabled / Disabled Perks",
        description = "Highlights perks as enabled or disabled in Heart of the Mountain",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showEnabledDisabledPerks: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Blocks Walked",
        description = "Shows the number of blocks walked on an prehistoric egg (armadillo egg)",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showBlocksWalked: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Gemstone Buffs",
        description = "Shows the gemstones applied on items. Shows outdated gemstones too.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showGemstoneBuffs: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Power Scroll Buffs",
        description = "Displays the power scrolls on items, and their respective buffs",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showPowerScrollBuffs: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Gemstone Chambers",
        description = "Shows the gemstone chambers on Divan's armor",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showGemstoneChambers: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Pickonimbus Durability",
        description = "Shows the durability left on pickonimbus pickaxes",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showPickonimbusDurability: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Crystal Hollow Waypoints",
        description = "Shows and allows the user to set crystal hollow waypoints through §a/crystalwaypoint help",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showCrystalHollowWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Add Mining Waypoints",
        description = "If enabled, automatically adds a waypoint when entering certain areas \n(works best if §aSave Waypoints across Instances§f off)",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var autoAddMiningWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Add Parsed Crystal Hollows Waypoints",
        description = "If enabled, automatically parses and adds waypoints sent by other OE users",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var addParsedCrystalHollowsWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Parse Party Messages",
        description = "If §aAdd Parsed Crystal Hollows Waypoints§f enabled, only automatically parse waypoints sent by party members",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var autoParsePartyMessages: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Parse All Waypoints",
        description = "If enabled, attempts to parse all waypoints sent in chat, allowing the user to customize the name",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var parseAllWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Ignore Waypoint Parse Messages",
        description = "If enabled, completely ignores Hollow Waypoint messages sent by other players.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var ignoreWaypointParseMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Save Waypoints across Instances",
        description = "If enabled, preserves custom Hollow waypoints between different servers",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var saveWaypointsAcrossInstances: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Crystal Hollow Waypoints",
        description = "Allows for removing (and adding) custom waypoints",
        category = "General",
        subcategory = "Crystal Hollows",
        buttonText = "Edit"
    )
    @JvmField var editCrystalHollowWaypointsButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Reset Crystal Hollow Waypoints",
        description = "Allows for resetting crystal waypoints to default",
        category = "General",
        subcategory = "Crystal Hollows",
        buttonText = "Reset"
    )
    @JvmField var resetCrystalHollowWaypointsButton: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Breadcrumbs in Hollows",
        description = "Draws lines over past paths taken. This feature may be quite laggy depending on the next settings.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showBreadcrumbsInHollows: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Footstep Particles",
        description = "Uses footstep particles rather than boxes. Works best if §aShow Red Footsteps§f enabled.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var useFootstepParticles: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Breadcrumb Delay",
        description = "Edits the duration of time between placing breadcrumbs.\nLower values will be more laggy and intensive.\nSet to 0 for placing on every frame.",
        category = "General",
        subcategory = "Crystal Hollows",
        max = 20
    )
    @JvmField var editBreadcrumbDelay: Int = 5
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Breadcrumb Remove Time",
        description = "Edits the duration of time between removing placed breadcrumbs.\nHigher values will be more laggy and intensive.\nSet to 0 to never remove crumbs.",
        category = "General",
        subcategory = "Crystal Hollows",
        max = 50
    )
    @JvmField var editBreadcrumbRemoveTime: Int = 5
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Breadcrumbs Color",
        description = "Changes color of breadcrumbs",
        category = "Trackers",
        subcategory = "Mythos"
    )
    @JvmField var breadcrumbsColor: Int = color(255, 0, 0, 112)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Mining Pass Duration",
        description = "Shows the time left on the crystal hollow mining pass.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showMiningPassDuration: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Automaton Parts",
        description = "Shows the remaining parts needed to obtain the Sapphire Crystal in the Lost Precursor City",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showAutomatonParts: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Treasure Chest Helper",
        description = "Replaces particles with blocks that show where to aim, and shows the needed clicks",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var treasureChestHelper: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Treasure Loot Display",
        description = "Displays a list of recent loot obtained from Treasure / Loot Chests.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var treasureLootDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Treasure Line Limit",
        description = "If §aTreasure Loot Display §fenabled, allows the user to limit number of lines displayed",
        category = "General",
        subcategory = "Crystal Hollows",
        min = 3,
        max = 25
    )
    @JvmField var treasureLineLimit: Int = 8
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Powder Tracker Display",
        description = "Displays an overview of powder gained, and rate of gain.\nSettings affected by §aTime out Time",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var powderTrackerDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Metal Detector Locator",
        description = "§e§lAttempts §r§fto find the location of treasures in §aMines of Divan\nUses this location to create a more updated distance display\nFor better accuracy, stand still before holding the metal detector. Shift + RightClick to reset.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var metalDetectorLocator: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Assume Only Gold",
        description = "If §aMetal Detector Locator§f enabled, assumes only gold blocks\ncan be the location for the chest. If an entire mine is mined out,\ndisable this setting.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var assumeOnlyGold: Boolean = true
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Metal Detector Waypoint",
        description = "If §aMetal Detector Locator §fenabled, will render a waypoint at the predicted location\nThis feature is §cUSE AT YOUR OWN RISK§f, as triangulation is used to determine the location,\nbut is not directly known to the player.",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var showMetalDetectorWaypoint: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Renew Mining Pass",
        description = "If enabled, automatically rebuys mining pass\nThis feature is §cUSE AT YOUR OWN RISK§f, as it is a chat macro",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var autoRenewMiningPass: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Worm Notifier",
        description = "Displays a notifier when a worm is spawned. ",
        category = "General",
        subcategory = "Crystal Hollows"
    )
    @JvmField var wormNotifier: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Sky Mall Warning",
        description = "Alerts the player when the sky mall perk has likely changed",
        category = "General",
        subcategory = "Dwarven Mines"
    )
    @JvmField var showSkyMallWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Spider Den Waypoints",
        description = "Shows waypoints for relics and other important locations",
        category = "General",
        subcategory = "Spider's Den"
    )
    @JvmField var showSpiderDenWaypoints: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Den Waypoints",
        description = "Allows for removing (and adding) custom waypoints",
        category = "General",
        subcategory = "Spider's Den",
        buttonText = "Edit"
    )
    @JvmField var editDenWaypointsButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Reset Den Waypoints",
        description = "Allows for resetting den waypoints",
        category = "General",
        subcategory = "Spider's Den",
        buttonText = "Reset"
    )
    @JvmField var resetDenWaypointsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Arachne HP",
        description = "Shows HP of the Arachne boss",
        category = "General",
        subcategory = "Spider's Den"
    )
    @JvmField var showArachneHp: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Arachne Counter",
        description = "Shows counter for arachne",
        category = "General",
        subcategory = "Spider's Den"
    )
    @JvmField var showArachneCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Treasure Hunter Solver",
        description = "Shows waypoint for treasure hunter solution",
        category = "General",
        subcategory = "Farming Island"
    )
    @JvmField var treasureHunterSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Glowing Mushrooms",
        description = "Highlights glowing mushrooms.",
        category = "General",
        subcategory = "Farming Island"
    )
    @JvmField var highlightGlowingMushrooms: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Mushroom Outline Color",
        description = "Change color of box drawn around mushroom (if enabled)",
        category = "General",
        subcategory = "Farming Island"
    )
    @JvmField var mushroomOutlineColor: Int = 2113863680
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Visitor List",
        description = "Displays list of visitors on screen",
        category = "General",
        subcategory = "The Garden"
    )
    @JvmField var visitorList: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Visitor Warning",
        description = "Displays a warning when maximum visitors are reached.",
        category = "General",
        subcategory = "The Garden"
    )
    @JvmField var visitorWarning: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Composter Warning",
        description = "Displays a warning when composter is empty.",
        category = "General",
        subcategory = "The Garden"
    )
    @JvmField var composterWarning: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Sprayonator Timer",
        description = "Displays a timer since last sprayonator use",
        category = "General",
        subcategory = "The Garden"
    )
    @JvmField var sprayonatorTimer: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Infected Plots",
        description = "Highlights plots infected with pests within 'Configure Plots'",
        category = "General",
        subcategory = "The Garden"
    )
    @JvmField var highlightInfectedPlots: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Dungeon Counter",
        description = "Turns on or off the Dungeon Floor Loot",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showDungeonCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Dungeon Floor",
        description = "Shows the Loot Counter for a Certain Floor\nSet to 0 for auto loot",
        category = "Dungeon",
        subcategory = "General",
        sliderNames = ["Auto", "Floor 1", "Floor 2", "Floor 3", "Floor 4", "Floor 5", "Floor 6", "Floor 7", "Master Mode"],
        max = 8
    )
    @JvmField var editDungeonFloor: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Dungeon Profit",
        description = "Turns on or off the Dungeon Profit Checker",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showDungeonProfit: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Include Essence Profit",
        description = "Includes Essence in Dungeon Profit",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var includeEssenceProfit: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dungeon Profit Display",
        description = "Displays the Dungeon Profit Onscreen",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var dungeonProfitDisplay: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Master Souls",
        description = "Displays a soul is a master soul in lore",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var displayMasterSouls: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Cata EXP Tracker",
        description = "Displays a tracker regarding exp and runs completed. (Per session only).\nFollows §aTIME OUT TIME §ffor trackers in Skills > Trackers.",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var cataExpTracker: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Frag Counter",
        description = "Turns on or off the Frag Run Counter",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showFragCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Door Opener",
        description = "Shows the most recent door opener when spirit leap menu is open",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showDoorOpener: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Dungeon Map",
        description = "Turns on or off the Dungeon Map",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showDungeonMap: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Chroma Map",
        description = "Turns on or off the Chroma Setting of the Map",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var useChromaMap: Boolean = false
    @JvmField var dungeonPlayerTracking: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Run Overview",
        description = "Turns on or off Run Overview",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var showRunOverview: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Wither Doors",
        description = "Displays number of wither doors opened",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var showWitherDoors: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Score Approximation",
        description = "Turns on or off Dungeon Score Approximation",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var showScoreApproximation: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Turn Portal Green 300 Score",
        description = "If §aShow Score Approximation§f enabled, turns the portal green when 300 score reached.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var turnPortalGreen300Score: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Change Portal Color",
        description = "If §aShow Score Approximation §fenabled, turns the portal a set color when 270 score reached.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var changePortalColor: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Portal Color Selection",
        description = "Changes the color of the portal when 270 score is reached.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var portalColorSelection: Int = color(255, 255, 0, 80)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Blood Camp Helper",
        description = "Displays a box at where the predicted blood mob ends.\nWork in progress, may be off with lag.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var bloodCampHelper: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Blood Outline Color",
        description = "Change color of box drawn around blood mob",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var bloodOutlineColor: Int = color(255, 0, 0, 112)
    @NewFeature
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Score Approximation Display",
        description = "If §aShow Score Approximation §fenabled, changes the info displayed",
        category = "Dungeon",
        subcategory = "Display",
        sliderNames = ["Default Text", "Compact Text", "Secret + Score", "Only Score"],
        max = 3
    )
    @JvmField var scoreApproximationDisplay: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Mimic Status",
        description = "Shows a (+2?) if Mimic is not killed",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var displayMimicStatus: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Assume Paul Bonus",
        description = "Hardcoded value to add 10 score to bonus. This will be changed in the future.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var assumePaulBonus: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "300 Score Notification",
        description = "If §aShow Score Approximation §fenabled, displays a notification when 300 score is reached.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var score300Notification: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "270 Score Notification",
        description = "If §aShow Score Approximation §fenabled, displays a notification when 270 score is reached.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var score270Notification: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Send 300 Score Message",
        description = "If §a300 Score Notification §fenabled, sends a message when 300 score is reached.\nThis is a Use at your own risk feature, as it is technically a (chat) macro\nThis message can be edited within the config file, under \"scoreAnnouncement\"",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var send300ScoreMessage: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Send 270 Score Message",
        description = "If §a270 Score Notification §fenabled, sends a message when 270 score is reached.\nThis is a Use at your own risk feature, as it is technically a (chat) macro\nThis message can be edited within the config file, under \"scoreAnnouncement\"",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var send270ScoreMessage: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mimic Killed Message",
        description = "If §aShow Score Approximation §fenabled, sends a message when the mimic is killed.\nThis is a Use at your own risk feature, as it is technically a (chat) macro",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var mimicKilledMessage: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Mimic Chest",
        description = "Highlights mimic (trapped) chests.",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var highlightMimicChest: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Remove Armor Stands",
        description = "Hides Named Mob Armor Stands, Except those of starred mobs. May slightly increase performance",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var removeArmorStands: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Crypts Counter",
        description = "Displays Number of Crypts on-screen",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var showCryptsCounter: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Crypts Counter in Boss",
        description = "If §aShow Crypts Counter §f enabled, shows counter in boss.",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var cryptsCounterInBoss: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Spirit Bear Timer",
        description = "Displays a timer on screen *predicting* spirit bear spawn",
        category = "Dungeon",
        subcategory = "General"
    )
    @JvmField var spiritBearTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Player Info",
        description = "Gives a summary on players joining dungeon parties",
        category = "Dungeon",
        subcategory = "Party Finder"
    )
    @JvmField var showPlayerInfo: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Player Item Overview",
        description = "Allows the user to customize what items players have",
        category = "Dungeon",
        subcategory = "Party Finder",
        buttonText = "Edit"
    )
    @JvmField var playerItemOverviewButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Party Finder Info",
        description = "Turns on or off extended party finder info menu",
        category = "Dungeon",
        subcategory = "Party Finder"
    )
    @JvmField var showPartyFinderInfo: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Cata Level Lower Bound",
        description = "Changes the lower bounds (less than your level) for catacomb level requirements",
        category = "Dungeon",
        subcategory = "Party Finder",
        max = 20
    )
    @JvmField var cataLevelLowerBound: Int = 2
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Class Level Lower Bound",
        description = "Changes the lower bounds (less than your level) for class level requirements",
        category = "Dungeon",
        subcategory = "Party Finder",
        max = 20
    )
    @JvmField var classLevelLowerBound: Int = 2
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Draw Player Count",
        description = "Shows the number of players within a party",
        category = "Dungeon",
        subcategory = "Party Finder"
    )
    @JvmField var drawPlayerCount: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Prevent Rerolling Dungeon Chests",
        description = "Prevents user from using kismet feathers to open non-bedrock chests\nThis is a Use At Your Own Risk feature, as it is technically cancelling vanilla actions.",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var preventRerollingDungeonChests: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Fix Spirit Boots",
        description = "Toggles visual bug fix for Spirit Boots",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var fixSpiritBoots: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Copy Fails",
        description = "Copies Puzzle Fails and Player Deaths",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var copyFails: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Armor Color",
        description = "Shows Armor Color based off Item Quality",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var showArmorColor: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Item Quality",
        description = "Shows Item Quality and Floor Obtained in Lore",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var showItemQuality: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Names in Guis",
        description = "Shows Usernames for players within menus (Spirit Leap, Revive, Haunt)",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var showNamesInGuis: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Mage Beams",
        description = "Attempts to hide beams created by other mages",
        category = "Dungeon",
        subcategory = "Miscellaneous"
    )
    @JvmField var hideMageBeams: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom Splits",
        description = "Allows user to set custom split messages",
        category = "Dungeon",
        subcategory = "Display"
    )
    @JvmField var showCustomSplits: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Custom Split Messages",
        description = "Allows the user to change messages for timing splits",
        category = "Dungeon",
        subcategory = "Display",
        buttonText = "Edit"
    )
    @JvmField var editCustomSplitMessagesButton: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Edit Custom Split Floor",
        description = "Changes the default custom split messages to the given floor\nSet to 0 for auto loot, 8 for custom.",
        category = "Dungeon",
        subcategory = "Display",
        sliderNames = ["Auto", "Floor 1", "Floor 2", "Floor 3", "Floor 4", "Floor 5", "Floor 6", "Floor 7", "Custom", "Master 7", "Kuudra"],
        max = 10
    )
    @JvmField var editCustomSplitFloor: Int = 8
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Wither Lord Health",
        description = "Displays all Wither's approximate HP (supports master mode)",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var showWitherLordHealth: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dungeon Puzzle Timer",
        description = "Displays how long it takes to finish a puzzle (start and end are arbitrary)",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var dungeonPuzzleTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Blaze Solver",
        description = "Toggles Blaze Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var blazeSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Next Blaze",
        description = "Shows the next blaze to shoot in §eCustom Color",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var showNextBlaze: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Next Blaze Color",
        description = "Allows the user to change the color for the next blaze",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var nextBlazeColor: Int = color(250, 250, 0)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Vanilla Blazes",
        description = "Reverts blaze skins to default vanilla textures",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var showVanillaBlazes: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Blaze Finished Message",
        description = "Sends a message alerting other players that the puzzle has been solved but not updated.",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var blazeFinishedMessage: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Riddle Solver",
        description = "Toggles Riddle Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var riddleSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Trivia Solver",
        description = "Toggles Trivia Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var triviaSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Water Solver",
        description = "Toggles Water Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var waterSolver: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Water Path",
        description = "Toggles showing current water path (May be Laggy!)",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var showWaterPath: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Water Path Color",
        description = "Allows Customization for Custom color of path",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var waterPathColor: Int = -1728079032
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Creeper Solver",
        description = "Toggles Creeper Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var creeperSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Teleport Pad Solver",
        description = "Toggles Teleport Pad Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var teleportPadSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Tic Tac Toe Solver",
        description = "Toggles Tic Tac Toe Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var ticTacToeSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Silverfish Solver",
        description = "Toggles Silverfish Ice Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var silverfishSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Ice Solver",
        description = "Toggles Ice Walk Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var iceSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Box Solver",
        description = "Toggles Box Solver",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var boxSolver: Boolean = false
    @JvmField var lockMovementKeys: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Terminal Solver",
        description = "Toggles Terminal Solver for Goldor Stage of Floor 7",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var terminalSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Middle Click Terminals",
        description = "If Terminal Solver is enabled, changes clicks to middle clicks",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var middleClickTerminals: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Only Left Click Colors",
        description = "Changes displayed solution for Change all to Color to only use left clicks.\nIf disabled, negative numbers mean right clicks.",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var onlyLeftClickColors: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Zero's on Change Color Terminal",
        description = "If enabled, hides zeroes on the Change All to Color Terminal",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var hideZerosOnChangeColorTerminal: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Simon Says Solver",
        description = "Toggles Simon Says Solver for Goldor",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var simonSaysSolver: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Next SS Click",
        description = "Shows the next simon says click",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var showNextSsClick: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Arrow Solver",
        description = "Shows clicks needed for correct arrows for Goldor",
        category = "Dungeon",
        subcategory = "Solvers"
    )
    @JvmField var arrowSolver: Boolean = false
    @JvmField var cancelBlockChanges: Boolean = false
    @JvmField var cancelBlockChangesShiftBypass: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Ender Dragon Hurt Effect",
        description = "Disables the hurt effect on Ender Dragons. Useful if EDrag color features are enabled.",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var hideEnderDragonHurtEffect: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Dragon Health Display",
        description = "Displays the different dragon's HPs on screen.",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var dragonHealthDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Withered Dragon Perch Warning",
        description = "Displays a warning when a dragon is close to their correct statue",
        category = "Dungeon",
        subcategory = "Floor 7",
        max = 3,
        sliderNames = ["Off", "Chat", "Notification", "Chat + Noti"]
    )
    @JvmField var witheredDragonPerchWarning: Int = 0
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Withered Dragon Spawn Warning",
        description = "Displays a warning when a dragon is close to spawning\nRelies on particles and may not work on certain render distances",
        category = "Dungeon",
        subcategory = "Floor 7",
        max = 3,
        sliderNames = ["Off", "Chat", "Notification", "Chat + Noti"]
    )
    @JvmField var witheredDragonSpawnWarning: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Dragon Health",
        description = "If enabled, colors the ender dragon based on health:\nMore than 500m, More than 300m, More than §aCustom Dragon Health Color.",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var colorDragonHealth: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Custom Dragon Health Color",
        description = "Allows the user to set the lowest basement on when to change dragon color",
        category = "Dungeon",
        subcategory = "Floor 7",
        min = 20,
        max = 300,
        suffix = "m"
    )
    @JvmField var customDragonHealthColor: Int = 150
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Dragon Element",
        description = "If enabled, colors the ender dragon based on their color.\nHaving §aColor Dragon Health§f on will disable this.",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var colorDragonElement: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Ignore Unneeded Dragons",
        description = "Makes most features ignore dragons that have already been properly killed",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var ignoreUnneededDragons: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Unneeded Boss Bars",
        description = "Attempts to hide Dinnerbone and vanilla Ender Dragon bossbars",
        category = "Dungeon",
        subcategory = "Floor 7"
    )
    @JvmField var hideUnneededBossBars: Boolean = false
    @JvmField var floorSevenTitleAlerts: Boolean = false
    @JvmField var hideBossMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Color Enchants",
        description = "Shows Custom Colored Enchants on Items",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var colorEnchants: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Customize Color Enchants",
        description = "Allows for the customization of enchants on items",
        category = "Quality of Life",
        subcategory = "Visual",
        buttonText = "Edit"
    )
    @JvmField var customizeColorEnchantsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Selected Arrow",
        description = "Shows the current selected arrow being used in quiver.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showSelectedArrow: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Selected Arrow Count",
        description = "If §aShow Selected Arrow §f enabled, displays the approximate number of arrows left.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showSelectedArrowCount: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Cookie Timer",
        description = "Shows the remaining duration left on cookie buff.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showCookieTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Trapper Hides",
        description = "When in the Farming Islands, displays the number of hides the player has.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showTrapperHides: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Champion EXP",
        description = "Shows Champion exp counter in lore",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showChampionExp: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Hecatomb Runs",
        description = "Shows Hecatomb S runs counter in lore",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showHecatombRuns: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Bingo List",
        description = "Displays a list of current (unfinished) goals. Requires opening of menu once",
        category = "Quality of Life",
        subcategory = "BINGO"
    )
    @JvmField var showBingoList: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Community Goals",
        description = "If §aShow Bingo List§f enabled, displays community goals",
        category = "Quality of Life",
        subcategory = "BINGO"
    )
    @JvmField var showCommunityGoals: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Freeze Previews",
        description = "Allows for a keybind to freeze previews",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var freezePreviews: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Storage Previews",
        description = "Show storage previews when hovered over backpacks",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showStoragePreviews: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Cache Backpack Data",
        description = "Stores backpack data within configs, may use up a significant amount of memory",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var cacheBackpackData: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom Backpack Name",
        description = "Show custom names for backpacks, editable below",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showCustomBackpackName: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Backpack Names",
        description = "Allows for the customization of backpack names",
        category = "Quality of Life",
        subcategory = "Visual",
        buttonText = "Edit"
    )
    @JvmField var editBackpackNamesButton: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show EnderChest Previews",
        description = "Show pages of enderchest when hovered over. Requires inventory api on",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showEnderChestPreviews: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom EChest Names",
        description = "Shows custom names for different ender chest tabs.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showCustomEChestNames: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Customize Enderchest Pages",
        description = "Allows for the customization of ender chest page names",
        category = "Quality of Life",
        subcategory = "Visual",
        buttonText = "Edit"
    )
    @JvmField var customizeEnderchestPagesButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Block Zapper Destroyed Blocks",
        description = "Show the blocks most recently destroyed by the block zapper (Slightly Buggy)",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showBlockZapperDestroyedBlocks: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Search Bar",
        description = "Toggles Search Bar. Arguments- lore:,s:\nUse prefix lore: to search in lore. Use prefix s: to search for starts with\nSeparate arguments with , for 'and'\nUse '|' for or",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var searchBar: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Sort Sack Prices",
        description = "Cleans up the sell display of sacks, sorting it in order of increasing costs",
        category = "Quality of Life",
        subcategory = "Bazaar"
    )
    @JvmField var sortSackPrices: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Insta-Sell Items",
        description = "Renders and overlay over items that will be insta-sold",
        category = "Quality of Life",
        subcategory = "Bazaar"
    )
    @JvmField var highlightInstaSellItems: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hub Colors",
        description = "Displays Hub Colors based on Capacity",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var hubColors: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Truncate Damage Markings",
        description = "Truncates Damage Numbers",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var truncateDamageMarkings: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Middle Click SB Menu",
        description = "Changes Clicks within the Menu to be Right Clicks",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var middleClickSbMenu: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Chat Filters",
        description = "Enables Chat Filter to filter chat messages",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var useChatFilters: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Use Default Chat Filters",
        description = "Keeps chat filters updated when necessary.",
        category = "Quality of Life",
        subcategory = "Chat",
        buttonText = "Edit"
    )
    @JvmField var useDefaultChatFilters: Boolean = true
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Chat Filters",
        description = "Allows user to edit chat filters based on CONTAINS or REGEX",
        category = "Quality of Life",
        subcategory = "Chat",
        buttonText = "Edit"
    )
    @JvmField var editChatFiltersButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Hub Messages",
        description = "Hides all messages sent in Skyblock Hubs (since almost all of it is)\nUpdated in the future",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideHubMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Notify Scam Messages",
        description = "Notifies the user of likely scam messages (session-id stealers).\nReporting decreases the amount and effectiveness of these scams",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var notifyScamMessages: Boolean = true
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Confirm Reports",
        description = "Automatically accepts and confirms reports",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var autoConfirmReports: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Item Durability",
        description = "Hides durability on items (such as Dungeon items)",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var hideItemDurability: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Sea Creature Messages",
        description = "Hides the messages that show when a sea creature is caught.",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideSeaCreatureMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Coop Chat",
        description = "Hides Coop Chat",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideCoopChat: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Non Crits",
        description = "Hides Non Critical Hits (Magic Damage)",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var hideNonCrits: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Block Destroy Particles",
        description = "Hides particles generated by destruction of blocks",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var hideBlockDestroyParticles: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom Dyed Armor",
        description = "Allows user to set custom colors for dyed armor (Client-sided only)",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showCustomDyedArmor: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Custom Skull Textures",
        description = "Allows user to set custom colors for skulls (Client-sided only, Limitations present)",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showCustomSkullTextures: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Enchant Glow",
        description = "Shows enchant glow on items lacking vanilla glint. Overrides Remove Enchant Glow",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showEnchantGlow: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Remove Enchant Glow",
        description = "Removes enchant glow on dungeon boots",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var removeEnchantGlow: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Fire Display",
        description = "Hides the fire on entities",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var hideFireDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Lightning",
        description = "Hides the flash of lightning on screen",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var hideLightning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Staff Falling Blocks",
        description = "Hides Falling Blocks Produced When Using Midas Staff",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var hideStaffFallingBlocks: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Hurt Effects",
        description = "Hides the screen shake created when hurt",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var hideHurtEffects: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Better Crop Hitboxes",
        description = "Converts crop hitboxes to 1.12 versions",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var betterCropHitboxes: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Dicer Messages",
        description = "Hides Dicer Messages sent in chat and onscreen",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideDicerMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Builder's Wand Overlay",
        description = "Renders overlay for builder's wand. May not work with block overlay mods",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var showBuildersWandOverlay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide WitherBorn Shadows",
        description = "Hides witherborn shadows and boss text bar",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var hideWitherBornShadows: Boolean = false
    @JvmField var hiddenVisualOption: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Cultivating Count",
        description = "Shows cultivating counter in lore",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var showCultivatingCount: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Compact Count",
        description = "Shows compact counter in lore",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var showCompactCount: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Left Click Zapper Undo",
        description = "Undoes the last zap action when left clicking block zapper",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var leftClickZapperUndo: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Item Cooldown",
        description = "Shows the duration left on (most) item cooldowns onscreen",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var showItemCooldown: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Track Ability Messages",
        description = "If §aShow Item Cooldown§f enabled, tracks messages based on ability usage.\nThis may be more accurate, if abilities are not spammed",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var trackAbilityMessages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Wither Shield Duration",
        description = "Shows the duration left on wither shield",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var showWitherShieldDuration: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Only Show Shield on CD",
        description = "If §aShow Wither Shield Duration§f enabled, is only displayed when on cooldown",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var onlyShowShieldOnCd: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Play Wither Shield Chime",
        description = "If §aShow Wither Shield Duration §f active, plays a chime when ready.",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var playWitherShieldChime: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show EXP in Minions",
        description = "Shows an approximation of exp within minions and minion chests (when opened)\nSome calculations will require §aShow Active Pet§f to be enabled.",
        category = "Quality of Life",
        subcategory = "General"
    )
    @JvmField var showExpInMinions: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Damage Calculations",
        description = "Shows approximate calculations for §fmelee§r§f damage, oftentimes very accurate.\nWorks best if standing still and not swapping between weapons.",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var showDamageCalculations: Boolean = false
    @RequiresApiKey
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Compact Damage Text",
        description = "If §aShow Damage Calculations§f enabled, Compacts the damage display to be hoverable instead of flooding chat",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var compactDamageText: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Click Copy Chat",
        description = "Allows user to right click to copy chat. Hold CONTROL to copy color codes.\nHold SHIFT to only copy 1 line of the message.\nWill not work with certain mods that modify chat shown.",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var clickCopyChat: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Draw Bestiary Info",
        description = "Draws information regarding kills needed to level bestiary in menu",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var drawBestiaryInfo: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Draw Bestiary Percentage",
        description = "If §aDraw Bestiary Info§f enabled, displays percentage thus far",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var drawBestiaryPercentage: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Bestiary Tracker",
        description = "Allows user to track bestiary families with /trackbestiary.\n Works best if tab widget enabled.",
        category = "Quality of Life",
        subcategory = "Misc"
    )
    @JvmField var bestiaryTracker: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Hide Displayed Armor",
        description = "Hides armor on player entities (why? idfk)",
        category = "Quality of Life",
        subcategory = "Visual",
        max = 2,
        sliderNames = ["Off", "Skulls", "All"]
    )
    @JvmField var hideDisplayedArmor: Int = 0
    @JvmField var moveExpBar: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Modify Visual Words",
        description = "Allows the user to modify all words displayed on screen. This may be very laggy.\n§cThis feature may be removed or changed at any time.",
        category = "Quality of Life",
        subcategory = "Visual"
    )
    @JvmField var modifyVisualWords: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Edit Visual Words",
        description = "If §aModify Visual Words§f enabled, allows the user to edit which words are displayed on screen",
        category = "Quality of Life",
        subcategory = "Visual",
        buttonText = "Edit"
    )
    @JvmField var editVisualWordsButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Random Parties",
        description = "Hides Parties from Non-ranked players",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideRandomParties: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide [PLAYER INFORMATION]",
        description = "Hides spam / annoying text from [PLAYER INFORMATION] alerts",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hidePlayerInformation: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Spook Messages",
        description = "Hides messages from Spook Staff (may possibly block normal messages)",
        category = "Quality of Life",
        subcategory = "Chat"
    )
    @JvmField var hideSpookMessages: Boolean = false
    @JvmField var resetAllFeaturesButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Turn off ALL Features",
        description = "Turns off all settings",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var turnOffAllFeaturesButton: Boolean = false
    @ConfigOption(
        type = OptionType.BUTTON,
        name = "Turn off Intensive Features",
        description = "Turns off settings known to be intensive",
        category = "Quality of Life",
        subcategory = "Performance"
    )
    @JvmField var turnOffIntensiveFeaturesButton: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Soul Flow Display",
        description = "Shows the amount of soul flow a player has. Requires accessory in inventory, or uses API.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showSoulFlowDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Final Destination Display",
        description = "Display an §cAPPROXIMATE §fduration for Final Destination Bonus.\nMay not be perfectly accurate.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showFinalDestinationDisplay: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "LOS Etherwarp Location",
        description = "Displays predicted teleport location, but using §aONLY LINE OF SIGHT blocks§f. May be slightly inaccurate.",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var losEtherwarpLocation: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Etherwarp Targeted Block",
        description = "Changes Color of Targeted Block",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var etherwarpTargetedBlock: Int = color(0, 255, 0, 192)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Unuseable Blocks",
        description = "Marks blocks that cannot be warped to with an error color",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var displayUnuseableBlocks: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Etherwarp Unuseable Blocks",
        description = "Changes Color of Unuseable, Known Blocks",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var etherwarpUnuseableBlocks: Int = color(255, 0, 0, 192)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Unknown Blocks",
        description = "Marks unknown blocks with an error color (when blocks above are not in LOS)",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var displayUnknownBlocks: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Etherwarp Unknown Blocks",
        description = "Changes Color of Unknown Blocks (not in Line of Sight)",
        category = "General",
        subcategory = "Etherwarp Display"
    )
    @JvmField var etherwarpUnknownBlocks: Int = color(255, 0, 0, 192)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Excess Mana",
        description = "If §aShow Soul Flow Display§f active, displays any excess mana present.\nMay fix mana display in other mods",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showExcessMana: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Merge Excess Mana",
        description = "Merges excess mana into current mana pool. Overrides §aShow Excess Mana.\nMay also fix mana display in other mods",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var mergeExcessMana: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Active Items",
        description = "If §aShow Soul Flow Display§f active, renders items that are currently active.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showActiveItems: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Zero Damage Nametags",
        description = "Hides Zero Damage Nametags, useful for ender slayer",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var hideZeroDamageNametags: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Voidgloom Info",
        description = "Shows if the Slayer Boss requires hits, or damage; Also shows if beacon or skulls needed",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showVoidgloomInfo: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Highlight Skull Textures",
        description = "Changes the textures, or draws a box around the skulls",
        category = "General",
        subcategory = "End Island",
        max = 2,
        sliderNames = ["Off", "Texture", "Box"]
    )
    @JvmField var highlightSkullTextures: Int = 0
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Skull Outline Color",
        description = "Change color of box drawn around skull (if enabled)",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var skullOutlineColor: Int = color(255, 0, 0, 112)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Beacon Blocks",
        description = "Shows the beacon blocks the player needs to stand in.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var highlightBeaconBlocks: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Beacon Outline Color",
        description = "Change color of placed beacon blocks",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var beaconOutlineColor: Int = color(255, 0, 0, 16)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Beacon Warning",
        description = "Displays warning when beacon placed",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showBeaconWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Only for Own Boss",
        description = "Only shows display if your boss is currently spawned. Improves boss detection.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var showOnlyForOwnBoss: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Pick Block Mark Boss",
        description = "Pick Block (Middle Click) a slayer boss to mark it as your own.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var pickBlockMarkBoss: Boolean = true
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Highlight Endermen Stages",
        description = "Turns the boss different colors, when beacons/ferocity/skulls are needed",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var highlightEndermenStages: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Beam Attack",
        description = "Hides the beams present from other Voidgloom Seraphs",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var hideBeamAttack: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hide Enderman Hurt Effects",
        description = "Prevents the enderman from turning red. Useful when §aHighlight Endermen Stages§f enabled.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var hideEndermanHurtEffects: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Stop Enderman Teleportation",
        description = "Disables enderman from teleporting clientside on screen",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var stopEndermanTeleportation: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mute Enderman Sounds",
        description = "Mutes enderman hit, scream, death sounds.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var muteEndermanSounds: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Mute Player Sounds",
        description = "Mutes player hurt sounds.",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var mutePlayerSounds: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Approximate Ender Nodes",
        description = "Displays an approximate location at ender nodes (shiny blocks)",
        category = "General",
        subcategory = "End Island"
    )
    @JvmField var approximateEnderNodes: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Uncollected Museum Items",
        description = "Renders a box under uncollected Museum items.\n§fRequires cache of museum items. Excludes armor sets",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var showUncollectedMuseumItems: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Special Museum Items",
        description = "If §aShow Uncollected Museum Items§f enabled, renders special items.",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var renderSpecialMuseumItems: Boolean = false
    @IntensiveFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Museum Overlay Everywhere",
        description = "Renders museum overlay everywhere. Will work in other GUIs, such as other mods' menus.",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var renderMuseumOverlayEverywhere: Boolean = false
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Museum Box Color",
        description = "Allows the user to set the color of the box rendered",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var museumBoxColor: Int = color(0, 127, 127, 240)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Render Soulbound Bookmark",
        description = "Renders a display under items that are soulbound",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var renderSoulboundBookmark: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Bookmark Color",
        description = "Allows Customization Of Bookmark Colors",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var bookmarkColor: Int = Rarity.SUPREME.rgb
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Bookmark Type",
        description = "Allows Customization of Rarity Design",
        category = "Quality of Life",
        subcategory = "Museum",
        max = 2,
        sliderNames = ["Default", "Line", "Dot"]
    )
    @JvmField var bookmarkType: Int = 0
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Museum Item Type",
        description = "Shows in lore whether an item is (Weapon/Rarities) or Special.",
        category = "Quality of Life",
        subcategory = "Museum"
    )
    @JvmField var showMuseumItemType: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Tubulator Highlight",
        description = "Displays block waypoints for barrier blocks in Tubulator Parkour.",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var tubulatorHighlight: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Upside-Down Highlight",
        description = "Displays block waypoints for barrier blocks in Upside-Down Parkour.",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var upsideDownHighlight: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Rift Effigy Timer",
        description = "Displays time left on rift effigies. For waypoints, use /oe waypoint",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var riftEffigyTimer: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Highlight Ichor Skulls",
        description = "Draws a box or waypoint at the position of Ichor Skull",
        category = "Quality of Life",
        subcategory = "The Rift",
        max = 2,
        sliderNames = ["Off", "Box", "Waypoint"]
    )
    @JvmField var highlightIchorSkulls: Int = 0
    @ConfigOption(
        type = OptionType.COLOR,
        name = "Ichor Outline Color",
        description = "Change color of box drawn around skull (if enabled)",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var ichorOutlineColor: Int = color(0, 0, 255, 112)
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Stake Steak Highlight",
        description = "Display's bounding box around Bloodfiend when executable.",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var stakeSteakHighlight: Boolean = false
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Boss Soon Time Warning",
        description = "Displays a warning if close to spawning boss with low time.",
        category = "Quality of Life",
        subcategory = "The Rift"
    )
    @JvmField var bossSoonTimeWarning: Boolean = false
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Time Warning",
        description = "Changes how much time is needed before a \"Low Time\" warning is given",
        category = "Quality of Life",
        subcategory = "The Rift",
        min = 60,
        max = 480,
        suffix = "seconds"
    )
    @JvmField var timeWarning: Int = 240
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Optimal Hires",
        description = "Displays effectiveness of employees in lore and displays optimal hire",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var showOptimalHires: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Time to Upgrade",
        description = "Displays approximate time needed to upgrade",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var showTimeToUpgrade: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Show Total Cost",
        description = "Displays cost to max out upgrades",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var showTotalCost: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Rabbit Catch Warning",
        description = "Displays a warning when a Rabbit Spawns in Menu",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var rabbitCatchWarning: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Hoppity's Hunt Solver",
        description = "Uses mathemagic to guide user to location when using Egglocator",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var hoppitysHuntSolver: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Chocolate Display",
        description = "Displays useful information about egg timers on screen",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var chocolateDisplay: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Egg Counter Display",
        description = "Displays info on number of unique and dupe rabbits caught",
        category = "Quality of Life",
        subcategory = "Chocolate Factory",
        max = 3,
        sliderNames = ["None", "All Time", "Season", "All + Season"]
    )
    @JvmField var eggCounterDisplay: Int = 0
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Display Total Eggs",
        description = "Instead of displaying duplicates, shows total egg count",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var displayTotalEggs: Boolean = false
    @NewFeature
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Rabbit Barn Warning",
        description = "Warns player when Barn approaches capacity",
        category = "Quality of Life",
        subcategory = "Chocolate Factory"
    )
    @JvmField var rabbitBarnWarning: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Hypixel Language",
        description = "This will be default set upon log in, but enables /reparty and auto-join to support other languages.",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk",
        max = 4,
        sliderNames = ["English", "Pirate", "German", "Spanish", "French"]
    )
    @JvmField var hypixelLanguage: Int = 0
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Allow Reparty Command",
        description = "Allows the user to run /reparty. Make sure §aHypixel Language§r is correct.\nThis is a Use At Your Own Risk feature, as it is technically a (chat) macro.",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk"
    )
    @JvmField var allowRepartyCommand: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Prevent Orb Placement",
        description = "Prevents placing duplicate orbs within 5 seconds of last one.\nThis is a Use At Your Own Risk feature, as it is technically cancelling vanilla actions.",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk"
    )
    @JvmField var preventOrbPlacement: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Reparty",
        description = "Automatically executes reparty command when dungeon ends.\nThis is a Use At Your Own Risk feature, as it is technically a (chat) macro.",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk"
    )
    @JvmField var autoReparty: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Auto Join Party",
        description = "Automatically accepts party invites. §fHypixel Language§r is correct.\nThis is a Use At Your Own Risk feature, as it is technically a (chat) macro.",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk"
    )
    @JvmField var autoJoinParty: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Party Rejoin Filter",
        description = "Allows for users to auto join certain users, with a whitelist or a blacklist.\nUse §b/userlist add/remove§f to add or remove users",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk",
        max = 3,
        sliderNames = ["All", "Whitelist", "Blacklist", "Party Leader"]
    )
    @JvmField var partyRejoinFilter: Int = 3
    @UseAtOwnRisk
    @NewFeature
    @ConfigOption(
        type = OptionType.SLIDER,
        name = "Guild Party Join",
        description = "Allows joining guild parties (subject to Filters)\nUse §b/userlist add/remove§f to add or remove users",
        category = "Quality of Life",
        subcategory = "Use At Your Own Risk",
        max = 3,
        sliderNames = ["None", "All", "Whitelist", "Blacklist"]
    )
    @JvmField var guildPartyJoin: Int = 0
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Custom Wardrobe Menu",
        description = "Replaces the default wardrobe with a custom menu that displays armor sets",
        category = "Quality of Life",
        subcategory = "§cCustom Wardrobe"
    )
    @JvmField var customWardrobeMenu: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Wardrobe Lore",
        description = "Shows lore in wardrobe menu.",
        category = "Quality of Life",
        subcategory = "§cCustom Wardrobe"
    )
    @JvmField var wardrobeLore: Boolean = false
    @UseAtOwnRisk
    @ConfigOption(
        type = OptionType.SWITCH,
        name = "Player Head Movement",
        description = "Allows Players to follow mouse cursor in Menu",
        category = "Quality of Life",
        subcategory = "§cCustom Wardrobe"
    )
    @JvmField var playerHeadMovement: Boolean = true

    /** Turns every switch off. Ported from OpenExtras SbeConfig.resetToDefaults. */
    @JvmStatic
    fun resetToDefaults() {
        for (field in OerConfig::class.java.fields) {
            val option = field.getAnnotation(ConfigOption::class.java) ?: continue
            if (option.type == OptionType.SWITCH) {
                try {
                    field.setBoolean(null, false)
                } catch (_: Exception) {
                }
            }
        }
        ConfigManager.save()
    }

    /** java.awt.Color(r, g, b, a).getRGB(). */
    private fun color(r: Int, g: Int, b: Int, a: Int = 255): Int = (a shl 24) or (r shl 16) or (g shl 8) or b
}
