package dev.cd.openextras_reborn.skyblock.hud

import com.google.gson.JsonObject
import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.skyblock.hud.dispatch.HudManager
import net.minecraft.client.Minecraft
import java.util.Objects

/**
 * A movable HUD element: a name, a position as a fraction of the screen, a scale, a text style and
 * an alignment. Creating one by name registers it with [HudManager], which hands it the saved
 * settings of the element with that name.
 *
 * Ported from OpenExtras skyblock.hud.HudElement.
 */
abstract class HudElement : HudRenderable {
    val name: String
    val id: Int
    protected val mc: Minecraft = Minecraft.getInstance()
    private var defaultX = 0.3f
    private var defaultY = 0.3f

    constructor(name: String, xRatio: Float, yRatio: Float, scale: Float = 1.0f, alignment: Int = TextAlignment.LEFT) {
        this.name = name
        this.xRatio = xRatio
        this.yRatio = yRatio
        defaultX = xRatio
        defaultY = yRatio
        this.scale = scale
        this.alignment = alignment
        id = nextId++
        @Suppress("LeakingThis")
        HudManager.register(this)
    }

    /** Saved settings, as [toJson] writes them; not registered. */
    constructor(json: JsonObject) {
        xRatio = json.get("xRatio").asFloat
        yRatio = json.get("yRatio").asFloat
        scale = json.get("guiScale").asFloat
        name = json.get("name").asString
        try {
            defaultX = json.get("defaultX").asFloat
            defaultY = json.get("defaultY").asFloat
        } catch (_: Exception) {
        }
        try {
            alignment = json.get("shift").asInt
            textStyle = json.get("design").asInt
        } catch (_: Exception) {
        }
        id = nextId++
    }

    fun copySettingsFrom(other: HudElement) = apply {
        yRatio = other.yRatio
        xRatio = other.xRatio
        defaultX = other.defaultX
        defaultY = other.defaultY
        scale = other.scale
        textStyle = other.textStyle
        alignment = other.alignment
    }

    fun resetPosition() {
        xRatio = defaultX
        yRatio = defaultY
        scale = 1.0f
    }

    /** Each ratio is kept between 0 and 1. */
    fun moveTo(xRatio: Float, yRatio: Float) {
        this.xRatio = xRatio.coerceIn(0f, 1f)
        this.yRatio = yRatio.coerceIn(0f, 1f)
    }

    val scaledWidth: Int
        get() = (getWidth() * scale).toInt()

    val scaledHeight: Int
        get() = (getHeight() * scale).toInt()

    open fun increaseScale() {
        scale = (scale + 0.25).toFloat()
    }

    /** Below 0.5 it drops to 0.25. */
    open fun decreaseScale() {
        scale = (scale - 0.25).toFloat()
        if (scale < 0.5f) scale = 0.25f
    }

    open fun increaseScaleBy(amount: Double) {
        scale = (scale + amount).toFloat()
    }

    open fun decreaseScaleBy(amount: Double) {
        scale = (scale - amount).toFloat()
        if (scale < 0.25f) scale = 0.25f
    }

    /** Every value as a string. */
    fun toJson(): JsonObject = OpenExtrasReborn.GSON.toJsonTree(
        hashMapOf(
            "xRatio" to xRatio.toString(),
            "yRatio" to yRatio.toString(),
            "defaultX" to defaultX.toString(),
            "defaultY" to defaultY.toString(),
            "guiScale" to scale.toString(),
            "name" to name,
            "shift" to alignment.toString(),
            "design" to textStyle.toString(),
        ),
    ).asJsonObject

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HudElement) return false
        return name == other.name && measuredWidth == other.measuredWidth && measuredHeight == other.measuredHeight
    }

    override fun hashCode(): Int = Objects.hash(name, measuredWidth, measuredHeight)

    private companion object {
        var nextId = 0
    }
}

/** The saved settings of an element, before (or without) the element itself. Never drawn. */
class SavedHudElement(json: JsonObject) : HudElement(json) {
    override fun getWidth() = 0

    override fun getHeight() = 0

    override fun isEnabled() = false

    override fun render() {
    }

    override fun renderPreview() {
    }
}
