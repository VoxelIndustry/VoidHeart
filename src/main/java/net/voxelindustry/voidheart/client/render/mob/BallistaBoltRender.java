package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;
import net.voxelindustry.voidheart.common.invasion.keep.army.BallistaBolt;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A ballista's bolt in flight or standing where it struck: the same shaft and head as the bolt laid in the ballista's groove, from the ballista's texture,
 * with iron vanes at its back, drawn as large as the ballista draws it.
 */
public class BallistaBoltRender extends EntityRenderer<BallistaBolt, BallistaBoltRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "ballista_bolt"), "main");

    private static final RenderType BODY  = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/keep_ballista.png"));
    private static final float      SCALE = 1.25F;

    private final Model model;

    public static class State extends EntityRenderState
    {
        float yRot;
        float xRot;
    }

    public BallistaBoltRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new Model(context.bakeLayer(LAYER));
    }

    /** Built along -z from its middle, its head foremost, as the ballista lays it. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(60, 24).addBox(-0.5F, -0.5F, -8, 1, 1, 18)
                .texOffs(100, 24).addBox(-1, -1, -11, 2, 2, 3, ModelBoxes.PROUD)
                .texOffs(84, 44).addBox(-1.5F, -0.4F, 6, 3, 0.8F, 3)
                .texOffs(84, 50).addBox(-0.4F, -1.5F, 6.05F, 0.8F, 3, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BallistaBolt bolt, State state, float partialTicks)
    {
        super.extractRenderState(bolt, state, partialTicks);
        state.yRot = bolt.getYRot(partialTicks);
        state.xRot = bolt.getXRot(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yRot));
        poseStack.scale(-SCALE, -SCALE, SCALE);
        collector.submitModel(model, state, poseStack, BODY, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static class Model extends EntityModel<State>
    {
        private final ModelPart bolt;

        Model(ModelPart root)
        {
            super(root);
            bolt = root.getChild("bolt");
        }

        @Override
        public void setupAnim(State state)
        {
            super.setupAnim(state);
            bolt.xRot = state.xRot * Mth.DEG_TO_RAD;
        }
    }
}
