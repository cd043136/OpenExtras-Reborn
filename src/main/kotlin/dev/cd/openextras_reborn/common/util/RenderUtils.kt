package dev.cd.openextras_reborn.common.util

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import dev.cd.openextras_reborn.common.data.Rarity
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.common.render.GuiShapeRenderState
import dev.cd.openextras_reborn.common.render.OeRenderTypes
import dev.cd.openextras_reborn.common.render.SeeThroughSubmit
import dev.cd.openextras_reborn.config.core.OerConfig
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Pose
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
import java.awt.Color
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * OpenExtras's drawing helpers: item backgrounds and markers, boxes, lines, text and beacon
 * beams in the world, and progress shapes in screens.
 *
 * World drawing works only while a level frame is being collected (between [beginLevelRender]
 * and [endLevelRender], i.e. inside `RenderWorldLastEvent` handlers, as in OpenExtras). Screen
 * drawing takes the screen's [GuiGraphicsExtractor], which 1.8.9 did not need.
 *
 * 1.8.9 quirks are kept on purpose, so things look as they did:
 * - vertex colours given as floats went through `(int) (f * 255)` and were stored as a byte, so
 *   an alpha passed as 0-255 instead of 0-1 wraps ([legacyByte]);
 * - colours passed to `GlStateManager.color` as 0-255 were clamped to 1 ([clampedGlColor]);
 * - the filled boxes use OpenExtras's vertex order, culled, so each face shows its triangles as
 *   1.8.9 drew them.
 *
 * Ported from OpenExtras common.util.RenderUtils.
 */
object RenderUtils {
    private val BEACON_BEAM_TEXTURE: Identifier = Identifier.withDefaultNamespace("textures/entity/beacon/beacon_beam.png")
    private val VIGNETTE_TEXTURE: Identifier = Identifier.withDefaultNamespace("textures/misc/vignette.png")
    private const val FULL_BRIGHT = 15728880

    private var rarityType = OerConfig.rarityType
    private var bookmarkType = OerConfig.bookmarkType

    var animateNextGuiOpen = false

    private var level: LevelRenderContext? = null

    /** Called by the event bridge around `RenderWorldLastEvent`. */
    fun beginLevelRender(context: LevelRenderContext) {
        level = context
    }

    fun endLevelRender() {
        level = null
    }

    // ---------------------------------------------------------------- item backgrounds

    fun drawRarityBackground(graphics: GuiGraphicsExtractor, stack: ItemStack?, x: Int, y: Int) {
        if (stack == null || stack.isEmpty) return
        drawRarityBackground(graphics, x, y, ItemValueUtils.getRarity(stack))
    }

    /** The museum bookmark on items whose `donated_museum` flag is set. */
    fun drawMuseumDonatedMarker(graphics: GuiGraphicsExtractor, stack: ItemStack?, x: Int, y: Int) {
        if (stack == null || stack.isEmpty) return
        val extra = Utils.getExtraAttributes(stack) ?: return
        if (!extra.contains("donated_museum") || !extra.getBooleanOr("donated_museum", false)) return
        val color = OerConfig.bookmarkColor
        val alpha = ColorUtils.getAlpha(OerConfig.bookmarkColor)
        graphics.blit(
            RenderPipelines.GUI_TEXTURED, GeneratedTextures.museumBookmark(bookmarkType), x, y, 0f, 0f, 16, 16, 16, 16,
            (alpha shl 24) or (color and 0xFFFFFF),
        )
    }

    fun drawRarityBackground(graphics: GuiGraphicsExtractor, x: Int, y: Int, rarity: Rarity?) {
        rarity ?: return
        val alpha = Mth.clamp((OerConfig.rarityColorAlpha / 100f * 255f).toInt(), 0, 255)
        graphics.blit(
            RenderPipelines.GUI_TEXTURED, GeneratedTextures.rarityBackground(rarityType), x, y, 0f, 0f, 16, 16, 16, 16,
            (alpha shl 24) or (rarity.rgb and 0xFFFFFF),
        )
    }

    fun reloadRarityTexture() {
        rarityType = OerConfig.rarityType
    }

    fun reloadBookmarkTexture() {
        bookmarkType = OerConfig.bookmarkType
    }

    // ---------------------------------------------------------------- world: blocks and boxes

