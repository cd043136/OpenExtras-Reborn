package dev.cd.openextras_reborn.skyblock.misc

import com.google.gson.JsonArray
import dev.cd.openextras_reborn.common.data.ChatUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.RenderUtils
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.config.core.ConfigManager
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandEquipEvent
import dev.cd.openextras_reborn.event.entity.ArmorStandRenameEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.service.CachedData
import dev.cd.openextras_reborn.skyblock.hud.HudElement
import dev.cd.openextras_reborn.skyblock.hud.HudRenderable
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import dev.cd.openextras_reborn.skyblock.hud.dispatch.TickDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.hud.listener.TickListener
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.util.regex.Pattern

/**
 * The Century Cake buffs. A buff is matched in text by [tooltipName] (Speed's is "speed", not
 * "walk_speed") and in the profile API by [apiName]; each lasts 48 hours.
 *
 * Ported from OpenExtras skyblock.misc.CenturyCakeBuff.
 */
enum class CenturyCakeBuff(apiSuffix: String, private val tooltipName: String = apiSuffix) {
    SPEED("walk_speed", "speed"),
    STRENGTH("strength"),
    DEFENSE("defense"),
    FARMING_FORTUNE("farming_fortune"),
    FEROCITY("ferocity"),
    PET_LUCK("pet_luck"),
    HEALTH("health"),
    SEA_CREATURES("sea_creature_chance"),
    MAGIC_FIND("magic_find"),
    INTELLIGENCE("intelligence"),
    MINING_FORTUNE("mining_fortune"),
    FORAGING_FORTUNE("foraging_fortune"),
    ;

    val apiName = "cake_$apiSuffix"
    var expire = -1L

    fun refreshExpiry() {
        expire = System.currentTimeMillis() + 172800000L
    }

    companion object {
        fun byApiName(key: String): CenturyCakeBuff? = entries.firstOrNull { it.apiName == key }

        /** The buff [text] names, eaten just now. */
        fun markEaten(text: String) {
            val lower = text.lowercase()
            entries.firstOrNull { lower.contains(it.tooltipName) }?.refreshExpiry()
        }

        /** The profile's `temp_stat_buffs`: each cake buff's expiry time (with Century Cake Text). */
        fun updateFromProfile(tempStatBuffs: JsonArray) {
            if (!OerConfig.centuryCakeText) return
            try {
                for (element in tempStatBuffs) {
                    if (element.isJsonNull) continue
                    val json = element.asJsonObject
                    val buff = byApiName(json.get("key").asString) ?: continue
                    buff.expire = json.get("expire_at").asLong
                }
            } catch (_: Exception) {
            }
        }
    }
}

/**
 * Power orbs and flares by the name their armour stand shows. Later entries beat earlier ones;
 * flares never match a name.
 *
 * Ported from OpenExtras skyblock.misc.PowerOrb.
 */
enum class PowerOrb(val displayName: String, val isFlare: Boolean = false) {
    RADIANT("Radiant"),
    MANA_FLUX("Mana Flux"),
    WARNING_FLARE("", true),
    OVERFLUX("Overflux"),
    ALERT_FLARE("", true),
    PLASMAFLUX("Plasmaflux"),
    SOS_FLARE("", true),
    ;

    val range: Int get() = if (isFlare) 8 else if (this == PLASMAFLUX) 20 else 18
    val rangeSq: Int get() = range * range

    fun isBetterThan(other: PowerOrb) = ordinal > other.ordinal

    companion object {
        /** The orb in range the player benefits from, and its seconds left. */
        var activeOrb: Pair<PowerOrb, Int>? = null

        fun fromName(text: String): PowerOrb? = entries.firstOrNull { !it.isFlare && text.contains(it.displayName) }
    }
}

/**
 * Century Cake Text (the time left above each cake on the private island, from the cake stands'
 * skull textures) and the power orb in range (with Floor Seven Title Alerts, announced in chat as
 * it changes). Creates the cake, cookie, selected arrow and pelt HUDs.
 *
 * Ported from OpenExtras skyblock.misc.CakeAndOrbTracker and CakeBuffTextures.
 */
object CakeAndOrbTracker : ChatListener {
    private val cakeStands = HashMap<CenturyCakeBuff, ArmorStand>()
    private val orbStands = HashMap<ArmorStand, Pair<PowerOrb, Int>>()

    fun init() {
        CakeTimerHud()
        SelectedArrowHud()
        CookieTimerHud()
        PeltHud()
        ChatDispatcher.register(this)
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (!containsColon && cleanText.contains("Sending to server")) {
            cakeStands.clear()
            orbStands.clear()
        }
    }

    /** The highest live stand wearing a cake's head marks that cake. */
    @SubscribeEvent
    fun onArmorStandEquip(event: ArmorStandEquipEvent) {
        if (!OerConfig.centuryCakeText || event.skullTexture.isEmpty() || event.slot != 4) return
        val buff = CAKE_TEXTURES[event.skullTexture] ?: return
        val cakeStand = cakeStands[buff]
        if (cakeStand == null || cakeStand.isRemoved || event.armorStand.y > cakeStand.y) cakeStands[buff] = event.armorStand
    }

