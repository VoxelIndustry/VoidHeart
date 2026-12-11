package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.GunlayerRangefinderTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the head of a Gunlayer's rangefinder over the swivel its block model stands, turned and tilted as its block entity looks: a brass collar and
 * three amber lenses stacked before it. Its texture is the block's own, unwrapped as a mob's boxes are; the item and the block model take the same
 * patches. Two boxes and three plates a frame.
 */
public class GunlayerRangefinderRender implements BlockEntityRenderer<GunlayerRangefinderTile, GunlayerRangefinderRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gunlayer_rangefinder"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/gunlayer_rangefinder.png");
    /** Where the head turns, in sixteenths of the block: over its swivel. */
    private static final float PIVOT_Y = 12;

    private final ModelPart head;

    public static class State extends BlockEntityRenderState
    {
        float yaw;
        float pitch;
    }

    public GunlayerRangefinderRender(BlockEntityRendererProvider.Context context)
    {
        head = context.bakeLayer(LAYER);
    }

    /** The collar and its lenses, facing north as a mob's head does, each lens a little further out than the last, as in the item's model. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -2, -1.5F, 4, 4, 3), PartPose.ZERO);
        for (int i = 0; i < 3; i++)
            root.addOrReplaceChild("lens_" + i, CubeListBuilder.create().texOffs(0, 7).addBox(-1.5F, -1.5F, -0.5F, 3, 3, 1), PartPose.offset(0, 0, -2.1F - i * 1.2F));
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GunlayerRangefinderTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.yaw = tile.yawO + Mth.wrapDegrees(tile.yaw - tile.yawO) * partialTicks;
        state.pitch = Mth.lerp(partialTicks, tile.pitchO, tile.pitch);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, PIVOT_Y / 16, 0.5F);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.rotate(Axis.XP.rotationDegrees(state.pitch));
        // Mob boxes are drawn upside down
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(head, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null, 0xFFFFFFFF);
        poseStack.popPose();
    }
}
