package dev.cd.openextras_reborn.common.render

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import dev.cd.openextras_reborn.OpenExtrasReborn
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.feature.FeatureFrameContext
import net.minecraft.client.renderer.feature.FeatureRendererType
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit
import net.minecraft.client.renderer.oit.OitPipelineSet
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.resources.Identifier
import java.util.Optional

/**
 * Render types for OpenExtras's immediate-mode world drawing (1.8.9 `Tessellator` with
 * `GlStateManager` switches), in the GL states OpenExtras used:
 *
 * - depth-tested, no depth write, blended: its usual "depthMask(false)" boxes and lines;
 * - no depth test at all ("disableDepth"): drawn in the see-through pass after everything else,
 *   through [SeeThroughSubmit].
 *
 * Built in [init], during client start-up, so the pipelines exist before shaders are compiled.
 */
object OeRenderTypes {
    private val TRANSLUCENT = ColorTargetState(BlendFunction.TRANSLUCENT)
    private val TEST_NO_WRITE = DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)
    private val NO_DEPTH = Optional.empty<DepthStencilState>()

    /** Blended lines, depth-tested, not written to depth (1.8.9 lines with depthMask(false)). */
    lateinit var LINES: RenderType
        private set

    /** Blended lines, depth-tested and written (1.8.9 lines with depth left on). */
    lateinit var LINES_DEPTH_WRITE: RenderType
        private set

    /** Blended lines with no depth test. Submit through [SeeThroughSubmit]. */
    lateinit var LINES_SEE_THROUGH: RenderType
        private set

    /** Blended quads, back faces culled, depth-tested, not written (1.8.9 GL_QUADS, cull on). */
    lateinit var QUADS: RenderType
        private set

    /** Blended quads, both faces, no depth test. Submit through [SeeThroughSubmit]. */
    lateinit var QUADS_SEE_THROUGH: RenderType
        private set

    private val beaconSeeThrough = HashMap<Identifier, RenderType>()
    private var beaconSeeThroughPipeline: RenderPipeline? = null

    fun init() {
        if (::LINES.isInitialized) return
        LINES = RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_lines",
            RenderSetup.builder(RenderPipelines.LINES_TRANSLUCENT_NO_DEPTH_WRITE)
                .setOitPipelines(RenderPipelines.OIT_LINES_TRANSLUCENT)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .createRenderSetup(),
        )
        LINES_DEPTH_WRITE = RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_lines_depth_write",
            RenderSetup.builder(RenderPipelines.LINES_TRANSLUCENT)
                .setOitPipelines(RenderPipelines.OIT_LINES_TRANSLUCENT)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .createRenderSetup(),
        )
        LINES_SEE_THROUGH = RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_lines_see_through",
            RenderSetup.builder(
                pipeline(RenderPipeline.builder(RenderPipelines.LINES_SNIPPET), "lines_see_through") {
                    withColorTargetState(TRANSLUCENT).withDepthStencilState(NO_DEPTH)
                },
            ).createRenderSetup(),
        )
        val quadsCulled = pipeline(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET), "quads") {
            withDepthStencilState(TEST_NO_WRITE).withCull(true)
        }
        val quadsCulledOit = RenderPipelines.register(
            OitPipelineSet.builder(
                "${OpenExtrasReborn.MOD_ID}_quads",
                RenderPipeline.builder(RenderPipelines.OIT_DEBUG_FILLED_SNIPPET).withCull(true),
            ).build(),
        )
        QUADS = RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_quads",
            RenderSetup.builder(quadsCulled)
                .setOitPipelines(quadsCulledOit)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .sortOnUpload()
                .createRenderSetup(),
        )
        QUADS_SEE_THROUGH = RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_quads_see_through",
            RenderSetup.builder(
                pipeline(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET), "quads_see_through") {
                    withDepthStencilState(NO_DEPTH).withCull(false)
                        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                        .withPrimitiveTopology(PrimitiveTopology.QUADS)
                },
            ).sortOnUpload().createRenderSetup(),
        )
        beaconSeeThroughPipeline = pipeline(RenderPipeline.builder(RenderPipelines.BEACON_BEAM_SNIPPET), "beacon_beam_see_through") {
            withColorTargetState(TRANSLUCENT).withDepthStencilState(NO_DEPTH)
        }
        FeatureRendererRegistry.register(SeeThroughSubmit.TYPE) { SeeThroughFeatureRenderer() }
    }

    /** A beacon beam with no depth test (1.8.9 `disableDepth` around the beam). */
    fun beaconBeamSeeThrough(texture: Identifier): RenderType = beaconSeeThrough.getOrPut(texture) {
        RenderType.create(
            "${OpenExtrasReborn.MOD_ID}_beacon_beam_see_through",
            RenderSetup.builder(beaconSeeThroughPipeline!!).withTexture("Sampler0", texture).sortOnUpload().createRenderSetup(),
        )
    }

    private inline fun pipeline(
        builder: RenderPipeline.Builder,
        name: String,
        configure: RenderPipeline.Builder.() -> RenderPipeline.Builder,
    ): RenderPipeline = RenderPipelines.register(
        builder.configure()
            .withLocation(Identifier.fromNamespaceAndPath(OpenExtrasReborn.MOD_ID, "pipeline/$name"))
            .build(),
    )
}

/**
 * Geometry drawn after the level, without depth (the pass vanilla uses for see-through name
 * tags). OpenExtras drew these with the depth test off.
 */
class SeeThroughSubmit(
    val pose: PoseStack.Pose,
    val renderType: RenderType,
    val renderer: SubmitNodeCollector.CustomGeometryRenderer,
) : TranslucentSubmit {
    // Drawn in submission order; the pass has no depth buffer.
    override fun distanceToCameraSq(): Float = Float.MAX_VALUE

    override fun featureType(): FeatureRendererType<SeeThroughSubmit> = TYPE

    companion object {
        val TYPE: FeatureRendererType<SeeThroughSubmit> =
            FeatureRendererType.create("${OpenExtrasReborn.MOD_ID}_see_through")
    }
}

private class SeeThroughFeatureRenderer : RenderTypeFeatureRenderer<SeeThroughSubmit>() {
    override fun buildGroup(context: FeatureFrameContext, submits: List<SeeThroughSubmit>) {
        for (submit in submits) submit.renderer.render(submit.pose, getVertexBuilder(submit.renderType))
    }
}
