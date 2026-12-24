package net.voxelindustry.voidheart.client.render.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.theatre.LimelightBlock;
import net.voxelindustry.voidheart.common.content.theatre.LimelightSweep;
import net.voxelindustry.voidheart.common.content.theatre.LimelightTile;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The limelight's lamp, turned as it sweeps, and its beam: two cones of additive light out of the lens, an outer haze the width the server judges by and a
 * brighter core, fading to nothing where the beam meets a wall. The sweep is worked out from the game time alone, as the server does, so nothing is
 * synced. GLOW writes no depth and adds, so the cones' faces overlap in any order without flicker. Per lamp in view: one moving block, 2 x
 * {@link #SIDES} quads and one ray cast a frame.
 */
public class LimelightRender implements BlockEntityRenderer<LimelightTile, LimelightRender.State>
{
    private static final int SIDES = 10;
    /** The core's share of the beam's width. */
    private static final float CORE_WIDTH = 0.45F;
    private static final int HAZE_COLOR = 0xFFE8B8;
    private static final int CORE_COLOR = 0xFFF4DC;
    private static final int HAZE_ALPHA = 46;
    private static final int CORE_ALPHA = 70;
    /** How wide the beam is at the lens, so it leaves the glass rather than a point. */
    private static final float LENS_RADIUS = 0.13F;
    /** The last stretch before the wall, as a share of the beam, over which it fades out. */
    private static final float FADE_SHARE = 0.35F;
    private static final int VIEW_DISTANCE = 80;

    public static class State extends BlockEntityRenderState
    {
        public final MovingBlockRenderState head = new MovingBlockRenderState();
        public float yaw;
        public Vec3 lens = Vec3.ZERO;
        public Vec3 direction = Vec3.ZERO;
        public float length;
        public boolean lit;
    }

    public LimelightRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(LimelightTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.lit = false;
        if (!(tile.getLevel() instanceof ClientLevel level))
            return;
        var pos = tile.getBlockPos();
        var blockState = tile.getBlockState();
        if (!blockState.hasProperty(LimelightBlock.FACING))
            return;

        double time = GameClock.exact(level.getGameTime(), partialTicks);
        double facingYaw = blockState.getValue(LimelightBlock.FACING).toYRot();
        state.yaw = (float) LimelightSweep.yaw(facingYaw, time, LimelightSweep.phase(pos.asLong()), LimelightTile.difficulty(level, pos));
        state.direction = LimelightSweep.direction(state.yaw);
        state.lens = LimelightTile.lens(pos, state.direction);

        var head = state.head;
        head.randomSeedPos = pos;
        head.blockPos = pos;
        head.blockState = blockState.setValue(LimelightBlock.FACING, Direction.NORTH).setValue(LimelightBlock.HEAD, true);
        head.biome = level.getBiome(pos);
        head.cardinalLighting = level.cardinalLighting();
        head.lightEngine = level.getLightEngine();

        var end = state.lens.add(state.direction.scale(LimelightSweep.RANGE));
        var hit = level.clip(new ClipContext(state.lens, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        state.length = (float) hit.getLocation().distanceTo(state.lens);
        state.lit = true;

        var player = Minecraft.getInstance().player;
        if (player != null && LimelightTile.lights(level, state.lens, state.direction, player.getEyePosition(partialTicks)))
            LimelightGlare.caught(level.getGameTime(), state.lens, state.direction);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.lit)
            return;
        poseStack.pushPose();
        poseStack.translate(0.5, LimelightSweep.PIVOT_HEIGHT, 0.5);
        // The head's model faces north: turn it to the yaw, then tip it down by the beam's pitch
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        poseStack.rotateDegrees(Axis.XP, (float) -LimelightSweep.PITCH_DEGREES);
        poseStack.translate(-0.5, -LimelightSweep.PIVOT_HEIGHT, -0.5);
        collector.submitMovingBlock(poseStack, state.head, 0);
        poseStack.popPose();

        var origin = state.lens.subtract(state.blockPos.getX(), state.blockPos.getY(), state.blockPos.getZ());
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            cone(pose, buffer, origin, state.direction, state.length, 1, HAZE_COLOR, HAZE_ALPHA);
            cone(pose, buffer, origin, state.direction, state.length, CORE_WIDTH, CORE_COLOR, CORE_ALPHA);
        });
    }

    /** A cone out of the lens, its far rim as wide as the beam's half angle allows, bright at the lens and faded at its end. */
    private static void cone(PoseStack.Pose pose, VertexConsumer buffer, Vec3 origin, Vec3 direction, float length, float width, int rgb, int alpha)
    {
        var axis = new Vector3f((float) direction.x, (float) direction.y, (float) direction.z);
        var side = new Vector3f(axis).cross(0, 1, 0);
        if (side.lengthSquared() < 1.0E-4F)
            side.set(1, 0, 0);
        side.normalize();
        var up = new Vector3f(side).cross(axis).normalize();

        float spread = (float) Math.tan(Math.toRadians(LimelightSweep.HALF_ANGLE_DEGREES)) * width;
        float fadeFrom = length * (1 - FADE_SHARE);
        // Two rings: where the fade starts and the beam's end
        float[] distances = { 0, fadeFrom, length };
        int[] alphas = { alpha, alpha / 2, 0 };
        for (int ring = 0; ring < 2; ring++)
        {
            for (int index = 0; index < SIDES; index++)
            {
                float a0 = index * Mth.TWO_PI / SIDES, a1 = (index + 1) * Mth.TWO_PI / SIDES;
                float r0 = LENS_RADIUS * width + distances[ring] * spread, r1 = LENS_RADIUS * width + distances[ring + 1] * spread;
                vertex(pose, buffer, origin, axis, side, up, distances[ring], r0, a0, rgb, alphas[ring]);
                vertex(pose, buffer, origin, axis, side, up, distances[ring + 1], r1, a0, rgb, alphas[ring + 1]);
                vertex(pose, buffer, origin, axis, side, up, distances[ring + 1], r1, a1, rgb, alphas[ring + 1]);
                vertex(pose, buffer, origin, axis, side, up, distances[ring], r0, a1, rgb, alphas[ring]);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 origin, Vector3f axis, Vector3f side, Vector3f up, float distance, float radius,
            float angle, int rgb, int alpha)
    {
        float c = Mth.cos(angle) * radius, s = Mth.sin(angle) * radius;
        float x = (float) origin.x + axis.x * distance + side.x * c + up.x * s;
        float y = (float) origin.y + axis.y * distance + side.y * c + up.y * s;
        float z = (float) origin.z + axis.z * distance + side.z * c + up.z * s;
        buffer.addVertex(pose, x, y, z).setColor(ARGB.color(alpha, ARGB.red(rgb), ARGB.green(rgb), ARGB.blue(rgb)));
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