    /** A block's outline in [color], whose channels count only as on or off (see the class notes). */
    fun drawBlockOutline(pos: BlockPos, color: Color) {
        val box = blockBox(pos, 0.0)
        val argb = clampedGlColor(color.red, color.green, color.blue, color.alpha)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, box, argb, 4f) }
    }

    /** A block outlined and filled, seen through everything. */
    fun drawFilledBlockNoDepth(pos: BlockPos, glColor: Int) {
        val box = blockBox(pos, 0.0)
        val fill = xorAlphaColor(glColor)
        ColorUtils.setGlColor(glColor)
        submit(OeRenderTypes.LINES_SEE_THROUGH, true) { pose, buffer -> boxEdges(pose, buffer, box, glColor, 4f) }
        submit(OeRenderTypes.QUADS_SEE_THROUGH, true) { pose, buffer -> legacyBoxQuads(pose, buffer, box, fill, ALL_FACES) }
    }

    /** As OpenExtras: the box spans the 3×3×3 blocks round [pos]. */
    fun drawFilledBlockWithOutline(pos: BlockPos, color: Color) {
        val box = blockBox(pos, 1.0)
        ColorUtils.setGlColor(color.rgb)
        val fill = rawAlphaColor(color)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, box, color.rgb, 4f) }
        submit(OeRenderTypes.QUADS, false) { pose, buffer -> legacyBoxQuads(pose, buffer, box, fill, ALL_FACES) }
    }

    fun drawFilledBlock(pos: BlockPos, color: Color) = drawFilledBlock(pos, color.rgb)

    fun drawFilledBlock(pos: BlockPos, glColor: Int) {
        val box = blockBox(pos, 0.0)
        val fill = xorAlphaColor(glColor)
        ColorUtils.setGlColor(glColor)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, box, glColor, 4f) }
        submit(OeRenderTypes.QUADS, false) { pose, buffer -> legacyBoxQuads(pose, buffer, box, fill, ALL_FACES) }
    }

    /** The block's two faces across [facing]'s axis; any facing but north and south gives the x faces. */
    fun drawBlockFace(pos: BlockPos, color: Color, facing: Direction) {
        val box = blockBox(pos, 0.0)
        ColorUtils.setGlColor(color.rgb)
        val fill = rawAlphaColor(color)
        val faces = if (facing == Direction.NORTH || facing == Direction.SOUTH) Z_FACES else X_FACES
        submit(OeRenderTypes.QUADS, false) { pose, buffer -> legacyBoxQuads(pose, buffer, box, fill, faces) }
    }

    /** [box] in world coordinates, outlined in its colour and filled. */
    fun drawFilledBox(box: AABB, color: Color) {
        val rel = relative(box)
        ColorUtils.setGlColor(color.rgb)
        val fill = rawAlphaColor(color)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, rel, color.rgb, 4f) }
        submit(OeRenderTypes.QUADS, false) { pose, buffer -> legacyBoxQuads(pose, buffer, rel, fill, ALL_FACES) }
    }

    /** [box] in world coordinates: its edges in [outline] and its faces in [fill], both as given. */
    fun drawBoxWithFill(box: AABB, outline: Color, fill: Color) {
        val rel = relative(box)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, rel, outline.rgb, 4f) }
        submit(OeRenderTypes.QUADS, false) { pose, buffer -> legacyBoxQuads(pose, buffer, rel, fill.rgb, ALL_FACES) }
    }

    fun drawBoxOutline(box: AABB, color: Color) {
        val rel = relative(box)
        val argb = clampedGlColor(color.red, color.green, color.blue, color.alpha)
        submit(OeRenderTypes.LINES, false) { pose, buffer -> boxEdges(pose, buffer, rel, argb, 4f) }
    }

    // ---------------------------------------------------------------- world: lines and text

    fun drawLine(from: Vec3, to: Vec3, color: Color) = line(from, to, color, 8f)

    /** A line whose width is (200 / [distance])². */
    fun drawLineScaledByDistance(from: Vec3, to: Vec3, color: Color, distance: Double) =
        line(from, to, color, (200.0 / distance).pow(2.0).toFloat())

    private fun line(from: Vec3, to: Vec3, color: Color, width: Float) {
        val camera = camera() ?: return
        val a = from.subtract(camera)
        val b = to.subtract(camera)
        submit(OeRenderTypes.LINES_DEPTH_WRITE, false) { pose, buffer ->
            lineSegment(pose, buffer, a.x, a.y, a.z, b.x, b.y, b.z, color.rgb, width)
        }
    }

    fun drawWorldText(x: Double, y: Double, z: Double, text: String) = drawWorldText(x, y, z, text, 1.0f)

    /**
     * Text facing the camera, seen through blocks, kept readable at a distance (scaled up past 14
     * blocks) and lifted above the point.
     */
    fun drawWorldText(x: Double, y: Double, z: Double, text: String, scale: Float) {
        val context = level ?: return
        val mc = Minecraft.getInstance()
        val viewer = mc.cameraEntity ?: return
        val camera = context.levelState().cameraRenderState
        val distanceScale = max(1.0, viewer.position().distanceTo(Vec3(x, y, z)) / 14.0)
        val rx = x - camera.pos.x
        val ry = y - camera.pos.y + 1.0 + 25 * distanceScale / 40.0
        val rz = z - camera.pos.z
        val s = 0.016666668f * 1.6f
        val poseStack = context.poseStack()
        poseStack.pushPose()
        poseStack.translate(rx, ry, rz)
        poseStack.rotate(camera.orientation)
        poseStack.scale(s, -s, s)
        poseStack.scale((distanceScale * scale).toFloat(), (distanceScale * scale).toFloat(), distanceScale.toFloat())
        val component = TextCompat.fromLegacy(text)
        val font = mc.font
        context.submitNodeCollector().submitText(
            poseStack, -font.width(component) / 2.0f, 25 / 2.0f + 13.0f / scale, component.visualOrderText,
            true, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT, legacyTextColor(-1), 0, 0,
        )
        poseStack.popPose()
    }

    /**
     * A waypoint label: white text with a shadow at world point ([x], [y], [z]), facing the camera,
     * seen through blocks, centred, scaled by 0.0267 × [scale].
     */
    fun drawWaypointLabel(x: Double, y: Double, z: Double, text: String, scale: Float) {
        val context = level ?: return
        val camera = context.levelState().cameraRenderState
        val font = Minecraft.getInstance().font
        val component = TextCompat.fromLegacy(text)
        val s = 0.016666668f * 1.6f * scale
        val poseStack = context.poseStack()
        poseStack.pushPose()
        poseStack.translate(x - camera.pos.x, y - camera.pos.y, z - camera.pos.z)
        poseStack.rotate(camera.orientation)
        poseStack.scale(s, -s, s)
        context.submitNodeCollector().submitText(
            poseStack, -font.width(component) / 2.0f, 0f, component.visualOrderText,
            true, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT, legacyTextColor(-1), 0, 0,
        )
        poseStack.popPose()
    }

    /** Text facing the camera with a shadow, hidden behind blocks; white when [color] is null. */
    fun drawWorldTextWithShadow(x: Double, y: Double, z: Double, text: String, color: Color?) {
        val context = level ?: return
        val camera = context.levelState().cameraRenderState
        val font = Minecraft.getInstance().font
        val component = TextCompat.fromLegacy(text)
        val s = 0.016666668f * 1.6f
        val poseStack = context.poseStack()
        poseStack.pushPose()
        poseStack.translate(x - camera.pos.x, y - camera.pos.y, z - camera.pos.z)
        poseStack.rotate(camera.orientation)
        poseStack.scale(s, -s, -s)
        val argb = legacyTextColor(color?.rgb ?: 0xFFFFFF)
        context.submitNodeCollector().submitText(
            poseStack, -(font.width(component) / 2).toFloat(), 0f, component.visualOrderText,
            true, Font.DisplayMode.NORMAL, FULL_BRIGHT, argb, 0, 0,
        )
        poseStack.popPose()
    }

    // ---------------------------------------------------------------- world: beacon beams

    /** A beacon beam 350 blocks tall from [pos], in [color] (its alpha fades the top). */
    fun drawBeaconBeam(pos: BlockPos, color: Int, partialTicks: Float) = beaconBeam(pos, color, partialTicks, false)

    fun drawBeaconBeamNoDepth(pos: BlockPos, color: Int, partialTicks: Float) = beaconBeam(pos, color, partialTicks, true)

    private fun beaconBeam(pos: BlockPos, color: Int, partialTicks: Float, seeThrough: Boolean) {
        val camera = camera() ?: return
        val world = Minecraft.getInstance().level ?: return
        val x = pos.x - camera.x
        val y = pos.y - camera.y
        val z = pos.z - camera.z
        val time = world.gameTime.toDouble() + partialTicks
        val vOffset = Mth.frac(-time * 0.2 - Mth.floor(-time * 0.1))
        val r = color shr 16 and 0xFF
        val g = color shr 8 and 0xFF
        val b = color and 0xFF
        val a = ColorUtils.getAlpha(color)
        val angle = time * 0.025 * -1.5
        fun cx(offset: Double) = 0.5 + cos(angle + offset) * 0.2
        fun cz(offset: Double) = 0.5 + sin(angle + offset) * 0.2
        val x1 = cx(2.356194490192345)
        val z1 = cz(2.356194490192345)
        val x2 = cx(0.7853981633974483)
        val z2 = cz(0.7853981633974483)
        val x3 = cx(3.9269908169872414)
        val z3 = cz(3.9269908169872414)
        val x4 = cx(5.497787143782138)
        val z4 = cz(5.497787143782138)
        val vBottom = -1.0 + vOffset
        val vTop = 875.0 + vBottom
        // The inner beam was drawn with blending off: alpha only fed the alpha test.
        val innerTop = argb(if (seeThrough) 255 else a, r, g, b)
        val innerBottom = argb(255, r, g, b)
        val inner = arrayOf(
            BeamVertex(x1, 350.0, z1, 1.0, vTop, innerTop), BeamVertex(x1, 0.0, z1, 1.0, vBottom, innerBottom),
            BeamVertex(x2, 0.0, z2, 0.0, vBottom, innerBottom), BeamVertex(x2, 350.0, z2, 0.0, vTop, innerTop),
            BeamVertex(x4, 350.0, z4, 1.0, vTop, innerTop), BeamVertex(x4, 0.0, z4, 1.0, vBottom, innerBottom),
            BeamVertex(x3, 0.0, z3, 0.0, vBottom, innerBottom), BeamVertex(x3, 350.0, z3, 0.0, vTop, innerTop),
            BeamVertex(x2, 350.0, z2, 1.0, vTop, innerTop), BeamVertex(x2, 0.0, z2, 1.0, vBottom, innerBottom),
            BeamVertex(x4, 0.0, z4, 0.0, vBottom, innerBottom), BeamVertex(x4, 350.0, z4, 0.0, vTop, innerTop),
            BeamVertex(x3, 350.0, z3, 1.0, vTop, innerTop), BeamVertex(x3, 0.0, z3, 1.0, vBottom, innerBottom),
            BeamVertex(x1, 0.0, z1, 0.0, vBottom, innerBottom), BeamVertex(x1, 350.0, z1, 0.0, vTop, innerTop),
        )
        val glowBottomV = -1.0 + vOffset
        val glowTopV = 350.0 + glowBottomV
        val glowTop = argb(legacyByte(0.125f * (a / 255f)), r, g, b)
        val glowBottom = argb(legacyByte(0.125f), r, g, b)
        val outer = arrayOf(
            BeamVertex(0.2, 350.0, 0.2, 1.0, glowTopV, glowTop), BeamVertex(0.2, 0.0, 0.2, 1.0, glowBottomV, glowBottom),
            BeamVertex(0.8, 0.0, 0.2, 0.0, glowBottomV, glowBottom), BeamVertex(0.8, 350.0, 0.2, 0.0, glowTopV, glowTop),
            BeamVertex(0.8, 350.0, 0.8, 1.0, glowTopV, glowTop), BeamVertex(0.8, 0.0, 0.8, 1.0, glowBottomV, glowBottom),
            BeamVertex(0.2, 0.0, 0.8, 0.0, glowBottomV, glowBottom), BeamVertex(0.2, 350.0, 0.8, 0.0, glowTopV, glowTop),
            BeamVertex(0.8, 350.0, 0.2, 1.0, glowTopV, glowTop), BeamVertex(0.8, 0.0, 0.2, 1.0, glowBottomV, glowBottom),
            BeamVertex(0.8, 0.0, 0.8, 0.0, glowBottomV, glowBottom), BeamVertex(0.8, 350.0, 0.8, 0.0, glowTopV, glowTop),
            BeamVertex(0.2, 350.0, 0.8, 1.0, glowTopV, glowTop), BeamVertex(0.2, 0.0, 0.8, 1.0, glowBottomV, glowBottom),
            BeamVertex(0.2, 0.0, 0.2, 0.0, glowBottomV, glowBottom), BeamVertex(0.2, 350.0, 0.2, 0.0, glowTopV, glowTop),
        )
        val innerType = if (seeThrough) OeRenderTypes.beaconBeamSeeThrough(BEACON_BEAM_TEXTURE) else RenderTypes.beaconBeam(BEACON_BEAM_TEXTURE, false)
        val outerType = if (seeThrough) OeRenderTypes.beaconBeamSeeThrough(BEACON_BEAM_TEXTURE) else RenderTypes.beaconBeam(BEACON_BEAM_TEXTURE, true)
        submit(innerType, seeThrough) { pose, buffer -> beamVertices(pose, buffer, x, y, z, inner) }
        submit(outerType, seeThrough) { pose, buffer -> beamVertices(pose, buffer, x, y, z, outer) }
    }

    private class BeamVertex(val x: Double, val y: Double, val z: Double, val u: Double, val v: Double, val color: Int)

    private fun beamVertices(pose: PoseStack.Pose, buffer: VertexConsumer, x: Double, y: Double, z: Double, vertices: Array<BeamVertex>) {
        for (v in vertices) {
            buffer.addVertex(pose, (x + v.x).toFloat(), (y + v.y).toFloat(), (z + v.z).toFloat())
                .setColor(v.color)
                .setUv(v.u.toFloat(), v.v.toFloat())
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, 0f, 1f, 0f)
        }
    }

    // ---------------------------------------------------------------- screens

    /**
     * The vanilla vignette over the screen, tinted towards the inverse of (r, g, b). A strength
     * over 1 draws it again for each whole step.
     */
    fun drawVignette(graphics: GuiGraphicsExtractor, r: Float, g: Float, b: Float, strength: Float) {
        var a = strength
        if (a - 1.0f > 0) {
            drawVignette(graphics, r, g, b, a - 1.0f)
            a -= 1.0f
        }
        if (a < 0.1 && a > 0.03) a = 0.13f
        val color = argb(legacyByte(a), legacyByte(1.0f - r), legacyByte(1.0f - g), legacyByte(1.0f - b))
        val w = graphics.guiWidth()
        val h = graphics.guiHeight()
        graphics.blit(RenderPipelines.VIGNETTE, VIGNETTE_TEXTURE, 0, 0, 0f, 0f, w, h, w, h, color)
    }

    /** 1.8.9 `ScaledResolution`-snapped position, as OpenExtras's HUD code used it. */
    fun snapToPixel(value: Float, size: Int, scale: Float): Float {
        val resolution = Minecraft.getInstance().window.guiScale.toFloat()
        var v = value - size * scale / 2.0f
        v = (v * resolution).roundToInt() / resolution
        return v / scale
    }

    fun renderItem(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int) {
        graphics.item(stack, x, y)
    }

    /**
     * [entity] standing at ([x], [y]) (its feet), [scale] pixels per block, turned towards a point
     * ([dx], [dy]) away as 1.8.9's inventory player did.
     *
     * TODO(port): check the placement in game against OpenExtras (26.3 draws entities into a box).
     */
    fun drawEntityOnScreen(graphics: GuiGraphicsExtractor, x: Int, y: Int, scale: Int, dx: Int, dy: Int, entity: LivingEntity) {
        val xAngle = atan(dx / 40.0f)
        val yAngle = atan(dy / 40.0f)
        val rotation = Quaternionf().rotateZ(Math.PI.toFloat())
        val xRotation = Quaternionf().rotateX(yAngle * 20.0f * (Math.PI.toFloat() / 180.0f))
        rotation.mul(xRotation)
        val renderer = Minecraft.getInstance().entityRenderDispatcher.getRenderer(entity)
        val state = renderer.createRenderState(entity, 1.0f)
        state.shadowPieces.clear()
        state.outlineColor = 0
        if (state is LivingEntityRenderState) {
            state.bodyRot = 180.0f + xAngle * 20.0f
            state.yRot = xAngle * 20.0f
            state.xRot = if (state.pose != Pose.FALL_FLYING) -yAngle * 20.0f else 0f
            state.boundingBoxWidth /= state.scale
            state.boundingBoxHeight /= state.scale
            state.scale = 1.0f
        }
        val height = (state.boundingBoxHeight * scale).toInt()
        val width = (state.boundingBoxWidth * scale).toInt().coerceAtLeast(1)
        val translation = Vector3f(0f, state.boundingBoxHeight / 2.0f, 0f)
        graphics.entity(state, scale.toFloat(), translation, rotation, xRotation, x - width, y - height, x + width, y)
    }

    /** A circle of [radius] whose box starts at ([x], [y]) (OpenExtras centred it at x + r/2). */
    fun drawFilledCircle(graphics: GuiGraphicsExtractor, x: Int, y: Int, radius: Int, color: Int) {
        val cx = x + radius / 2
        val cy = y + radius / 2
        val xs = FloatArray(360)
        val ys = FloatArray(360)
        for (i in 0 until 360) {
            xs[i] = (cx + sin(Math.toRadians(i.toDouble())) * radius).toFloat()
            ys[i] = (cy + cos(Math.toRadians(i.toDouble())) * radius).toFloat()
        }
        // TODO(port): 1.8.9 also enabled GL polygon smoothing here.
        GuiShapeRenderState.Builder().fan(xs, ys, IntArray(360) { color }).submit(graphics)
    }

    fun drawCenteredSquare(graphics: GuiGraphicsExtractor, x: Int, y: Int, size: Int, color: Int) {
        val cx = x + size / 2
        val cy = y + size / 2
        graphics.fill(cx - size, cy - size, cx + size, cy + size, color)
        ColorUtils.resetGlColor()
    }

    fun drawChromaSquareProgress(graphics: GuiGraphicsExtractor, x: Int, y: Int, size: Int, progress: Float) {
        drawSquareProgress(
            graphics, x, y, size, progress,
            Color.HSBtoRGB((System.currentTimeMillis() % 8000L).toFloat() / 8000.0f, 1.0f, 1.0f), -15461356,
        )
    }

    /** A 2-pixel square frame filling clockwise from the top left in [color] over [background]. */
    fun drawSquareProgress(graphics: GuiGraphicsExtractor, x: Int, y: Int, size: Int, progress: Float, color: Int, background: Int) {
        val cx = x + size / 2
        val cy = y + size / 2
        val left = cx - size
        val top = cy - size
        val right = cx + size
        val bottom = cy + size
        fun rect(l: Int, t: Int, r: Int, b: Int, c: Int) = graphics.fill(l, t, r, b, c)
        if (progress == 1.0f) {
            rect(left + 2, top, right - 2, top + 2, color)
            rect(right, top, right - 2, bottom, color)
            rect(left + 2, bottom, right - 2, bottom - 2, color)
            rect(left, top, left + 2, bottom, color)
            return
        }
        if (progress >= 0.25) {
            rect(left + 2, top, right - 2, top + 2, color)
            if (progress >= 0.5) {
                rect(right, top, right - 2, bottom, color)
                if (progress >= 0.75) {
                    rect(left + 2, bottom, right - 2, bottom - 2, color)
                    val p = (progress - 0.75f) * 4.0f
                    val h = bottom - top
                    rect(left, (bottom - h * p).toInt(), left + 2, bottom, color)
                    rect(left, top, left + 2, (bottom - h * p).toInt(), background)
                    return
                }
                val p = (progress - 0.5f) * 4.0f
                val w = right - 4 - left
                rect((right - w * p).toInt(), bottom, right - 2, bottom - 2, color)
                rect(left + 2, bottom, (right - w * p).toInt(), bottom - 2, background)
                rect(left, top, left + 2, bottom, background)
                return
            }
            val p = (progress - 0.25f) * 4.0f
            val h = bottom - top
            rect(right, top, right - 2, (top + h * p).toInt(), color)
            rect(right, (top + h * p).toInt(), right - 2, bottom, background)
            rect(left + 2, bottom, right - 2, bottom - 2, background)
            rect(left, top, left + 2, bottom, background)
            return
        }
        val w = right - left - 4
        val p = progress * 4.0f
        rect(left + 2, top, (left + 2 + w * p).toInt(), top + 2, color)
        rect((left + 2 + w * p).toInt(), top, right - 2, top + 2, background)
        rect(right, top, right - 2, bottom, background)
        rect(left + 2, bottom, right - 2, bottom - 2, background)
        rect(left, top, left + 2, bottom, background)
    }

    /** A pie of [radius] filled clockwise from 12 o'clock to [progress] (0-1). */
    fun drawPieProgress(graphics: GuiGraphicsExtractor, x: Int, y: Int, radius: Int, progress: Float, color: Int) {
        val cx = x + radius / 2
        val cy = y + radius / 2
        val steps = (360.0f * progress).toInt()
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        xs.add(cx.toFloat())
        ys.add(cy.toFloat())
        var angle = steps
        while (angle >= 0) {
            xs.add((cx + sin(Math.toRadians(angle.toDouble())) * radius).toFloat())
            ys.add((cy - cos(Math.toRadians(angle.toDouble())) * radius).toFloat())
            angle--
        }
        GuiShapeRenderState.Builder().fan(xs.toFloatArray(), ys.toFloatArray(), IntArray(xs.size) { color }).submit(graphics)
    }

    /** [drawPieProgress] with a rainbow running round the edge. */
    fun drawChromaPieProgress(graphics: GuiGraphicsExtractor, x: Int, y: Int, radius: Int, progress: Float) {
        val cx = x + radius / 2
        val cy = y + radius / 2
        val alpha = legacyByte(0.6f)
        fun chroma(millis: Long): Int {
            val rgb = Color.HSBtoRGB((millis % 4000L).toFloat() / 4000.0f, 1.0f, 1.0f)
            return (alpha shl 24) or (rgb and 0xFFFFFF)
        }
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        val colors = ArrayList<Int>()
        xs.add(cx.toFloat())
        ys.add(cy.toFloat())
        colors.add(chroma(System.currentTimeMillis()))
        var angle = (360.0f * progress).toInt()
        while (angle >= 0) {
            xs.add((cx + sin(Math.toRadians(angle.toDouble())) * radius).toFloat())
            ys.add((cy - cos(Math.toRadians(angle.toDouble())) * radius).toFloat())
            colors.add(chroma((System.currentTimeMillis() - angle * 100L / 9.0).toLong()))
            angle--
        }
        GuiShapeRenderState.Builder().fan(xs.toFloatArray(), ys.toFloatArray(), colors.toIntArray()).submit(graphics)
    }

    // ---------------------------------------------------------------- internals

    private fun camera(): Vec3? = level?.levelState()?.cameraRenderState?.pos

    /** The block at [pos] (grown by [grow] on each side) relative to the camera, padded as OpenExtras did. */
    private fun blockBox(pos: BlockPos, grow: Double): AABB {
        val c = camera() ?: Vec3.ZERO
        val x = pos.x - c.x
        val y = pos.y - c.y
        val z = pos.z - c.z
        return AABB(x - 0.0013 - grow, y - 0.003 - grow, z - 0.003 - grow, x + 1.003 + grow, y + 1.003 + grow, z + 1.003 + grow)
    }

    private fun relative(box: AABB): AABB {
        val c = camera() ?: Vec3.ZERO
        return box.move(-c.x, -c.y, -c.z)
    }

    private fun submit(renderType: RenderType, seeThrough: Boolean, renderer: SubmitNodeCollector.CustomGeometryRenderer) {
        val context = level ?: return
        val poseStack = context.poseStack()
        if (seeThrough) {
            context.submitNodeCollector().submitCustom(
                SubmitRenderPhases.SEE_THROUGH_NAME_TAGS, SeeThroughSubmit(poseStack.last().copy(), renderType, renderer),
            )
        } else {
            context.submitNodeCollector().submitCustomGeometry(poseStack, renderType, renderer)
        }
    }

    /** 1.8.9 `RenderGlobal.drawSelectionBoundingBox`: the box's 12 edges. */
    private fun boxEdges(pose: PoseStack.Pose, buffer: VertexConsumer, b: AABB, color: Int, width: Float) {
        // Bottom loop, top loop, then the four uprights.
        lineSegment(pose, buffer, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, color, width)
        lineSegment(pose, buffer, b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, color, width)
        lineSegment(pose, buffer, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, color, width)
        lineSegment(pose, buffer, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, color, width)
        lineSegment(pose, buffer, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, color, width)
        lineSegment(pose, buffer, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, color, width)
        lineSegment(pose, buffer, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, color, width)
    }

    private fun lineSegment(
        pose: PoseStack.Pose, buffer: VertexConsumer,
        x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double, color: Int, width: Float,
    ) {
        var nx = (x2 - x1).toFloat()
        var ny = (y2 - y1).toFloat()
        var nz = (z2 - z1).toFloat()
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        if (length > 0f) {
            nx /= length
            ny /= length
            nz /= length
        }
        buffer.addVertex(pose, x1.toFloat(), y1.toFloat(), z1.toFloat()).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width)
        buffer.addVertex(pose, x2.toFloat(), y2.toFloat(), z2.toFloat()).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(width)
    }

    // OpenExtras's six quads, as box-corner picks: x, y, z each 0 = min, 1 = max.
    private val QUAD_FRONT_BACK_A = intArrayOf(0, 0, 0, 0, 1, 0, 1, 0, 0, 1, 1, 0, 1, 0, 1, 1, 1, 1, 0, 0, 1, 0, 1, 1)
    private val QUAD_FRONT_BACK_B = intArrayOf(1, 1, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 1, 0, 0, 1, 1, 1, 1, 1, 0, 1)
    private val QUAD_TOP = intArrayOf(0, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0)
    private val QUAD_BOTTOM = intArrayOf(0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 1, 1, 0, 1, 1, 0, 0)
    private val QUAD_SIDES_A = intArrayOf(0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, 1, 1, 1, 1, 0, 0, 1, 1, 0)
    private val QUAD_SIDES_B = intArrayOf(0, 1, 1, 0, 0, 1, 0, 1, 0, 0, 0, 0, 1, 1, 0, 1, 0, 0, 1, 1, 1, 1, 0, 1)
    private val ALL_FACES = listOf(QUAD_FRONT_BACK_A, QUAD_FRONT_BACK_B, QUAD_TOP, QUAD_BOTTOM, QUAD_SIDES_A, QUAD_SIDES_B)
    private val Z_FACES = listOf(QUAD_FRONT_BACK_A, QUAD_FRONT_BACK_B)
    private val X_FACES = listOf(QUAD_SIDES_A, QUAD_SIDES_B)

    private fun legacyBoxQuads(pose: PoseStack.Pose, buffer: VertexConsumer, b: AABB, color: Int, faces: List<IntArray>) {
        for (face in faces) {
            for (i in face.indices step 3) {
                val x = if (face[i] == 0) b.minX else b.maxX
                val y = if (face[i + 1] == 0) b.minY else b.maxY
                val z = if (face[i + 2] == 0) b.minZ else b.maxZ
                buffer.addVertex(pose, x.toFloat(), y.toFloat(), z.toFloat()).setColor(color)
            }
        }
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

    /** 1.8.9 `WorldRenderer.color(float...)`: `(int) (f * 255)`, kept as its low byte. */
    private fun legacyByte(f: Float): Int = (f * 255.0f).toInt() and 0xFF

    /** OpenExtras's fill colour with the alpha passed raw (0-255) where 0-1 was expected. */
    private fun rawAlphaColor(color: Color): Int =
        argb(legacyByte(color.alpha.toFloat()), color.red, color.green, color.blue)

    /** OpenExtras's fill colour whose alpha was `alpha ^ 255`, passed raw. */
    private fun xorAlphaColor(color: Int): Int =
        argb(legacyByte((ColorUtils.getAlpha(color) xor 255).toFloat()), ColorUtils.getRed(color), ColorUtils.getGreen(color), ColorUtils.getBlue(color))

    /** `GlStateManager.color` with 0-255 values: each channel clamps to 0 or 1. */
    private fun clampedGlColor(r: Int, g: Int, b: Int, a: Int): Int {
        fun clamp(v: Int) = if (v >= 1) 255 else 0
        return argb(clamp(a), clamp(r), clamp(g), clamp(b))
    }

    /** 1.8.9 `FontRenderer`: a colour with no alpha bits is drawn opaque. */
    private fun legacyTextColor(color: Int): Int =
        if (color and 0xFC000000.toInt() == 0) color or 0xFF000000.toInt() else color
}
