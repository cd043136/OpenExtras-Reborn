package dev.cd.openextras_reborn.common.data

import dev.cd.openextras_reborn.common.util.NamedEnum

/**
 * Bestiary mobs: display name, API id(s) ("a|b" lists several), sort weight, kill bracket, max
 * tier, and the mob levels that count for this entry (empty: any).
 *
 * Ported from OpenExtras common.data.BestiaryMob.
 */
enum class BestiaryMob(
    private val displayName: String,
    apiId: String,
    private val sortWeight: Double,
    private val bracket: BestiaryBracket,
    private val maxTier: Int,
    private vararg val islandIds: Int,
) : BestiaryEntry {
    ZOMBIE("Island Zombie", "zombie", 10.0, BestiaryBracket.ONE, 5),
    SKELETON("Island Skeleton", "skeleton", 10.0, BestiaryBracket.ONE, 5),
    SPIDER("Island Spider", "spider", 10.0, BestiaryBracket.ONE, 5),
    CAVE_SPIDER("Island Cave Spider", "cave_spider", 10.0, BestiaryBracket.ONE, 5),
    SLIME("Island Slime", "slime", 5.0, BestiaryBracket.ONE, 5),
    WITCH("Island Witch", "witch", 5.0, BestiaryBracket.ONE, 5),
    ENDERMAN_PRIVATE("Island Enderman", "enderman", 5.0, BestiaryBracket.ONE, 5, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
    ISLAND_CREEPER("Island Creeper", "creeper", 5.0, BestiaryBracket.ONE, 5),
    ZOMBIE_VILLAGER("Zombie Villager", "zombie_villager", 20.0, BestiaryBracket.FOUR, 15),
    UNBURRIED_ZOMBIE("Crypt Ghoul", "unburried_zombie", 60.0, BestiaryBracket.ONE, 15, 30),
    GOLDEN_GHOUL("Golden Ghoul", "unburried_zombie", 10.0, BestiaryBracket.THREE, 15, 60),
    RUIN_WOLF("Ruin Wolf", "ruin_wolf", 50.0, BestiaryBracket.ONE, 15),
    OLD_WOLF("Old Wolf", "old_wolf", 10.0, BestiaryBracket.THREE, 15),
    GRAVEYARD_ZOMBIE("Graveyard Zombie", "graveyard_zombie", 90.0, BestiaryBracket.ONE, 5),
    DASHER_SPIDER("Dasher Spider", "dasher_spider", 60.0, BestiaryBracket.TWO, 15),
    SPIDER_JOCKEY("Spider Jockey", "spider_jockey", 14.0, BestiaryBracket.THREE, 15),
    WEAVER_SPIDER("Weaver Spider", "weaver_spider", 60.0, BestiaryBracket.TWO, 15),
    VORACIOUS_SPIDER("Voracious Spider", "voracious_spider", 50.0, BestiaryBracket.TWO, 15),
    SPLITTER_SPIDER("Splitter Spider", "splitter_spider", 60.0, BestiaryBracket.TWO, 15),
    RESPAWNING_SKELETON("Respawning Skeleton", "respawning_skeleton", 120.0, BestiaryBracket.THREE, 15),
    RANDOM_SLIME("Rain Slime", "random_slime", 20.0, BestiaryBracket.FOUR, 15),
    ARACHNE_BROOD("Arachne's Brood", "arachne_brood", 10.0, BestiaryBracket.FOUR, 15),
    ARACHNE_KEEPER("Arachne's Keeper", "arachne_keeper", 4.0, BestiaryBracket.FIVE, 15),
    ARACHNE("Arachne", "arachne", 0.5, BestiaryBracket.SEVEN, 20),
    BROODMOTHER("Brood Mother", "brood_mother_spider", 0.1, BestiaryBracket.FIVE, 15),
    SILVERFISH("Silverfish", "splitter_spider_silverfish|jockey_shot_silverfish", 60.0, BestiaryBracket.TWO, 15),
    MAGMA_CUBE("Magma Cube", "magma_cube|fireball_magma_cube", 50.0, BestiaryBracket.THREE, 20, 75, 90),
    BLAZE("Blaze", "blaze|mutated_blaze|bezal", 50.0, BestiaryBracket.FOUR, 25, 25, 70, 80),
    WITHER_SKELETON("Wither Skeleton", "wither_skeleton", 30.0, BestiaryBracket.FOUR, 20, 70),
    PIGMAN("Pigman", "kada_knight|magma_cube_rider", 30.0, BestiaryBracket.THREE, 20),
    GHAST("Ghast", "ghast|dive_ghast", 5.0, BestiaryBracket.FOUR, 20, 85, 90),
    WITHER_SPECTRE("Wither Spectre", "wither_spectre", 30.0, BestiaryBracket.THREE, 20),
    CHARGING_MUSHROOM_COW("Mushroom Bull", "charging_mushroom_cow", 15.0, BestiaryBracket.THREE, 20),
    FLAMING_SPIDER("Flaming Spider", "flaming_spider", 60.0, BestiaryBracket.THREE, 20),
    MATCHO("Matcho", "matcho", 15.0, BestiaryBracket.FIVE, 15),
    ASHFANG("Ashfang", "ashfang", 0.3, BestiaryBracket.FIVE, 20),
    BARBARIAN_DUKE("Barbarian Duke X", "barbarian_duke_x", 0.4, BestiaryBracket.FIVE, 20),
    BLADESOUL("Bladesoul", "bladesoul", 0.4, BestiaryBracket.FIVE, 20),
    FLARE("Flare", "flare", 100.0, BestiaryBracket.ONE, 20),
    MAGE_OUTLAW("Mage Outlaw", "mage_outlaw", 0.4, BestiaryBracket.FIVE, 20),
    MAGMA_BOSS("Magma Boss", "magma_boss", 0.3, BestiaryBracket.FIVE, 20),
    MILLENIA_AGED_BLAZE("Millenia-Aged Blaze", "old_blaze", 20.0, BestiaryBracket.THREE, 15),
    SMOLDERING_BLAZE("Smoldering Blaze", "smoldering_blaze", 40.0, BestiaryBracket.TWO, 10),
    TENTACLE("Tentacle", "hellwisp", 10.0, BestiaryBracket.FIVE, 20),
    VANQUISHER("Vanquisher", "vanquisher", 0.3, BestiaryBracket.FIVE, 20),
    ENDERMAN("Enderman", "enderman", 90.0, BestiaryBracket.FOUR, 25, 42, 45, 50),
    OBSIDIAN_WITHER("Obsidian Defender", "obsidian_wither", 32.0, BestiaryBracket.FIVE, 25),
    WATCHER("Watcher", "watcher", 27.0, BestiaryBracket.FIVE, 25),
    ZEALOT_ENDERMAN("Zealot", "zealot_enderman|zealot_bruiser", 60.0, BestiaryBracket.FOUR, 25),
    ENDERMITE("Endermite", "endermite|nest_endermite", 60.0, BestiaryBracket.FIVE, 25),
    VOIDLING_FANATIC("Voidling Fanatic", "voidling_fanatic", 40.0, BestiaryBracket.FOUR, 25),
    VOIDLING_EXTREMIST("Voidling Extremist", "voidling_extremist", 20.0, BestiaryBracket.THREE, 15),
    ENDER_DRAGON(
        "Ender Dragon",
        "young_dragon|old_dragon|strong_dragon|wise_dragon|superior_dragon|protector_dragon|unstable_dragon",
        1.0, BestiaryBracket.FIVE, 20,
    ),
    ENDSTONE_PROTECTOR("Endstone Protector", "corrupted_protector", 0.2, BestiaryBracket.SEVEN, 20),
    INVISIBLE_CREEPER("Sneaky Creeper", "invisible_creeper", 20.0, BestiaryBracket.THREE, 10),
    LAPIS_ZOMBIE("Lapis Zombie", "lapis_zombie", 50.0, BestiaryBracket.ONE, 10),
    REDSTONE_PIGMAN("Redstone Pigman", "redstone_pigman", 50.0, BestiaryBracket.ONE, 10),
    EMERALD_SLIME("Emerald Slime", "emerald_slime", 50.0, BestiaryBracket.ONE, 10),
    DIAMOND_ZOMBIE("Miner Zombie", "diamond_zombie", 50.0, BestiaryBracket.ONE, 10),
    DIAMOND_SKELETON("Miner Skeleton", "diamond_skeleton", 50.0, BestiaryBracket.ONE, 10),
    CAVERNS_GHOST("Ghost", "caverns_ghost", 80.0, BestiaryBracket.TWO, 25),
    GOBLIN(
        "Goblin",
        "goblin|goblin_weakling_bow|goblin_creepertamer|goblin_battler|goblin_flamethrower|goblin_knife_thrower|goblin_murderlover|goblin_weakling_melee",
        120.0, BestiaryBracket.TWO, 20, 25, 40, 50, 70, 100, 200,
    ),
    GOBLIN_RAIDERS(
        "Goblin Raiders",
        "goblin_weakling_melee|goblin_weakling_bow|goblin_creepertamer|goblin_creeper|goblin_battler|goblin_murderlover|goblin_golem",
        10.0, BestiaryBracket.FOUR, 15, 5, 20, 60, 90, 150,
    ),
    TREASURE_HOARDER("Treasure Hoarder", "treasure_hoarder", 25.0, BestiaryBracket.THREE, 15),
    ICE_WALKER("Ice Walker", "ice_walker", 25.0, BestiaryBracket.TWO, 15),
    GOLDEN_GOBLIN("Golden Goblin", "goblin", 1.0, BestiaryBracket.FIVE, 15, 50),
    POWDER_GHAST("Powder Ghast", "powder_ghast", 0.1, BestiaryBracket.ONE, 5),
    STAR_SENTRY("Star Sentry", "crystal_sentry", 8.0, BestiaryBracket.FOUR, 15),
    TRICK_OR_TREATER("Trick Or Treater", "trick_or_treater", 2.0, BestiaryBracket.TWO, 10),
    WITHER_GOURD("Wither Gourd", "wither_gourd", 2.0, BestiaryBracket.TWO, 10),
    PHANTOM_SPIRIT("Phantom Spirit", "phantom_spirit", 2.0, BestiaryBracket.TWO, 10),
    SCARY_JERRY("Scary Jerry", "scary_jerry", 2.0, BestiaryBracket.TWO, 10),
    WRAITH("Wraith", "wraith", 2.0, BestiaryBracket.TWO, 10),
    BATTY_WITCH("Crazy Witch", "batty_witch", 2.0, BestiaryBracket.TWO, 10),
    HEADLESS_HORSEMAN("Headless Horseman", "horseman_horse", 15.0, BestiaryBracket.SEVEN, 20),
    LOST_ADVENTURER("Lost Adventurer", "lost_adventurer", 3.0, BestiaryBracket.SEVEN, 25),
    ZOMBIE_GRUNT("Zombie Grunt", "zombie_grunt", 10.0, BestiaryBracket.THREE, 15),
    ZOMBIE_SOLDIER("Zombie Soldier", "zombie_soldier", 10.0, BestiaryBracket.ONE, 15),
    ZOMBIE_KNIGHT("Zombie Knight", "zombie_knight", 10.0, BestiaryBracket.FIVE, 25),
    SKELETON_GRUNT("Skeleton Grunt", "skeleton_grunt", 10.0, BestiaryBracket.THREE, 15),
    SKELETON_SOLDIER("Skeleton Soldier", "skeleton_soldier", 10.0, BestiaryBracket.ONE, 15),
    SKELETON_MASTER("Skeleton Master", "skeleton_master", 10.0, BestiaryBracket.FOUR, 25),
    SCARED_SKELETON("Scared Skeleton", "scared_skeleton", 10.0, BestiaryBracket.THREE, 15),
    DIAMOND_GUY("Angry Archaeologist", "diamond_guy", 3.0, BestiaryBracket.SEVEN, 25),
    DUNGEON_RESPAWNING_SKELETON("Undead Skeleton", "dungeon_respawning_skeleton", 10.0, BestiaryBracket.FOUR, 25),
    SKELETOR("Skeletor", "skeletor|skeletor_prime", 3.0, BestiaryBracket.FIVE, 25),
    SNIPER_SKELETON("Sniper", "sniper_skeleton", 8.0, BestiaryBracket.THREE, 15),
    CRYPT_SOULEATER("Crypt Souleater", "crypt_souleater", 10.0, BestiaryBracket.FOUR, 25),
    CRYPT_DREADLORD("Crypt Dreadlord", "crypt_dreadlord", 10.0, BestiaryBracket.FOUR, 25),
    CRYPT_TANK_ZOMBIE("Tank Zombie", "crypt_tank_zombie", 8.0, BestiaryBracket.THREE, 15),
    SUPER_TANK_ZOMBIE("Super Tank Zombie", "super_tank_zombie", 8.0, BestiaryBracket.FOUR, 25),
    CRYPT_LURKER("Crypt Lurker", "crypt_lurker", 10.0, BestiaryBracket.FOUR, 25),
    CELLAR_SPIDER("Cellar Spider", "cellar_spider", 4.0, BestiaryBracket.FOUR, 15),
    WATCHER_SUMMON_UNDEAD("Undead", "watcher_summon_undead", 8.0, BestiaryBracket.TWO, 15),
    LONELY_SPIDER("Lonely Spider", "lonely_spider", 1.0, BestiaryBracket.FOUR, 25),
    SHADOW_ASSASSIN("Shadow Assassin", "shadow_assassin", 3.0, BestiaryBracket.SEVEN, 25),
    KING_MIDAS("King Midas", "king_midas", 0.5, BestiaryBracket.SIX, 20),
    SUPER_ARCHER("Super Archer", "super_archer", 4.0, BestiaryBracket.FIVE, 25),
    CRYPT_WITHERSKELETON("Withermancer", "crypt_witherskeleton", 4.0, BestiaryBracket.FOUR, 25),
    ZOMBIE_COMMANDER("Zombie Commander", "zombie_commander", 4.0, BestiaryBracket.FOUR, 20),
    BAT("Bat", "dungeon_secret_bat", 3.0, BestiaryBracket.FOUR, 15),
    FELS("Fels", "tentaclees", 5.0, BestiaryBracket.FIVE, 25),
    GOLEM("Sadan Golem", "sadan_golem", 0.5, BestiaryBracket.FOUR, 15),
    MIMIC("Mimic", "mimic", 0.2, BestiaryBracket.FOUR, 15),
    SKELETON_LORD("Skeleton Lord", "skeleton_lord", 1.0, BestiaryBracket.FIVE, 20),
    TERRACOTTA("Terracotta", "sadan_statue", 25.0, BestiaryBracket.ONE, 15),
    WITHER_GUARD("Wither Guard", "wither_guard", 20.0, BestiaryBracket.FIVE, 25),
    WITHER_HUSK("Wither Husk", "wither_husk", 3.0, BestiaryBracket.FIVE, 25),
    WITHER_MINER("Wither Miner", "wither_miner", 3.0, BestiaryBracket.FOUR, 25),
    ZOMBIE_LORD("Zombie Lord", "zombie_lord", 1.0, BestiaryBracket.FIVE, 20),
    PACK_SPIRIT("Pack Spirit", "pack_spirit", 30.0, BestiaryBracket.TWO, 15),
    HOWLING_SPIRIT("Howling Spirit", "howling_spirit", 15.0, BestiaryBracket.TWO, 15),
    SOUL_OF_THE_ALPHA("Soul Of The Alpha", "soul_of_the_alpha", 3.0, BestiaryBracket.FOUR, 15),
    SLUDGE("Sludge", "sludge", 10.0, BestiaryBracket.THREE, 15),
    TEAM_TREASURITE(
        "Grunt",
        "team_treasurite_grunt|team_treasurite_sebastian|team_treasurite_wendy|team_treasurite_corleone|team_treasurite_viper",
        10.0, BestiaryBracket.THREE, 15,
    ),
    THYST("Thyst", "thyst", 8.0, BestiaryBracket.THREE, 15),
    AUTOMATON("Automaton", "automaton", 10.0, BestiaryBracket.TWO, 15),
    YOG("Yog", "yog", 12.0, BestiaryBracket.THREE, 15),
    WORMS("Worms", "worm|scatha", 1.0, BestiaryBracket.FIVE, 15),
    BUTTERFLY("Butterfly", "butterfly", 0.5, BestiaryBracket.FOUR, 15),
    KEY_GUARDIAN("Key Guardian", "key_guardian", 0.6, BestiaryBracket.SIX, 15),
    BAL("Bal", "bal_boss", 0.7, BestiaryBracket.SIX, 15),
    FARM_CHICKEN("Chicken", "farming_chicken", 8.0, BestiaryBracket.ONE, 5),
    FARM_PIG("Pig", "farming_pig", 8.0, BestiaryBracket.ONE, 5),
    FARM_COW("Cow", "farming_cow", 8.0, BestiaryBracket.ONE, 5),
    FARM_SHEEP("Sheep", "farming_sheep", 8.0, BestiaryBracket.ONE, 5),
    FARM_RABBIT("Rabbit", "farming_rabbit", 8.0, BestiaryBracket.ONE, 5),
    MUSHROOM_COW("Mushroom Cow", "mushroom_cow", 5.0, BestiaryBracket.ONE, 5),
    MINOS_HUNTER("Minos Hunter", "minos_hunter", 1.0, BestiaryBracket.FIVE, 20),
    SIAMESE_LYNX("Siamese Lynx", "siamese_lynx", 1.0, BestiaryBracket.FOUR, 20),
    MINOTAUR("Minotaur", "minotaur", 1.0, BestiaryBracket.FOUR, 20),
    GAIA_CONSTRUCT("Gaia Construct", "gaia_construct", 1.0, BestiaryBracket.FOUR, 20),
    MINOS_CHAMPION("Minos Champion", "minos_champion", 0.5, BestiaryBracket.FIVE, 20),
    MINOS_INQUISITOR("Minos Inquisitor", "minos_inquisitor", 0.1, BestiaryBracket.SEVEN, 20),
    GREEN_JERRY("Green Jerry", "mayor_jerry_green", 0.1, BestiaryBracket.FOUR, 10),
    BLUE_JERRY("Blue Jerry", "mayor_jerry_blue", 0.4, BestiaryBracket.FIVE, 10),
    PURPLE_JERRY("Purple Jerry", "mayor_jerry_purple", 0.2, BestiaryBracket.SIX, 10),
    GOLDEN_JERRY("Golden Jerry", "mayor_jerry_golden", 0.1, BestiaryBracket.SEVEN, 10),
    KUUDRA_FOLLOWER("Kuudra Follower", "kuudra_follower", 4.0, BestiaryBracket.TWO, 20),
    INFERNO_MAGMA_CUBE("Inferno Magma Cube", "inferno_magma_cube", 4.0, BestiaryBracket.THREE, 20),
    KUUDRA_LANDMINE("Kuudra Landmine", "kuudra_landmine", 4.0, BestiaryBracket.THREE, 20),
    KUUDRA_BERSERKER("Kuudra Berserker", "kuudra_berserker", 4.0, BestiaryBracket.THREE, 20),
    BLIGHT("Blight", "blight", 4.0, BestiaryBracket.THREE, 20),
    KUUDRA_KNOCKER("Kuudra Knocker", "kuudra_knocker", 4.0, BestiaryBracket.THREE, 20),
    WANDERING_BLAZE("Wandering Blaze", "wandering_blaze", 4.0, BestiaryBracket.FOUR, 20),
    DROPSHIP("Dropship", "dropship", 2.0, BestiaryBracket.THREE, 10),
    WITHER_SENTRY("Wither Sentry", "wither_sentry", 3.0, BestiaryBracket.FOUR, 10),
    BLAZING_GOLEM("Blazing Golem", "blazing_golem", 3.0, BestiaryBracket.THREE, 10),
    EXPLOSIVE_IMP("Explosive Imp", "explosive_imp", 1.0, BestiaryBracket.FOUR, 20),
    KUUDRA_SLASHER("Kuudra Slasher", "kuudra_slasher", 2.0, BestiaryBracket.FIVE, 10),
    MAGMA_FOLLOWER("Magma Follower", "magma_follower", 2.0, BestiaryBracket.FIVE, 10),
    SQUID("Squid", "pond_squid", 2.0, BestiaryBracket.TWO, 15, 1),
    NIGHT_SQUID("Night Squid", "night_squid", 4.0, BestiaryBracket.FOUR, 15),
    SEA_WALKER("Sea Walker", "sea_walker", 2.0, BestiaryBracket.THREE, 15),
    SEA_GUARDIAN("Sea Guardian", "sea_guardian", 2.0, BestiaryBracket.THREE, 15),
    SEA_WITCH("Sea Witch", "sea_witch", 2.0, BestiaryBracket.THREE, 15),
    SEA_ARCHER("Sea Archer", "sea_archer", 2.0, BestiaryBracket.THREE, 15),
    RIDER_OF_THE_DEEP("Rider of the Deep", "zombie_deep|chicken_deep", 2.0, BestiaryBracket.THREE, 15),
    CATFISH("Catfish", "catfish", 2.0, BestiaryBracket.FOUR, 15),
    CARROT_KING("Carrot King", "carrot_king", 1.0, BestiaryBracket.FIVE, 15),
    SEA_LEECH("Sea Leech", "sea_leech", 2.0, BestiaryBracket.FOUR, 15),
    GUARDIAN_DEFENDER("Guardian Defender", "guardian_defender", 2.0, BestiaryBracket.FOUR, 15),
    DEEP_SEA_PROTECTOR("Deep Sea Protector", "deap_sea_protector", 2.0, BestiaryBracket.FOUR, 15),
    WATER_HYDRA("Water Hydra", "water_hydra", 2.0, BestiaryBracket.FIVE, 15),
    SEA_EMPEROR("Sea Emperor", "skeleton_emperor|guardian_emperor", 0.4, BestiaryBracket.SEVEN, 15),
    OASIS_RABBIT("Oasis Rabbit", "oasis_rabbit", 4.0, BestiaryBracket.FOUR, 10),
    OASIS_SHEEP("Oasis Sheep", "oasis_sheep", 4.0, BestiaryBracket.FOUR, 10),
    WATER_WORM("Water Worm", "water_worm", 3.0, BestiaryBracket.FOUR, 15),
    POISONED_WATER_WORM("Poisoned Water Worm", "poisoned_water_worm", 3.0, BestiaryBracket.FOUR, 15),
    ZOMBIE_MINER("Zombie Miner", "zombie_miner", 0.5, BestiaryBracket.SIX, 15),
    SCARECROW("Scarecrow", "scarecrow", 1.0, BestiaryBracket.THREE, 15),
    NIGHTMARE("Nightmare", "nightmare", 1.0, BestiaryBracket.FOUR, 15),
    WEREWOLF("Werewolf", "werewolf", 0.5, BestiaryBracket.FOUR, 15),
    PHANTOM_FISHERMAN("Phantom Fisherman", "phantom_fisherman", 0.25, BestiaryBracket.SIX, 15),
    GRIM_REAPER("Grim Reaper", "grim_reaper", 0.25, BestiaryBracket.SEVEN, 15),
    FROZEN_STEVE("Frozen Steve", "frozen_steve", 2.5, BestiaryBracket.THREE, 15),
    FROSTY_SNOWMAN("Frosty the Snowman", "frosty_the_snowman", 2.0, BestiaryBracket.THREE, 15),
    GRINCH("Grinch", "grinch", 1.5, BestiaryBracket.SIX, 15),
    YETI("Yeti", "yeti", 0.5, BestiaryBracket.SIX, 15),
    NUTCRACKER("Nutcracker", "nutcracker", 1.0, BestiaryBracket.FIVE, 15),
    NURSE_SHARK("Nurse Shark", "nurse_shark", 3.0, BestiaryBracket.THREE, 15),
    BLUE_SHARK("Blue Shark", "blue_shark", 2.0, BestiaryBracket.FOUR, 15),
    TIGER_SHARK("Tiger Shark", "tiger_shark", 1.0, BestiaryBracket.FOUR, 15),
    GREAT_WHITE_SHARK("Great White Shark", "great_white_shark", 0.25, BestiaryBracket.FIVE, 15),
    PLHLEGBLAST("Plhlegblast", "pond_squid", 0.025, BestiaryBracket.SEVEN, 5, 300),
    MAGMA_SLUG("Magma Slug", "magma_slug", 1.0, BestiaryBracket.TWO, 15),
    MOOGMA("Moogma", "moogma", 1.0, BestiaryBracket.THREE, 15),
    LAVA_LEECH("Lava Leech", "lava_leech", 1.0, BestiaryBracket.THREE, 15),
    PYROCLASTIC_WORM("Pyroclastic Worm", "pyroclastic_worm", 1.0, BestiaryBracket.THREE, 15),
    LAVA_FLAME("Lava Flame", "lava_flame", 1.0, BestiaryBracket.FOUR, 15),
    FIRE_EEL("Fire Eel", "fire_eel", 0.5, BestiaryBracket.FOUR, 15),
    TAURUS("Taurus", "pig_rider", 0.5, BestiaryBracket.FOUR, 15),
    THUNDER("Thunder", "thunder", 0.5, BestiaryBracket.FIVE, 15),
    JAWBUS("Lord Jawbus", "lord_jawbus", 0.25, BestiaryBracket.SIX, 15),
    FLAMING_WORM("Flaming Worm", "flaming_worm", 1.0, BestiaryBracket.THREE, 15),
    LAVA_BLAZE("Lava Blaze", "lava_blaze", 1.0, BestiaryBracket.FOUR, 15),
    LAVA_PIGMAN("Lava Pigman", "lava_pigman", 1.0, BestiaryBracket.FOUR, 15),
    AGARIMOO("Agarimoo", "agarimoo", 0.5, BestiaryBracket.THREE, 15),
    REINDRAKE("Reindrake", "reindrake", 0.25, BestiaryBracket.SEVEN, 15),
    PEST_MOSQUITO("Mosquito", "pest_mosquito", 1.0, BestiaryBracket.SIX, 15),
    PEST_RAT("Rat", "pest_rat", 1.0, BestiaryBracket.SIX, 15),
    PEST_SLUG("Slug", "pest_slug", 1.0, BestiaryBracket.SIX, 15),
    PEST_WORM("Worm", "pest_worm", 1.0, BestiaryBracket.SIX, 15),
    PEST_BEETLE("Beetle", "pest_beetle", 1.0, BestiaryBracket.SIX, 15),
    PEST_FLY("Fly", "pest_fly", 1.0, BestiaryBracket.SIX, 15),
    PEST_MOTH("Moth", "pest_moth", 1.0, BestiaryBracket.SIX, 15),
    PEST_MITE("Mite", "pest_mite", 1.0, BestiaryBracket.SIX, 15),
    PEST_CRICKET("Cricket", "pest_cricket", 1.0, BestiaryBracket.SIX, 15),
    PEST_LOCUST("Locust", "pest_locust", 1.0, BestiaryBracket.SIX, 15),
    GLACITE_BOWMAN("Glacite Bowman", "glacite_bowman", 0.5, BestiaryBracket.FOUR, 15),
    GLACITE_CAVER("Glacite Caver", "glacite_caver", 0.6, BestiaryBracket.FOUR, 15),
    GLACITE_MAGE("Glacite Mage", "glacite_mage", 0.6, BestiaryBracket.FOUR, 15),
    GLACITE_MUTT("Glacite Mutt", "glacite_mutt", 0.5, BestiaryBracket.FOUR, 15),
    ;

    private val apiId: String
    private val apiIds: Array<String>?

    init {
        if (apiId.contains("|")) {
            val parts = apiId.split("|").toTypedArray()
            this.apiId = parts[0]
            apiIds = parts
        } else {
            this.apiId = apiId
            apiIds = null
        }
    }

    override fun toString(): String {
        val builder = StringBuilder().append(displayName).append(" - ")
        val ids = apiIds ?: return builder.append(apiId).toString()
        return builder.append(ids.contentToString()).toString()
    }

    override fun getSortWeight(): Double = sortWeight

    override fun getDisplayName(): String = displayName

    override fun getApiId(): String = apiId

    fun getBracket(): BestiaryBracket = bracket

    fun getMaxTier(): Int = maxTier

    /** The mob levels this entry covers (OpenExtras's field name). */
    fun getIslandIds(): IntArray = islandIds

    companion object {
        @JvmStatic
        fun fromNameFuzzy(text: String): BestiaryMob? = NamedEnum.findClosestMatch(entries.toTypedArray(), text)

        @JvmStatic
        fun fromApiId(text: String): BestiaryMob? = fromApiId(text, 0)

        /** The entry for an API id at mob [level] (0: any level); a level-50 goblin is the Golden Goblin. */
        @JvmStatic
        fun fromApiId(text: String, level: Int): BestiaryMob? {
            if (text == "goblin" && level == 50) return GOLDEN_GOBLIN
            for (mob in entries) {
                val ids = mob.apiIds ?: arrayOf(mob.apiId)
                for (id in ids) {
                    if (text != id) continue
                    if (level == 0 || mob.islandIds.isEmpty()) return mob
                    if (mob.islandIds.contains(level)) return mob
                }
            }
            return null
        }
    }
}
