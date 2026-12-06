package dev.cd.openextras_reborn.skyblock.skills.fishing

import dev.cd.openextras_reborn.common.tracker.SeaCreatureTracker
import dev.cd.openextras_reborn.common.tracker.TrophyFish
import dev.cd.openextras_reborn.common.tracker.TrophyFishTracker
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.DataFileManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerItemsEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandEquipEvent
import dev.cd.openextras_reborn.event.entity.EntitiesDestroyedEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.EntityJoinWorldEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.SlowTickListener
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.AbstractSkullBlock
import java.awt.Color

/**
 * Fishing: sea creature and trophy fish counting, the trophy fish menu read into the tracker,
 * the Crimson Isle's slugfish timer over the hook, thunder charge boxes and the Golden Fish.
 *
 * Ported from OpenExtras skyblock.skills.fishing.FishingFeatures.
 */
object FishingFeatures : ChatListener, SlowTickListener {
    /** Each sea creature's catch message → its index in the fishing tracker. */
    val SEA_CREATURE_MESSAGES: Map<String, Int> = hashMapOf(
        "A Squid appeared." to 0,
        "Pitch darkness reveals a Night Squid." to 0,
        "You caught a Sea Walker." to 1,
        "You stumbled upon a Sea Guardian." to 2,
        "It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!" to 3,
        "You reeled in a Sea Archer." to 4,
        "The Rider of the Deep has emerged." to 5,
        "Huh? A Catfish!" to 6,
        "Gross! A Sea Leech!" to 7,
        "You've discovered a Guardian Defender of the sea." to 8,
        "You have awoken the Deep Sea Protector, prepare for a battle!" to 9,
        "The Water Hydra has come to test your strength." to 10,
        "The Sea Emperor arises from the depths." to 11,
        "A tiny fin emerges from the water, you've caught a Nurse Shark." to 12,
        "You spot a fin as blue as the water it came from, it's a Blue Shark." to 13,
        "A striped beast bounds from the depths, the wild Tiger Shark!" to 14,
        "Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!" to 15,
        "Frozen Steve fell into the pond long ago, never to resurface...until now!" to 16,
        "It's a snowman! He looks harmless" to 17,
        "The Grinch stole Jerry's Gifts...get them back!" to 18,
        "What is this creature!?" to 19,
        "Phew! It's only a Scarecrow." to 20,
        "You hear trotting from beneath the waves, you caught a Nightmare." to 21,
        "It must be a full moon, a Werewolf appears." to 22,
        "The spirit of a long lost Phantom Fisher has come to haunt you." to 23,
        "This can't be! The manifestation of death himself!" to 24,
        "A Water Worm surfaces!" to 25,
        "A Poisoned Worm surfaces!" to 26,
        "A flaming worm surfaces from the depths!" to 27,
        "A Lava Blaze has surfaced from the depths!" to 28,
        "A Lava Pigman arose from the depths!" to 29,
        "A Zombie Miner surfaces!" to 30,
        "From beneath the lava appears a Magma Slug." to 31,
        "You hear a faint Moo from the lava... A Moogma appears." to 32,
        "A small but fearsome Lava Leech emerges." to 33,
        "You feel the heat radiating as a Pyroclastic Worm surfaces." to 34,
        "A Lava Flame flies out from beneath the lava." to 35,
        "A Fire Eel slithers out from the depths." to 36,
        "Taurus and his steed emerge." to 37,
        "You hear a massive rumble as Thunder emerges." to 38,
        "You have angered a legendary creature... Lord Jawbus has arrived" to 39,
        "You found a forgotten Nutcracker laying beneath the ice." to 40,
        "A Reindrake forms from the depths." to 41,
    )

