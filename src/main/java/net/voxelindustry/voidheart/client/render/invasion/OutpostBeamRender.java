package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.keep.OutpostBeaconTile;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The beam an outpost's beacon feeds its keep with: a thin amber line arcing over the land from the beacon's top to the keep's roof, as a ley line hung in
 * the sky, with brighter pulses running along it toward the keep.
 * <p>
 * Two ribbons turned to face the eye along their length: a thin core blended over what is behind ({@code MARKER}), so its amber holds against a bright
 * sky, and a wide faint halo added to it ({@code GLOW}). Neither writes depth, so their overlap and the core over the halo never flicker. About a hundred
 * and thirty quads a beacon, rebuilt each frame; a keep holds four beacons at most.
 */
public class OutpostBeamRender implements BlockEntityRenderer<OutpostBeaconTile, OutpostBeamRender.State>
{
    /** Segments along the arc, and how high it rises over the middle for each block it spans. */
    private static final int   SEGMENTS   = 64;
    private static final float LIFT       = 0.14F;
    /** Where it leaves the beacon, over the block's corner. */
    private static final float FROM_Y     = 1.05F;
    private static final float CORE_HALF  = 0.06F;
    private static final float HALO_HALF  = 0.32F;
    /** The least half width for each block from the eye, so it stays a line, not a thread, far off. */
    private static final float CORE_SPREAD = 0.0022F;
    private static final float HALO_SPREAD = 0.0075F;
    private static final int   CORE       = 0xFFA834;
    private static final int   CORE_PULSE = 0xFFE4A0;
    private static final int   HALO       = 0xE0600C;
    private static final int   CORE_ALPHA = 175;
    private static final int   PULSE_ALPHA = 235;
    private static final int   HALO_ALPHA = 30;
    private static final int   HALO_PULSE_ALPHA = 80;
    /** How many pulses run along it at once, how fast, in arcs a tick, and how long each is, as a share of the gap between them. */
    private static final float PULSES     = 5;
    private static final float PULSE_SPEED = 0.012F;
    private static final float PULSE_SPAN  = 0.18F;
    /** How much of each end fades in. */
    private static final float END_FADE    = 0.02F;

    private static final int VIEW_DISTANCE = 256;

    public static class State extends BlockEntityRenderState
    {
        boolean feeding;
        final Vector3f to  = new Vector3f();
        final Vector3f eye = new Vector3f();
        float time;
    }

    public OutpostBeamRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(OutpostBeaconTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.feeding = tile.feeding();
        var pos = tile.getBlockPos();
        var target = tile.target();
        state.to.set(target.getX() - pos.getX() + 0.5F, target.getY() - pos.getY() + 0.5F, target.getZ() - pos.getZ() + 0.5F);
        state.eye.set((float) (cameraPosition.x - pos.getX()), (float) (cameraPosition.y - pos.getY()), (float) (cameraPosition.z - pos.getZ()));
        state.time = tile.getLevel() == null ? 0 : GameClock.looping(tile.getLevel().getGameTime(), partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.feeding)
            return;
        var points = arc(state);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> ribbon(pose, buffer, state, points, true));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) -> ribbon(pose, buffer, state, points, false));
    }

    /** The arc's points, from the beacon's top to the keep's roof, rising over its middle. */
    private static Vector3f[] arc(State state)
    {
        var from = new Vector3f(0.5F, FROM_Y, 0.5F);
        float span = (float) Math.sqrt((state.to.x - from.x) * (state.to.x - from.x) + (state.to.z - from.z) * (state.to.z - from.z));
        var points = new Vector3f[SEGMENTS + 1];
        for (int at = 0; at <= SEGMENTS; at++)
        {
            float t = at / (float) SEGMENTS;
            points[at] = new Vector3f(from).lerp(state.to, t).add(0, span * LIFT * 4 * t * (1 - t), 0);
        }
        return points;
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, State state, Vector3f[] points, boolean halo)
    {
        var sides = new Vector3f[points.length];
        var tangent = new Vector3f();
        var view = new Vector3f();
        for (int at = 0; at < points.length; at++)
        {
            points[Math.min(at + 1, points.length - 1)].sub(points[Math.max(at - 1, 0)], tangent);
            points[at].sub(state.eye, view);
            var side = tangent.cross(view, new Vector3f());
            if (side.lengthSquared() < 1.0E-8F)
                side.set(0, 1, 0);
            float far = view.length();
            sides[at] = side.normalize(halo ? Math.max(HALO_HALF, far * HALO_SPREAD) : Math.max(CORE_HALF, far * CORE_SPREAD));
        }
        for (int at = 0; at < SEGMENTS; at++)
        {
            int near = color(state, at / (float) SEGMENTS, halo);
            int far = color(state, (at + 1) / (float) SEGMENTS, halo);
            var a = points[at];
            var b = points[at + 1];
            var sa = sides[at];
            var sb = sides[at + 1];
            buffer.addVertex(pose, a.x - sa.x, a.y - sa.y, a.z - sa.z).setColor(near);
            buffer.addVertex(pose, a.x + sa.x, a.y + sa.y, a.z + sa.z).setColor(near);
            buffer.addVertex(pose, b.x + sb.x, b.y + sb.y, b.z + sb.z).setColor(far);
            buffer.addVertex(pose, b.x - sb.x, b.y - sb.y, b.z - sb.z).setColor(far);
        }
    }

    /** The beam's colour a share of the way along it, brightened where a pulse is passing toward the keep. */
    private static int color(State state, float t, boolean halo)
    {
        float phase = t * PULSES - state.time * PULSE_SPEED * PULSES;
        phase -= (float) Math.floor(phase);
        float pulse = Math.max(0, 1 - Math.abs(phase - 0.5F) / (PULSE_SPAN / 2));
        pulse *= pulse;
        float ends = Math.min(1, Math.min(t, 1 - t) / END_FADE);
        if (halo)
            return ARGB.color(Math.round(ends * (HALO_ALPHA + (HALO_PULSE_ALPHA - HALO_ALPHA) * pulse)), HALO);
        int rgb = ARGB.srgbLerp(pulse, CORE, CORE_PULSE);
        return ARGB.color(Math.round(ends * (CORE_ALPHA + (PULSE_ALPHA - CORE_ALPHA) * pulse)), rgb);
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
