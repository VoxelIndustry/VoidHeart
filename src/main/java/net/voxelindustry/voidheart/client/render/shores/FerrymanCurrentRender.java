package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanTide;

/**
 * The Ferryman's current: a lane of the tide's starry dark over its hall's floor, a hand deep. Through its telegraph only dark wet streaks run along the
 * floor toward the Ferryman; then the dark rushes in from the far wall behind a fringe of foam, runs with crests rolling toward it, and drains back from
 * the far end. The sheet is the coast's tide's own ({@link TideRender#TIDE}), the foam its entity translucent crests and fringe, taking the hall's light.
 * <p>
 * Each frame draws a top and three faces of sheet and a quad of foam for each block across the lane, a few dozen quads in all.
 */
public class FerrymanCurrentRender extends EntityRenderer<FerrymanCurrent, FerrymanCurrentRender.State>
{
    /** How deep the sheet lies over the floor, how far it stands over its hall's tide while that is in, and how far over it the foam floats. */
    private static final float  DEPTH        = 0.16F;
    private static final float  OVER_TIDE    = 0.04F;
    /** How far off its Ferryman may hover. */
    private static final double FERRYMAN_NEAR = 64;
    private static final float  FOAM_LIFT    = 0.012F;
    /** How fast the crests roll toward the Ferryman while it runs, and through its telegraph, in blocks a tick, and how long a tile of them is. */
    private static final float  RUN_SPEED    = 0.22F;
    private static final float  WARN_SPEED   = 0.08F;
    private static final float  CREST_TILE   = 2;
    /** Lighter than the coast's, so the dark under it stays the lane's colour and the crests read as streaks on it. */
    private static final int    CREST_ALPHA  = 110;
    /** Dark wet streaks on the bare floor through its telegraph, growing to this, in the tide's own dark so they read on pale stone. */
    private static final int    WARN_ALPHA   = 170;
    private static final int    WARN_TINT    = 0x0B0A14;
    private static final float  FRINGE_DEPTH = 1;
    private static final int    FRINGE_ALPHA = 235;

    private static final RenderType CREST  = RenderTypes.entityTranslucent(TideRender.CREST_TEXTURE);
    private static final RenderType FRINGE = RenderTypes.entityTranslucent(TideRender.EDGE_TEXTURE);

    public static class State extends EntityRenderState
    {
        float heading;
        float length;
        float width;
        int   flow;
        float age;
        float depth;
        final float[] covered = new float[2];
    }

    public FerrymanCurrentRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(FerrymanCurrent current, State state, float partialTicks)
    {
        super.extractRenderState(current, state, partialTicks);
        state.heading = current.heading();
        state.length = current.length();
        state.width = current.width();
        state.flow = current.flow();
        state.age = current.tickCount + partialTicks;
        FerrymanPattern.covered(state.age, state.length, state.flow, state.covered);
        // Over its hall's tide while that is in, so the current still shows running through it
        state.depth = DEPTH;
        for (var ferryman : current.level().getEntitiesOfClass(Ferryman.class, current.getBoundingBox().inflate(FERRYMAN_NEAR)))
            if (ferryman.tideLevel() > 0)
                state.depth = (float) FerrymanTide.DEPTH + OVER_TIDE;
    }