    private val TROPHY_FISH_PATTERN = Regex("TROPHY FISH! You caught an? (?<type>[\\w\\s-]+) (?<tier>BRONZE|SILVER|GOLD|DIAMOND)\\.")
    private val TROPHY_TIER_PATTERN = Regex("(?<tier>Diamond|Gold|Silver|Bronze) (?<found>[✖✔])")
    private const val THUNDER_CHARGE_TEXTURE =
        "ewogICJ0aW1lc3RhbXAiIDogMTY0MzUwNDM3MjI1NiwKICAicHJvZmlsZUlkIiA6ICI2MzMyMDgwZTY3YTI0Y2MxYjE3ZGJhNzZmM2MwMGYxZCIsCiAgInByb2ZpbGVOYW1lIiA6ICJUZWFtSHlkcmEiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2IzMzI4ZDNlOWQ3MTA0MjAzMjI1NTViMTcyMzkzMDdmMTIyNzBhZGY4MWJmNjNhZmM1MGZhYTA0YjVjMDZlMSIsCiAgICAgICJtZXRhZGF0YSIgOiB7CiAgICAgICAgIm1vZGVsIiA6ICJzbGltIgogICAgICB9CiAgICB9CiAgfQp9"

    private val hookCastTimes = HashMap<FishingHook, Long>()
    private val hooksById = HashMap<Int, FishingHook>()
    private val thunderChargeStands = HashSet<ArmorStand>()
    private var newDiscovery = false

    fun init() {
        FishingCounterHud()
        PetMilestonesHud()
        FishingUtilitiesHud()
        TrophyFishHud()
        ChatDispatcher.register(this)
        TickDispatcher.register(this)
    }

    private fun legacyPos(x: Double, y: Double, z: Double) = BlockPos.containing(x, y + 0.5, z)

    /** The Trophy Fishing menu: each fish's tiers found (✔) or not (✖) into the tracker. */
    @SubscribeEvent
    fun onContainerItems(event: ContainerItemsEvent) {
        if (!LocationTracker.onSkyblock || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        val screen = event.screen as? ContainerScreen ?: return
        val name = screen.title.string
        try {
            if (!name.contains("Trophy Fishing") || name.contains("Reward")) return
            for (i in 1..3) {
                for (j in 1..7) {
                    val index = i * 9 + j
                    if (index >= event.items.size) break
                    val stack = event.items[index]
                    if (stack.isEmpty || (stack.item as? BlockItem)?.block !is AbstractSkullBlock) continue
                    val fish = TrophyFish.fromCatchName(Utils.stripFormatting(stack.hoverName.legacyText)) ?: continue
                    for (line in Utils.getLore(stack)) {
                        val match = TROPHY_TIER_PATTERN.find(Utils.stripFormatting(line)) ?: continue
                        val tier = TrophyFish.tierIndex(match.groups["tier"]!!.value.uppercase())
                        val found = match.groups["found"]!!.value == "✔"
                        val wasCaught = fish.caught[tier]
                        fish.caught[tier] = found
                        if (found && !wasCaught) {
                            if (fish.count[tier] == 0) fish.count[tier] = 1
                        } else if (!found) {
                            fish.count[tier] = 0
                        }
                    }
                }
            }
            DataFileManager.save(TrophyFishTracker)
            TrophyFish.sortList()
        } catch (_: Exception) {
        }
    }

    /** Seconds since each of the player's hooks landed (magenta past 20), and thunder charge boxes. */
    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        if (mc.player == null || mc.level == null || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        if (OerConfig.showSlugfishTimer) {
            val now = System.currentTimeMillis()
            for ((hook, time) in hookCastTimes) {
                if (hook.isRemoved) continue
                val elapsed = now - time
                RenderUtils.drawWorldTextWithShadow(
                    hook.x, hook.y + 0.5, hook.z,
                    Utils.truncateOrPadZeros("${maxOf(elapsed, 0L) / 1000.0}", 4) + "s",
                    if (elapsed > 20000L) Color.magenta else Color.green,
                )
            }
        }
        if (OerConfig.showThunderCharges) {
            for (stand in thunderChargeStands) {
                if (!stand.isRemoved) RenderUtils.drawFilledBlock(legacyPos(stand.x, stand.y, stand.z), OerConfig.thunderChargeOutlineColor)
            }
        }
    }

    @SubscribeEvent
    fun onEntitiesDestroyed(event: EntitiesDestroyedEvent) {
        if (!LocationTracker.onSkyblock || !OerConfig.showSlugfishTimer || LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE) return
        for (id in event.entityIds) {
            hooksById.remove(id)?.let { hookCastTimes.remove(it) }
        }
    }

    @SubscribeEvent
    fun onArmorStandEquip(event: ArmorStandEquipEvent) {
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE || !OerConfig.showThunderCharges) return
        if ((event.slot == 4 || event.slot == 0) && event.skullTexture == THUNDER_CHARGE_TEXTURE) thunderChargeStands.add(event.armorStand)
    }

