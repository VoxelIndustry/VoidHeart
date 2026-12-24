package net.voxelindustry.voidheart.client.render.shores;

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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile;
import net.voxelindustry.voidheart.common.world.shores.BellToll;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Precentor's bell frame's great bell, hung from its headstock under the lintel and reaching two blocks down, sooted bronze with a band of the
 * Precentor's marks round its waist. Tolled, it swings toward and away from its frame's front, its clapper lagging inside it ({@link BellToll#swing}).
 * The swing is laid on the pose, never on the shared parts, so bells swinging apart each keep their own. Per frame: nine boxes a bell in view.
 */
public class GreatBellRender implements BlockEntityRenderer<GreatBellTile, GreatBellRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "great_bell"), "main");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/great_bell.png"));

    /** Where it swings from, in pixels under the lintel: its headstock's axis. */
    private static final float PIVOT        = 2;
    /** Where its clapper hangs from inside it, in pixels under the lintel, and how much less than the bell it swings, lagging. */
    private static final float CLAPPER      = 23;
    private static final float CLAPPER_LAGS = 0.65F;
    private static final int   VIEW         = 96;

    public static class State extends BlockEntityRenderState
    {
        float     swing;
        Direction facing = Direction.NORTH;
        int       light;
    }

    private final ModelPart bell;
    private final ModelPart clapper;

    public GreatBellRender(BlockEntityRendererProvider.Context context)
    {
        var root = context.bakeLayer(LAYER);
        bell = root.getChild("bell");
        clapper = root.getChild("clapper");
    }

    /** In pixels down from the lintel's underside, x across the frame and z along its front's way; the bell's mouth 31 down, the clapper's ball under it. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-12, 0, -2, 24, 4, 4)
                .texOffs(56, 0).addBox(-2, 4, -3, 4, 3, 6)
                .texOffs(0, 9).addBox(-7, 7, -7, 14, 2, 14)
                .texOffs(56, 9).addBox(-8, 9, -8, 16, 7, 16)
                .texOffs(0, 32).addBox(-10, 16, -10, 20, 7, 20)
                .texOffs(0, 59).addBox(-13, 23, -13, 26, 5, 26)
                .texOffs(0, 90).addBox(-16, 28, -16, 32, 3, 32), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("clapper", CubeListBuilder.create()
                .texOffs(76, 0).addBox(-1, CLAPPER, -1, 2, 7, 2)
                .texOffs(84, 0).addBox(-2.5F, CLAPPER + 6, -2.5F, 5, 4, 5), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GreatBellTile tile, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        state.swing = level == null ? 0 : BellToll.swing(level.getGameTime() - tile.tolledAt() + partialTicks);
        state.facing = tile.getBlockState().hasProperty(GreatBellBlock.FACING) ? tile.getBlockState().getValue(GreatBellBlock.FACING) : Direction.NORTH;
        // Lit as the air its body hangs in, under its own block
        state.light = level == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, tile.getBlockPos().below());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5, 1 - PIVOT / 16, 0.5);
        poseStack.rotateDegrees(Axis.YP, -state.facing.toYRot());
        poseStack.rotateDegrees(Axis.XP, state.swing);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -PIVOT / 16, 0);
        collector.submitModelPart(bell, poseStack, TYPE, state.light, OverlayTexture.NO_OVERLAY, null);
        // Its clapper hangs back from the swing inside it
        poseStack.translate(0, CLAPPER / 16, 0);
        poseStack.rotateDegrees(Axis.XP, state.swing * CLAPPER_LAGS);
        poseStack.translate(0, -CLAPPER / 16, 0);
        collector.submitModelPart(clapper, poseStack, TYPE, state.light, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW;
    }
}
