package dev.cd.openextras_reborn.common.render

import com.mojang.blaze3d.platform.NativeImage
import dev.cd.openextras_reborn.OpenExtrasReborn
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier

/**
 * The textures OpenExtras shipped as PNGs, painted in code and registered with the texture
 * manager under `openextras-reborn:generated/<path>`, at the originals' pixel sizes.
 *
 * Each texture is painted and uploaded the first time it is asked for, so call these from the
 * render thread. Dynamic textures survive resource reloads (the texture manager only reloads
 * textures that come from resource packs), so nothing needs re-registering.
 */
object GeneratedTextures {
    private val canvases = HashMap<String, Canvas>()
    private val registered = HashMap<String, Identifier>()

    /** OpenExtras `themes/<theme>/<name>.png`, e.g. `theme(0, "toggledon")`. */
    fun theme(theme: Int, name: String): Identifier =
        texture("themes/$theme/$name") { ThemeArt.paint(theme, name) }

    /** OpenExtras `themes/chromawheel.png`. */
    fun chromaWheel(): Identifier = texture(CHROMA_WHEEL) { ThemeArt.chromaWheel() }

    /** The colour wheel's pixels, for code that reads colours from it as OpenExtras did. */
    fun chromaWheelPixels(): Canvas = canvas(CHROMA_WHEEL) { ThemeArt.chromaWheel() }

    /** OpenExtras `vignette/rarity<type>.png`. */
    fun rarityBackground(type: Int): Identifier = texture("vignette/rarity$type") { VignetteArt.rarity(type) }

    /** OpenExtras `vignette/bookmark<type>.png`. */
    fun museumBookmark(type: Int): Identifier = texture("vignette/bookmark$type") { VignetteArt.bookmark(type) }

    /** OpenExtras `arrow.png`. */
    fun pageArrow(): Identifier = texture("arrow") { MenuArt.arrow() }

    /** OpenExtras `crystalmap.png` (labels drawn separately, see [MapArt.CRYSTAL_LABELS]). */
    fun crystalMap(): Identifier = texture("crystalmap") { MapArt.crystalMap() }

    /** OpenExtras `dwarvenmap.png` (labels drawn separately, see [MapArt.DWARVEN_LABELS]). */
    fun dwarvenMap(): Identifier = texture("dwarvenmap") { MapArt.dwarvenMap() }

    /** The Techno Tribute pig's crown and wings. */
    fun technoPig(): Identifier = texture("technopig") { CosmeticArt.technoPig() }

    private const val CHROMA_WHEEL = "themes/chromawheel"

    private fun canvas(path: String, painter: () -> Canvas): Canvas = canvases.getOrPut(path, painter)

    private fun texture(path: String, painter: () -> Canvas): Identifier = registered.getOrPut(path) {
        val canvas = canvas(path, painter)
        val id = Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "generated/$path")
        val image = NativeImage(canvas.width, canvas.height, false)
        for (y in 0 until canvas.height) {
            for (x in 0 until canvas.width) {
                image.setPixel(x, y, canvas.get(x, y))
            }
        }
        Minecraft.getInstance().textureManager.register(id, DynamicTexture({ id.toString() }, image))
        id
    }
}
