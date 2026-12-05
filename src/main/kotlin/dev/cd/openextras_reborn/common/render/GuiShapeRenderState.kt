package dev.cd.openextras_reborn.common.render

import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiElementRenderState
import org.joml.Matrix3x2f
import org.joml.Matrix3x2fc
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Untextured, coloured quads in screen space, for the shapes OpenExtras drew with the 1.8.9
 * tessellator in screens (circles, pie charts). [vertices] holds x, y, ARGB per vertex, four
 * vertices per quad.
 */
class GuiShapeRenderState private constructor(
    private val pose: Matrix3x2fc,
    private val vertices: FloatArray,
    private val colors: IntArray,
    private val scissorArea: ScreenRectangle?,
    private val bounds: ScreenRectangle?,
) : GuiElementRenderState {
    override fun buildVertices(vertexConsumer: VertexConsumer) {
        for (i in colors.indices) {
            vertexConsumer.addVertexWith2DPose(pose, vertices[i * 2], vertices[i * 2 + 1]).setColor(colors[i])
        }
    }

    override fun pipeline(): RenderPipeline = RenderPipelines.GUI

    override fun textureSetup(): TextureSetup = TextureSetup.noTexture()

    override fun scissorArea(): ScreenRectangle? = scissorArea

    override fun bounds(): ScreenRectangle? = bounds

    /** Collects quads, then [submit]s them to a screen's draw list. */
    class Builder {
        private val xy = ArrayList<Float>()
        private val argb = ArrayList<Int>()

        fun vertex(x: Float, y: Float, color: Int): Builder {
            xy.add(x)
            xy.add(y)
            argb.add(color)
            return this
        }

        /**
         * A 1.8.9 triangle fan (GL mode 6) given as its vertices; each triangle becomes a quad
         * with its last corner doubled.
         */
        fun fan(xs: FloatArray, ys: FloatArray, colors: IntArray): Builder {
            for (i in 1 until xs.size - 1) {
                vertex(xs[0], ys[0], colors[0])
                vertex(xs[i], ys[i], colors[i])
                vertex(xs[i + 1], ys[i + 1], colors[i + 1])
                vertex(xs[i + 1], ys[i + 1], colors[i + 1])
            }
            return this
        }

        fun submit(graphics: GuiGraphicsExtractor) {
            if (argb.isEmpty()) return
            val pose = Matrix3x2f(graphics.pose())
            val scissor = graphics.scissorStack.peek()
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (i in argb.indices) {
                minX = minOf(minX, xy[i * 2])
                maxX = maxOf(maxX, xy[i * 2])
                minY = minOf(minY, xy[i * 2 + 1])
                maxY = maxOf(maxY, xy[i * 2 + 1])
            }
            val x0 = floor(minX).toInt()
            val y0 = floor(minY).toInt()
            val area = ScreenRectangle(x0, y0, ceil(maxX).toInt() - x0, ceil(maxY).toInt() - y0).transformMaxBounds(pose)
            val bounds = if (scissor != null) scissor.intersection(area) else area
            graphics.guiRenderState.addGuiElement(
                GuiShapeRenderState(pose, xy.toFloatArray(), argb.toIntArray(), scissor, bounds),
            )
        }
    }
}
