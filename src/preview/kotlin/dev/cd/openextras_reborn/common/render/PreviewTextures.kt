package dev.cd.openextras_reborn.common.render

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Writes every code-drawn texture to PNG files, to compare them with OpenExtras's originals by
 * eye. Run with `./gradlew previewTextures`; the output folder is the first argument.
 */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/preview").apply { mkdirs() }
    var count = 0
    for (theme in 0 until ThemeArt.THEME_COUNT) {
        for (name in ThemeArt.NAMES) {
            write(ThemeArt.paint(theme, name), File(out, "themes/$theme/$name.png"))
            count++
        }
    }
    write(ThemeArt.chromaWheel(), File(out, "themes/chromawheel.png"))
    count++
    for (type in 0..5) {
        write(VignetteArt.rarity(type), File(out, "vignette/rarity$type.png"))
        count++
    }
    for (type in 0..2) {
        write(VignetteArt.bookmark(type), File(out, "vignette/bookmark$type.png"))
        count++
    }
    write(MenuArt.arrow(), File(out, "arrow.png"))
    count++
    // Only the count, so the build log holds no absolute paths.
    println("Wrote $count preview textures")
}

private fun write(canvas: Canvas, file: File) {
    val image = BufferedImage(canvas.width, canvas.height, BufferedImage.TYPE_INT_ARGB)
    image.setRGB(0, 0, canvas.width, canvas.height, canvas.pixels, 0, canvas.width)
    file.parentFile.mkdirs()
    ImageIO.write(image, "png", file)
}
