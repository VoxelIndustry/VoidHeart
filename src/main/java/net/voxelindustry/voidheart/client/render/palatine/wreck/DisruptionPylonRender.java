package net.voxelindustry.voidheart.client.render.palatine.wreck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.palatine.SoftGlow;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionPylonTile;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite.Pylon;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a disruption pylon over the block of its foot: its legs, mast and fork, the rings labouring round its core, the core burning violet with a soft halo
 * that beats unevenly, and beats of light running down its cables into the floor. Shut down, its rings run slower until they stop as they stand, its core
 * gone from between them. Some 600 opaque quads worked out once, and a few hundred additive ones that write no depth.
 */
public class DisruptionPylonRender implements BlockEntityRenderer<DisruptionPylonTile, DisruptionPylonRender.State>
{
    private static final RenderType MACHINE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess.png"));

    private static final int     VIOLET = 0x7A2BF0, PALE = 0xA46BFF;
    private static final float   CORE_HALF = 0.36F, CORE_CASE = 0.5F;
    private static final float[] HALO = { 0, 0.55F, 1.4F, 3.2F }, HALO_LIT = { 0.6F, 0.38F, 0.13F, 0 };
    private static final float[] BEAT = { 0, 0.12F, 0.34F }, BEAT_LIT = { 0.8F, 0.4F, 0 };
    /** How long a beat of light takes down a cable, in ticks, and how many are on each at once. */
    private static final float   BEAT_TICKS = 54;
    private static final int     BEATS = 2;
    /** How far down the halls take it, more than it stands high. */
    private static final float   UNDER = 13;
    private static final int     VIEW = 256;

    public static class State extends BlockEntityRenderState
    {
        double turn;
        float  speed, time, sunk;
        boolean lit;
        int    light;
    }

    public DisruptionPylonRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(DisruptionPylonTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.turn = tile.turn(partialTicks);
        state.speed = tile.speed(partialTicks);
        state.time = tile.ticks() + partialTicks;
        state.lit = tile.isRunning();
        var level = tile.getLevel();
        state.sunk = level == null ? 0 : tile.sunk(level.getGameTime(), partialTicks);
        state.light = level == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, tile.getBlockPos().above(3).east());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        int light = state.light;
        poseStack.pushPose();
        poseStack.translate(0.5F, -state.sunk * UNDER, 0.5F);
        collector.submitCustomGeometry(poseStack, MACHINE, (pose, buffer) -> PylonShape.BODY.draw(pose, buffer, light));
        poseStack.translate(0, PylonShape.CORE, 0);
        for (int ring = 0; ring < PylonShape.RING.length; ring++)
        {
            var shape = PylonShape.RING[ring];
            poseStack.pushPose();
            PylonShape.hang(poseStack, state.turn, ring);
            collector.submitCustomGeometry(poseStack, MACHINE, (pose, buffer) -> shape.draw(pose, buffer, light));
            poseStack.popPose();
        }
        if (state.lit)
        {
            // Two cubes turning through one another, the inner paler; each is seen through, so its far side adds to its near one
            for (int cube = 0; cube < 2; cube++)
            {
                float half = cube == 0 ? CORE_HALF : CORE_CASE;
                int color = cube == 0 ? PALE : VIOLET, alpha = cube == 0 ? 95 : 60;
                poseStack.pushPose();
                poseStack.rotate(Axis.YP.rotation((float) Math.toRadians(state.turn * (cube == 0 ? 0.9 : -0.6))));
                poseStack.rotate(Axis.XP.rotation(0.62F));
                poseStack.rotate(Axis.ZP.rotation(Mth.HALF_PI / 2));
                collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> cube(pose, buffer, half, alpha << 24 | color));
                poseStack.popPose();
            }
        }
        poseStack.popPose();
        if (!state.lit)
            return;
        // The glows are laid from the eye, so they face it
        double x = state.blockPos.getX() + 0.5 - camera.pos.x, y = state.blockPos.getY() - camera.pos.y, z = state.blockPos.getZ() + 0.5 - camera.pos.z;
        poseStack.pushPose();
        poseStack.translate(0.5 - x, -y, 0.5 - z);
        float strength = Math.max(0.15F, state.speed) * beat(state.time);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            SoftGlow.draw(pose, buffer, x, y + PylonShape.CORE, z, HALO, scaled(HALO_LIT, strength), VIOLET);
            for (int leg = 0; leg < Pylon.FEET.length; leg++)
            {
                for (int n = 0; n < BEATS; n++)
                {
                    float along = Mth.frac(state.time / BEAT_TICKS + n / (float) BEATS + leg * 0.37F);
                    float reach = 0.4F + along * ((float) Math.hypot(Pylon.FEET[leg][0], Pylon.FEET[leg][1]) * 0.86F - 0.4F);
                    double far = Math.hypot(Pylon.FEET[leg][0], Pylon.FEET[leg][1]);
                    float fade = Math.min(1, Math.min(along, 1 - along) * 6) * state.speed;
                    SoftGlow.draw(pose, buffer, x + Pylon.FEET[leg][0] / far * reach, y + Mth.lerp(along, 1.25, 0.34), z + Pylon.FEET[leg][1] / far * reach,
                            BEAT, scaled(BEAT_LIT, fade), VIOLET);
                }
            }
        });
        poseStack.popPose();
    }

    /** How bright it burns: steady for a while, then missing. */
    static float beat(float time)
    {
        float miss = Mth.sin(time * 0.043F) * Mth.sin(time * 0.31F + 1);
        return 0.82F + 0.1F * Mth.sin(time * 0.13F) - (miss > 0.72F ? 0.3F : 0);
    }

    static float[] scaled(float[] strengths, float by)
    {
        var out = new float[strengths.length];
        for (int i = 0; i < out.length; i++)
            out[i] = strengths[i] * by;
        return out;
    }

    static void cube(PoseStack.Pose pose, VertexConsumer buffer, float half, int color)
    {
        for (int axis = 0; axis < 3; axis++)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                float[][] corners = { { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };
                for (int i = 0; i < 4; i++)
                {
                    var corner = corners[side > 0 ? i : 3 - i];
                    float[] at = new float[3];
                    at[axis] = side * half;
                    at[(axis + 1) % 3] = corner[0] * half;
                    at[(axis + 2) % 3] = corner[1] * half;
                    buffer.addVertex(pose, at[0], at[1], at[2]).setColor(color);
                }
            }
        }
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