    /**
     * The player's own hooks on the Crimson Isle are timed; casting a real fishing rod (not the
     * Soul Whip or Grappling Hook) keeps the Golden Fish timers going.
     */
    @SubscribeEvent
    fun onEntityJoinWorld(event: EntityJoinWorldEvent) {
        val mc = Minecraft.getInstance()
        val player = mc.player
        if (event.entity === player) {
            hookCastTimes.clear()
            hooksById.clear()
            FishingUtilitiesHud.goldenFishActive = false
            thunderChargeStands.clear()
        }
        if (!LocationTracker.onSkyblock || (!OerConfig.showSlugfishTimer && !OerConfig.showGoldenFishTimer)) return
        val hook = event.entity as? FishingHook ?: return
        if (LocationTracker.currentIsland != SkyblockIsland.CRIMSON_ISLE || player == null || hook.owner !== player) return
        hookCastTimes[hook] = System.currentTimeMillis()
        hooksById[hook.id] = hook
        val held = player.mainHandItem
        if (held.isEmpty || !held.`is`(Items.FISHING_ROD)) return
        val id = Utils.getSkyblockId(held)
        if (id.isEmpty() || id == "SOUL_WHIP" || id == "GRAPPLING_HOOK") return
        val now = System.currentTimeMillis()
        FishingUtilitiesHud.lastRodCastTime = now
        FishingUtilitiesHud.castWarned = false
        if (!FishingUtilitiesHud.goldenFishActive) {
            FishingUtilitiesHud.goldenFishActive = true
            FishingUtilitiesHud.nextGoldenFishSpawn = now + 900000L
        }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        SEA_CREATURE_MESSAGES[cleanText]?.let { SeaCreatureTracker.addCatch(it) }
        if (cleanText.contains("NEW DISCOVERY")) newDiscovery = true
        if (cleanText == "The Golden Fish swims back beneath the lava...") FishingUtilitiesHud.goldenFishActive = false
        if (cleanText == "You spot a Golden Fish surface from beneath the lava!" && OerConfig.goldenFishNotification) {
            HudManager.showWarningTitle("Golden Fish!", 2)
        }
        val match = TROPHY_FISH_PATTERN.find(cleanText) ?: return
        val fish = TrophyFish.fromCatchName(match.groups["type"]!!.value) ?: return
        if (fish == TrophyFish.GOLDEN_FISH) FishingUtilitiesHud.goldenFishActive = false
        val tier = match.groups["tier"]!!.value
        fish.addCatch(tier)
        fish.markCaught(tier)
        hookCastTimes.keys.removeIf { hook ->
            hook.isRemoved.also { if (it) hooksById.remove(hook.id) }
        }
        if (newDiscovery && OerConfig.copyRareFishes == 1) Utils.copyToClipboard(cleanText, "Copied NEW Trophy Fish to Clipboard!")
        newDiscovery = false
        if (OerConfig.copyRareFishes >= 2 && TrophyFish.tierIndex(tier) >= OerConfig.copyRareFishes - 2) {
            Utils.copyToClipboard(cleanText, "Copied Rare Trophy Fish to Clipboard!")
        }
        DataFileManager.save(TrophyFishTracker)
        TrophyFish.sortList()
    }

    override fun onTick() {
        thunderChargeStands.removeIf { it.isRemoved }
    }
}
