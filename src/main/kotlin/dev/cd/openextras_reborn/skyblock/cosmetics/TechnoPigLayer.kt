package dev.cd.openextras_reborn.skyblock.cosmetics

import com.mojang.blaze3d.vertex.PoseStack
import dev.cd.openextras_reborn.common.render.GeneratedTextures
import dev.cd.openextras_reborn.config.core.OerConfig
import net.minecraft.client.model.Model
import net.minecraft.client.model.animal.pig.PigModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.PigRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes

/**
 * Techno Tribute: a crown on every pig's head (turning with it) and wings on its back.
 *
 * Ported from OpenExtras skyblock.cosmetics.TechnoPigLayer.
 */
class TechnoPigLayer(parent: RenderLayerParent<PigRenderState, PigModel>) : RenderLayer<PigRenderState, PigModel>(parent) {
    private val crown = PartModel(bake { root ->
        val head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 12.0f, -6.0f))
        head.addOrReplaceChild("back", box(24, 0, -3.5f, -5.7f, -0.5f, 7f), PartPose.offset(0.0f, 0.5f, 0.0f))
        head.addOrReplaceChild("right", box(24, 4, -0.5f, -5.2f, -4.5f, 9f), PartPose.rotation(0.0f, 1.5708f, 0.0f))
        head.addOrReplaceChild("front", box(44, 4, -2.5f, -5.2f, -8.5f, 7f), PartPose.offset(-1.0f, 0.0f, 0.0f))
        head.addOrReplaceChild("left", box(40, 0, -0.5f, -5.2f, 3.5f, 9f), PartPose.rotation(0.0f, 1.5708f, 0.0f))
    }, followsHead = true)

    private val wings = PartModel(bake { root ->
        val wings = root.addOrReplaceChild("wings", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0f, 14.0f, 6.0f, 0.9599f, 0.0f, 0.0f))
        wings.addOrReplaceChild(
            "right",
            CubeListBuilder.create().texOffs(0, 8).addBox(-11.0f, -6.6941f, 0.0f, 22.0f, 12.0f, 0.0f),
            PartPose.offsetAndRotation(10.4566f, -8.2762f, 3.5814f, 0.6404f, -0.284f, -0.2058f),
        )
        wings.addOrReplaceChild(
            "left",
            CubeListBuilder.create().texOffs(0, 20).addBox(-10.9f, -6.6f, -0.1f, 22.0f, 12.0f, 0.0f),
            PartPose.offsetAndRotation(-10.3333f, -8.3703f, 3.6633f, 0.6404f, 0.284f, 0.2058f),
        )
    }, followsHead = false)

    override fun submit(
        poseStack: PoseStack,
        submitNodeCollector: SubmitNodeCollector,
        lightCoords: Int,
        state: PigRenderState,
        yRot: Float,
        xRot: Float,
    ) {
        if (!OerConfig.technoTribute) return
        val texture = GeneratedTextures.technoPig()
        val overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f)
        if (state.isBaby) {
            // TODO(port): 1.8.9's baby pig kept a full-size head 4/16 lower and forward; 26.3's baby pig has its own model.
            poseStack.pushPose()
            poseStack.translate(0.0f, 4.0f / 16.0f, 4.0f / 16.0f)
            submitNodeCollector.submitModel(crown, state, poseStack, texture, lightCoords, overlay, state.outlineColor)
            poseStack.popPose()
            poseStack.pushPose()
            poseStack.scale(0.5f, 0.5f, 0.5f)
            poseStack.translate(0.0f, 24.0f / 16.0f, 0.0f)
            submitNodeCollector.submitModel(wings, state, poseStack, texture, lightCoords, overlay, state.outlineColor)
            poseStack.popPose()
        } else {
            submitNodeCollector.submitModel(crown, state, poseStack, texture, lightCoords, overlay, state.outlineColor)
            submitNodeCollector.submitModel(wings, state, poseStack, texture, lightCoords, overlay, state.outlineColor)
        }
    }

    /** A crown or wings model; the crown's head part turns as the pig's head does. */
    private class PartModel(root: ModelPart, private val followsHead: Boolean) : Model<PigRenderState>(root, RenderTypes::entityCutout) {
        override fun setupAnim(state: PigRenderState) {
            super.setupAnim(state)
            if (!followsHead) return
            val head = root.getChild("head")
            head.xRot = state.xRot * (Math.PI / 180.0).toFloat()
            head.yRot = state.yRot * (Math.PI / 180.0).toFloat()
        }
    }

    private companion object {
        /** A crown band box: [width] wide, 3 high, 1 deep. */
        fun box(u: Int, v: Int, x: Float, y: Float, z: Float, width: Float): CubeListBuilder =
            CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, width, 3.0f, 1.0f)

        /** Bakes a model on OpenExtras's 64×32 pig texture layout. */
        fun bake(build: (net.minecraft.client.model.geom.builders.PartDefinition) -> Unit): ModelPart {
            val mesh = MeshDefinition()
            build(mesh.root)
            return LayerDefinition.create(mesh, 64, 32).bakeRoot()
        }
    }
}