    @Override
    protected AABB getBoundingBoxForCulling(FerrymanCurrent current, float partialTicks)
    {
        float heading = current.heading();
        double farX = current.getX() + Mth.cos(heading) * current.length();
        double farZ = current.getZ() + Mth.sin(heading) * current.length();
        return new AABB(current.getX(), current.getY(), current.getZ(), farX, current.getY() + 1, farZ).inflate(current.width() / 2 + 1, 0, current.width() / 2 + 1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float dirX = Mth.cos(state.heading), dirZ = Mth.sin(state.heading);
        int light = LightCoordsUtil.pack(Math.max(TideRender.FOAM_LIGHT, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
        float half = state.width / 2;
        float near = state.covered[0], far = state.covered[1];

        if (state.age < FerrymanPattern.FUSE)
        {
            // Dark wet streaks running over the bare floor toward it, growing clearer until the tide comes
            int alpha = (int) (WARN_ALPHA * Mth.clamp(state.age / FerrymanPattern.FUSE, 0, 1));
            float scroll = state.age * WARN_SPEED / CREST_TILE;
            collector.submitCustomGeometry(poseStack, CREST, (pose, buffer) ->
                    foam(pose, buffer, dirX, dirZ, half, 0, state.length, FOAM_LIFT, scroll, CREST_TILE, alpha, alpha, WARN_TINT, light));
            return;
        }
        if (far <= near)
            return;

        collector.submitCustomGeometry(poseStack, TideRender.TIDE, (pose, buffer) ->
        {
            float[] a = corner(dirX, dirZ, near, -half), b = corner(dirX, dirZ, far, -half);
            float[] c = corner(dirX, dirZ, far, half), d = corner(dirX, dirZ, near, half);
            plain(pose, buffer, a[0], state.depth, a[1], b[0], state.depth, b[1], c[0], state.depth, c[1], d[0], state.depth, d[1]);
            plain(pose, buffer, a[0], 0, a[1], b[0], 0, b[1], b[0], state.depth, b[1], a[0], state.depth, a[1]);
            plain(pose, buffer, d[0], 0, d[1], c[0], 0, c[1], c[0], state.depth, c[1], d[0], state.depth, d[1]);
            plain(pose, buffer, a[0], 0, a[1], d[0], 0, d[1], d[0], state.depth, d[1], a[0], state.depth, a[1]);
            plain(pose, buffer, b[0], 0, b[1], c[0], 0, c[1], c[0], state.depth, c[1], b[0], state.depth, b[1]);
        });
        float scroll = state.age * RUN_SPEED / CREST_TILE;
        collector.submitCustomGeometry(poseStack, CREST, (pose, buffer) ->
                foam(pose, buffer, dirX, dirZ, half, near, far, state.depth + FOAM_LIFT, scroll, CREST_TILE, CREST_ALPHA, CREST_ALPHA, TideRender.FOAM_TINT, light));
        // A fringe of foam at the front rushing in, or at the end draining back
        boolean rushing = near > 0;
        float fringeFrom = rushing ? near : Math.max(0, far - FRINGE_DEPTH);
        float fringeTo = rushing ? Math.min(far, near + FRINGE_DEPTH) : far;
        collector.submitCustomGeometry(poseStack, FRINGE, (pose, buffer) ->
                foam(pose, buffer, dirX, dirZ, half, fringeFrom, fringeTo, state.depth + FOAM_LIFT * 2, 0, FRINGE_DEPTH,
                        rushing ? FRINGE_ALPHA : 0, rushing ? 0 : FRINGE_ALPHA, TideRender.FOAM_TINT, light));
    }

    /**
     * Foam laid over the lane from one distance along it to another, a quad for each block across with its tile shifted, scrolling toward the lane's start.
     *
     * @param nearAlpha its alpha at the end toward the Ferryman, and {@code farAlpha} at the other
     */
    private static void foam(PoseStack.Pose pose, VertexConsumer buffer, float dirX, float dirZ, float half, float from, float to, float y, float scroll,
                             float tile, int nearAlpha, int farAlpha, int tint, int light)
    {
        if (to <= from)
            return;
        int columns = Mth.ceil(half * 2);
        float step = half * 2 / columns;
        for (int column = 0; column < columns; column++)
        {
            float across0 = -half + column * step, across1 = across0 + step;
            float u0 = Math.floorMod(column * 0x9E3779B1, 16) / 16F;
            float shift = Math.floorMod(column * 0x7F4A7C15, 7) / 7F;
            // v grows away from the Ferryman, so scrolling it up moves the crests toward it
            float v0 = from / tile + scroll + shift, v1 = to / tile + scroll + shift;
            int nearColor = ARGB.color(nearAlpha, tint), farColor = ARGB.color(farAlpha, tint);
            float[] a = corner(dirX, dirZ, from, across0), b = corner(dirX, dirZ, to, across0);
            float[] c = corner(dirX, dirZ, to, across1), d = corner(dirX, dirZ, from, across1);
            vertex(pose, buffer, a[0], y, a[1], u0, v0, nearColor, light);
            vertex(pose, buffer, d[0], y, d[1], u0 + step, v0, nearColor, light);
            vertex(pose, buffer, c[0], y, c[1], u0 + step, v1, farColor, light);
            vertex(pose, buffer, b[0], y, b[1], u0, v1, farColor, light);
        }
    }

    /** A place on the lane so far along it and across to its right, as x and z from where it starts. */
    private static float[] corner(float dirX, float dirZ, float along, float across)
    {
        return new float[] { dirX * along - dirZ * across, dirZ * along + dirX * across };
    }

    private static void plain(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
                              float z2, float x3, float y3, float z3)
    {
        buffer.addVertex(pose, x0, y0, z0);
        buffer.addVertex(pose, x1, y1, z1);
        buffer.addVertex(pose, x2, y2, z2);
        buffer.addVertex(pose, x3, y3, z3);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }
}