    @SubscribeEvent
    fun onArmorStandRename(event: ArmorStandRenameEvent) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        if (mc.level == null || !OerConfig.floorSevenTitleAlerts) return
        val orb = PowerOrb.fromName(event.newName) ?: return
        val matcher = Pattern.compile(orb.displayName + " (?<seconds>\\d+)s").matcher(Utils.stripFormatting(event.newName))
        if (!matcher.find()) return
        val seconds = matcher.group("seconds").toInt()
        if (seconds == 0) {
            if (orbStands.remove(event.armorStand) != null) ChatUtils.addMessage("removed deployable")
        } else {
            orbStands[event.armorStand] = orb to seconds
        }
        // 1.8.9 measured to the corner of the player's block.
        val pos = player.blockPosition()
        val corner = Vec3(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble())
        var best: Pair<PowerOrb, Int>? = null
        for ((stand, value) in orbStands) {
            val (first, left) = value
            if (stand.isRemoved || stand.distanceToSqr(corner) > first.rangeSq + 5 || left < 1) continue
            val current = best
            best = when {
                current == null -> value
                // Compares with the renamed stand's seconds, as OpenExtras did.
                current.first == first -> if (current.second > seconds) current else value
                current.first.isBetterThan(first) -> current
                else -> value
            }
        }
        if (best == null) {
            PowerOrb.activeOrb = null
            ChatUtils.addMessage("switched effect: null")
        } else {
            if (PowerOrb.activeOrb != best) ChatUtils.addMessage("switched effect: " + best.first)
            PowerOrb.activeOrb = best
        }
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val mc = Minecraft.getInstance()
        if (mc.player == null || mc.level == null || !LocationTracker.onSkyblock) return
        if (LocationTracker.currentIsland != SkyblockIsland.PRIVATE_ISLAND || !OerConfig.centuryCakeText) return
        val now = System.currentTimeMillis()
        cakeStands.forEach { (buff, stand) ->
            if (stand.isRemoved) return@forEach
            val left = buff.expire - now
            val text = if (buff.expire == -1L || left < 0L) "§aReady!" else "§e" + HudRenderable.formatDurationSeconds(left / 1000L)
            RenderUtils.drawWorldTextWithShadow(stand.x, stand.y + 2.0, stand.z, text, Color.green)
        }
    }

    /** Each cake's head texture. */
    private val CAKE_TEXTURES = mapOf(
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2MzE4Mzk3NiwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjVkOTI0M2M2MWUyYzNlMWUwZjk5MzE4NDNjYWRiZDBkZmY0YTY0NjIyNWVmNTRjNTU3OTc5Y2YzOWJiMjA1NyIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.PET_LUCK,
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2MjkxNzQ0MCwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTEyYTI4ZTY5ZGE1ZTQzY2U4ZmRlY2M2YTgyM2M5MmZmZjg0NzE5ZTAxNDdjYWFjNzFjNWM4ZDk5ZGE1NzgxYyIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.SEA_CREATURES,
        "ewogICJ0aW1lc3RhbXAiIDogMTY0Nzk1NDY0ODIwMCwKICAicHJvZmlsZUlkIiA6ICI4Zjk3NzhmNWVhMTY0MDVmOWEwMDM0YjU4YjljMWM2MCIsCiAgInByb2ZpbGVOYW1lIiA6ICJ1bm5hbWVkYXV0aG9yIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2JhMGE1YjUxMGE4ZDgyNGZmNDkxMGNhNWIyNjk4YWEzZDAzMGY4Mzc4MTBlOGQ3ZjBiYmNhOGNmMDZjZTIwMjMiCiAgICB9CiAgfQp9" to CenturyCakeBuff.FORAGING_FORTUNE,
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2Mjk0MTc3MCwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjQ1OTI3NDZjYzM1NjcyZWUyOWJiM2ExNTNkNzRmN2E1ZDBlNWZlODYxMjcyOWEzNGZhZDI1MmZlNzkwNDI4MyIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.MAGIC_FIND,
        "ewogICJ0aW1lc3RhbXAiIDogMTY0Nzk1NDY2NDEyNywKICAicHJvZmlsZUlkIiA6ICI1MTY4ZjZlMjIyM2E0Y2FjYjdiN2QyZjYyZWMxZGFhOSIsCiAgInByb2ZpbGVOYW1lIiA6ICJkZWZfbm90X2FzaCIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9mYjdjZmJiNmFmNzAwZTQ5YmZkYjYwMjM2OTIwYzUyMjA4NGJiODA4YWI2MTI0NzRmYjFmODNlYTQxMGQ1NDg0IgogICAgfQogIH0KfQ" to CenturyCakeBuff.MINING_FORTUNE,
        "ewogICJ0aW1lc3RhbXAiIDogMTY0Nzk1NDY4MzMwMCwKICAicHJvZmlsZUlkIiA6ICJlMmVkYTM1YjMzZGU0M2UxOTVhZmRkNDgxNzQ4ZDlhOSIsCiAgInByb2ZpbGVOYW1lIiA6ICJDaGFsa19SaWNlR0kiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjIzN2NkZmQ3ZDNmMjBlMGY1YjY5N2EyMGM4NTMyNGZiYjdiY2Q0MDllNjUzMzM3Y2NkNWE5Y2U4Y2NhZmMxZCIKICAgIH0KICB9Cn0" to CenturyCakeBuff.FARMING_FORTUNE,
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2MzA2OTkwNywKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTI1NTg4OTk5YjY3NGIzOTlhMTk4MGEyNWQ5Y2EzMjM2MzlkMDMzZTNmODUwNDBjMWRlN2ZmYjQyOGJjYTA5NSIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.SPEED,
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzljMjhkYTAxZTAxMjg4MGVhY2MzYWIxZDM0ZDkxNDUzNTdkMmUyZDQ2ZDQyYWEzYjU5ZWRiOTFiMWY3YmQ2ZCJ9fX0=" to CenturyCakeBuff.HEALTH,
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2MzAxNjEwOSwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmE3YmZhODBhODVlNzA3ZWVkZjk0NWI4ODkwNTk0MmY1Zjc3OTVlYTUyNjRkNjkyYTIyZTcwN2ZjNTc3YTg4YiIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.DEFENSE,
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2Y1MGFhM2U3MjI5MjQ3YWE1OTgyNDljODNhZWM0NjJhYjE2NTQ4NjVlMjAxZTY5MjVmNTVmNWRkMzY0M2VjYSJ9fX0=" to CenturyCakeBuff.INTELLIGENCE,
        "ewogICJ0aW1lc3RhbXAiIDogMTYwNDQ2MzA0MzI2NywKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjU4Y2QyNzUwODg0NDcxYzA4MzYzNDMzNDNlYzZlMTg4MjI5ZGEwNTRlZjM2NzEwMTNhZThkNDNkNmIwMjU0OCIKICAgIH0KICB9Cn0=" to CenturyCakeBuff.FEROCITY,
        "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTQwOWJkOTYwN2Y0YzFkNjk0ZjYyNTNjOGI2NzFkMDkyZjhiMTZjYTdmNjZlYmZkNjdlZjlkODY0MDI0Nzc0YiJ9fX0=" to CenturyCakeBuff.STRENGTH,
    )
}

