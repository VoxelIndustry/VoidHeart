package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.KernacianDragoonModel;
import net.voxelindustry.voidheart.common.content.atelier.AtelierDrawnPropTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws what a prop's boxes leave out, from the block at its first corner: the Dragoon standing half built in a cradle, or a flywheel turning
 * between its bearings. The Dragoons are the real model, a baked copy per stage with the parts not yet fitted hidden once, so nothing is
 * changed on a part between frames; they stand dark, their eyes never lit. A flywheel is 23 boxes a frame.
 */
public class AtelierDrawnPropRender implements BlockEntityRenderer<AtelierDrawnPropTile, AtelierDrawnPropRender.State>
{
    private static final Identifier DRAGOON_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_dragoon.png");
    private static final Identifier IRON_TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/iron.png");
    private static final Identifier BRASS_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/brass_dark.png");

    /** The same scale its renderer draws a living Dragoon at. */
    private static final float DRAGOON_SCALE = 0.9F;
    /** Where a Dragoon stands in its cradle, in sixteenths of the cradle facing north: on the base plate, between the posts. */
    private static final float CRADLE_X = 16, CRADLE_Y = 2, CRADLE_Z = 15;
    /** A Dragoon that isn't lit stands a shade darker than one that is. */
    private static final int DRAGOON_TINT = 0xFFB8B0C0;

    private static final float WHEEL_X = 8, WHEEL_Y = 23, WHEEL_Z = 24;
    private static final float WHEEL_RADIUS = 19 / 16F;
    private static final float RIM = 3 / 16F;
    private static final float HALF_WIDTH = 2 / 16F;
    private static final float SPOKE = 1 / 16F;
    private static final float HUB = 3 / 16F;
    private static final int RIM_SEGMENTS = 16;
    private static final int SPOKES = 6;
    /** At full speed a round in four seconds, reached three seconds after the atelier wakes. */
    private static final float WHEEL_ROUND = 4;
    private static final float WHEEL_SPIN_UP = 3;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int VIEW_DISTANCE = 80;

    private final Map<AtelierProp.Drawn, ModelPart> dragoons = new EnumMap<>(AtelierProp.Drawn.class);

    public static class State extends BlockEntityRenderState
    {
        AtelierProp.Drawn drawn = AtelierProp.Drawn.NONE;
        float yaw;
        float turn;
    }

    public AtelierDrawnPropRender(BlockEntityRendererProvider.Context context)
    {
        for (var stage : List.of(AtelierProp.Drawn.DRAGOON_FRAME, AtelierProp.Drawn.DRAGOON_LIMBED, AtelierProp.Drawn.DRAGOON_PLATED))
            dragoons.put(stage, fitted(context.bakeLayer(KernacianDragoonModel.LAYER), stage));
    }

    /** Hides what a stage of building has not fitted yet, and every plate a Dragoon only grows from what hurts it. */
    private static ModelPart fitted(ModelPart root, AtelierProp.Drawn stage)
    {
        for (var holder : List.of("body", "head", "right_arm", "left_arm", "right_leg", "left_leg"))
        {
            var part = root.getChild(holder);
            for (var kind : List.of("blade", "blunt", "kernacian", "fire", "projectile", "explosion", "magic"))
                for (int tier = 1; tier <= 3; tier++)
                    if (part.hasChild(kind + "_" + tier))
                        part.getChild(kind + "_" + tier).visible = false;
        }
        boolean limbed = stage != AtelierProp.Drawn.DRAGOON_FRAME;
        root.getChild("head").visible = limbed;
        root.getChild("right_arm").visible = limbed;
        root.getChild("left_arm").visible = limbed;
        root.getChild("head").getChild("core").visible = false;
        if (stage == AtelierProp.Drawn.DRAGOON_LIMBED)
        {
            for (var plate : List.of("crest", "left_blade", "right_blade", "left_fin", "right_fin"))
                root.getChild("head").getChild(plate).visible = false;
        }
        return root;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(AtelierDrawnPropTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var block = tile.getBlockState().getBlock();
        state.drawn = block instanceof AtelierPropBlock prop ? prop.prop().drawn() : AtelierProp.Drawn.NONE;
        state.yaw = -tile.getBlockState().getValue(AtelierPropBlock.FACING).get2DDataValue() * 90 + 180;
        state.turn = 0;
        if (tile.isAwake() && tile.getLevel() != null)
        {
            float since = Math.max(0, (tile.getLevel().getGameTime() - tile.getWokeAt() + partialTicks) / 20F);
            state.turn = (float) (Math.PI * 2 * (AtelierOrreryRender.spunUp(since, WHEEL_SPIN_UP) % WHEEL_ROUND) / WHEEL_ROUND);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.drawn == AtelierProp.Drawn.NONE)
            return;
        poseStack.pushPose();
        // Into the prop's own frame, as its models are turned: about the first corner block's middle
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.rotate(Axis.YP.rotationDegrees(state.yaw));
        poseStack.translate(-0.5F, 0, -0.5F);
        if (state.drawn == AtelierProp.Drawn.FLYWHEEL)
            wheel(state, poseStack, collector);
        else
            dragoon(state, poseStack, collector);
        poseStack.popPose();
    }

    private void dragoon(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.translate(CRADLE_X / 16, CRADLE_Y / 16 + 1.501F * DRAGOON_SCALE, CRADLE_Z / 16);
        poseStack.scale(DRAGOON_SCALE, DRAGOON_SCALE, DRAGOON_SCALE);
        // Living models are drawn upside down, front to the north as the cradle's is
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(dragoons.get(state.drawn), poseStack, RenderTypes.entityCutout(DRAGOON_TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null,
                DRAGOON_TINT);
    }

    private static void wheel(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.translate(WHEEL_X / 16, WHEEL_Y / 16, WHEEL_Z / 16);
        poseStack.rotate(Axis.XP.rotation(state.turn));
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(IRON_TEXTURE), (pose, buffer) ->
        {
            float length = (float) (Math.PI * 2 * WHEEL_RADIUS / RIM_SEGMENTS) * 0.55F;
            var turning = new PoseStack();
            turning.last().pose().set(pose.pose());
            turning.last().normal().set(pose.normal());
            for (int segment = 0; segment < RIM_SEGMENTS; segment++)
            {
                turning.pushPose();
                turning.rotate(Axis.XP.rotation((float) (Math.PI * 2 * segment / RIM_SEGMENTS)));
                AtelierGeometry.box(turning.last(), buffer, -HALF_WIDTH, WHEEL_RADIUS - RIM, -length, HALF_WIDTH, WHEEL_RADIUS, length, WHITE, state.lightCoords);
                turning.popPose();
            }
            for (int spoke = 0; spoke < SPOKES; spoke++)
            {
                turning.pushPose();
                turning.rotate(Axis.XP.rotation((float) (Math.PI * 2 * spoke / SPOKES)));
                AtelierGeometry.box(turning.last(), buffer, -SPOKE, HUB, -SPOKE, SPOKE, WHEEL_RADIUS - RIM, SPOKE, WHITE, state.lightCoords);
                turning.popPose();
            }
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(BRASS_TEXTURE), (pose, buffer) ->
                AtelierGeometry.box(pose, buffer, -HALF_WIDTH - 1 / 32F, -HUB, -HUB, HALF_WIDTH + 1 / 32F, HUB, HUB, WHITE, state.lightCoords));
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