/**
 * Selected Arrow: the arrow type picked in the quiver (red at 64 or fewer), with the count left.
 *
 * Ported from OpenExtras skyblock.misc.SelectedArrowHud.
 */
class SelectedArrowHud : HudElement("Selected Arrow", 0.8f, 0.95f), ChatListener, TickListener {
    private var displayText = ""
    private var arrowCount = 0
    private var arrowCountText = "0"

    init {
        ChatDispatcher.register(this)
        TickDispatcher.register(this)
    }

    override fun getHeight() = 20
    override fun getWidth() = 120
    override fun isEnabled() = OerConfig.showSelectedArrow

    override fun render() {
        currentRow = 0
        renderItemStack(ICON)
        val count = if (OerConfig.showSelectedArrowCount) "§d$arrowCountText§ax §r" else ""
        drawStyledString(count + displayText, 20, HudManager.font.lineHeight / 2, 61680)
    }

    override fun renderPreview() = render()

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon) return
        val matcher = SELECTED_ARROW_PATTERN.matcher(formattedText)
        if (!matcher.find()) return
        OerConfig.selectedArrow = matcher.group("name").replace("§", "&")
        ConfigManager.save()
        selectedArrowName = arrowId()
        if (OerConfig.showSelectedArrowCount) {
            arrowCountText = HudRenderable.NUMBER_FORMAT.format(CachedData.quiverArrows.getOrDefault(selectedArrowName, 0))
        }
    }

    override fun onTick() {
        if (OerConfig.showSelectedArrow) {
            displayText = OerConfig.selectedArrow.replace("&", "§")
            if (arrowCount <= 64) displayText = "§c" + Utils.stripFormatting(displayText)
        }
        if (OerConfig.showSelectedArrowCount) {
            if (selectedArrowName.isEmpty()) selectedArrowName = arrowId()
            arrowCount = CachedData.quiverArrows.getOrDefault(selectedArrowName, 0)
            arrowCountText = HudRenderable.NUMBER_FORMAT.format(arrowCount.toLong())
        }
    }

    companion object {
        private val SELECTED_ARROW_PATTERN: Pattern =
            Pattern.compile("You set your selected arrow type to §r(?<name>§[0-9a-f].*)§r§a!")
        private val ICON by lazy { ItemStack(Items.ARROW) }

        /** The selected arrow's Skyblock id, Flint Arrow and None counting as plain arrows. */
        var selectedArrowName = ""

        private fun arrowId(): String {
            val id = Utils.stripFormatting(OerConfig.selectedArrow.replace("&", "§")).uppercase().replace("-", " ").replace(" ", "_")
            return if (id == "FLINT_ARROW" || id == "NONE") "ARROW" else id
        }
    }
}
