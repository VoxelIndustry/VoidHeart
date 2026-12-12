package net.voxelindustry.voidheart.client.render.daedalus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The arc across a gallery's aisle, drawn from the pair's leading collar while it arcs: a jagged bolt from one column's face to the other's, a fainter
 * second strand beside it, and a fork into each creature it strikes, all re-jagged every {@link #REJAG_TICKS} ticks as lightning is. A Metal creature in
 * reach takes the whole arc, so then a bolt runs from each column into it and nothing crosses the aisle. Each line is a ribbon
 * turned to the camera at every point, in three widths: a white core, a pale blue glow and a faint haze. GLOW adds and writes no depth, so the layers and
 * strands overlap in any order without flicker while walls still hide them. Per arcing pair in view: about a hundred quads a frame.
 */
public class ArcCollarRender implements BlockEntityRenderer<ArcCollarTile, ArcCollarRender.State>
{
    private static final int CORE_COLOR = 0xF2FAFF;
    private static final int GLOW_COLOR = 0x8CC4FF;
    private static final int HAZE_COLOR = 0x6A8CFF;
    private static final float CORE_WIDTH = 0.035F;
    private static final float GLOW_WIDTH = 0.12F;
    private static final float HAZE_WIDTH = 0.32F;
    private static final int CORE_ALPHA = 235;
    private static final int GLOW_ALPHA = 90;
    private static final int HAZE_ALPHA = 26;
    /** The second strand, as a share of the main bolt's brightness and width. */
    private static final float STRAND_SHARE = 0.55F;
    private static final float FORK_SHARE = 0.7F;

    private static final int BOLT_SEGMENTS = 12;
    private static final int FORK_SEGMENTS = 6;
    /** How far the bolt strays from its line at most, across and up. */
    private static final double BOLT_STRAY = 0.32;
    private static final double FORK_STRAY = 0.2;
    /** Off the collars' faces, so the bolt never lies on them. */
    private static final double FACE_GAP = 0.04;
    private static final int REJAG_TICKS = 2;
    /** How much the whole arc's brightness wavers between jags. */
    private static final float FLICKER = 0.3F;
    private static final int VIEW_DISTANCE = 64;
    private static final long SALT = 0xA5C0_D2A3L;

    public static class State extends BlockEntityRenderState
    {
        public boolean shown;
        public final List<Vec3[]> lines = new ArrayList<>();
        public final List<Float> shares = new ArrayList<>();
        public Vec3 camera = Vec3.ZERO;
        public float brightness;
    }

    public ArcCollarRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ArcCollarTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        state.lines.clear();
        state.shares.clear();
        var blockState = tile.getBlockState();
        if (!(tile.getLevel() instanceof ClientLevel level) || !(blockState.getBlock() instanceof ArcCollarBlock) || blockState.getValue(ArcCollarBlock.PHASE) != ArcCycle.Phase.ARC)
            return;
        boolean alongX = ArcCollarTile.alongX(blockState);
        var origin = Vec3.atLowerCornerOf(tile.getBlockPos());
        var from = tile.from(alongX).subtract(origin);
        var to = tile.to(alongX).subtract(origin);
        var axis = to.subtract(from).normalize();
        from = from.add(axis.scale(FACE_GAP));
        to = to.subtract(axis.scale(FACE_GAP));

        long jag = Math.floorDiv(level.getGameTime(), REJAG_TICKS);
        var random = new SplittableRandom(DaedalusHash.mix(SALT, tile.getBlockPos().asLong(), jag, SALT));
        var reached = level.getEntitiesOfClass(LivingEntity.class, tile.reach(alongX), entity -> tile.strikes(entity, alongX));
        var rod = tile.rod(reached, alongX);
        if (rod.isPresent())
        {
            var body = struckAt(rod.get(), partialTicks).subtract(origin);
            state.lines.add(jagged(from, body, BOLT_SEGMENTS, BOLT_STRAY, random));
            state.shares.add(1F);
            state.lines.add(jagged(to, body, BOLT_SEGMENTS, BOLT_STRAY, random));
            state.shares.add(1F);
        }
        else
        {
            state.lines.add(jagged(from, to, BOLT_SEGMENTS, BOLT_STRAY, random));
            state.shares.add(1F);
            state.lines.add(jagged(from, to, BOLT_SEGMENTS, BOLT_STRAY * 1.3, random));
            state.shares.add(STRAND_SHARE);
            forks(state, from.add(origin), to.add(origin), origin, reached, partialTicks, random);
        }
        state.camera = cameraPosition.subtract(origin);
        state.brightness = 1 - FLICKER * (float) random.nextDouble();
        state.shown = true;
    }

    /** A fork into each creature the arc strikes, from the nearest point of its line. */
    private static void forks(State state, Vec3 worldFrom, Vec3 worldTo, Vec3 origin, List<LivingEntity> reached, float partialTicks, SplittableRandom random)
    {
        for (var entity : reached)
        {
            var body = struckAt(entity, partialTicks);
            var leave = ArcCycle.nearestOnLine(worldFrom, worldTo, body);
            if (leave.distanceToSqr(body) < 0.04)
                continue;
            state.lines.add(jagged(leave.subtract(origin), body.subtract(origin), FORK_SEGMENTS, FORK_STRAY, random));
            state.shares.add(FORK_SHARE);
        }
    }

    private static Vec3 struckAt(LivingEntity entity, float partialTicks)
    {
        return entity.getPosition(partialTicks).add(0, entity.getBbHeight() * 0.55, 0);
    }

    /** A line from one point to another broken into segments, its inner points strayed across it, less near its ends so it meets them. */
    private static Vec3[] jagged(Vec3 from, Vec3 to, int segments, double stray, SplittableRandom random)
    {
        var line = to.subtract(from);
        var side = Math.abs(line.normalize().y) > 0.9 ? new Vec3(1, 0, 0) : line.cross(new Vec3(0, 1, 0)).normalize();
        var up = side.cross(line).normalize();
        var points = new Vec3[segments + 1];
        for (int index = 0; index <= segments; index++)
        {
            double along = index / (double) segments;
            double taper = Math.sin(Math.PI * along);
            double across = (random.nextDouble() * 2 - 1) * stray * taper;
            double lift = (random.nextDouble() * 2 - 1) * stray * taper;
            points[index] = from.add(line.scale(along)).add(side.scale(across)).add(up.scale(lift));
        }
        return points;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (int index = 0; index < state.lines.size(); index++)
            {
                var points = state.lines.get(index);
                float share = state.shares.get(index) * state.brightness;
                ribbon(pose, buffer, points, state.camera, HAZE_WIDTH * state.shares.get(index), HAZE_COLOR, HAZE_ALPHA * share);
                ribbon(pose, buffer, points, state.camera, GLOW_WIDTH * state.shares.get(index), GLOW_COLOR, GLOW_ALPHA * share);
                ribbon(pose, buffer, points, state.camera, CORE_WIDTH, CORE_COLOR, CORE_ALPHA * share);
            }
        });
    }

    /**
     * A strip along the points turned to the camera, each point's edges shared by the segments either side of it so it doesn't notch at the bends, and
     * narrowing to nothing at its ends.
     */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, Vec3 camera, float width, int color, float alpha)
    {
        int last = points.length - 1;
        var edges = new Vec3[points.length];
        for (int index = 0; index <= last; index++)
        {
            var tangent = points[Math.min(last, index + 1)].subtract(points[Math.max(0, index - 1)]);
            var side = tangent.cross(camera.subtract(points[index]));
            double length = side.length();
            double half = index == 0 || index == last ? width * 0.35 : width;
            edges[index] = length < 1.0E-6 ? Vec3.ZERO : side.scale(half / length);
        }
        int argb = ARGB.color(Math.clamp(Math.round(alpha), 0, 255), ARGB.red(color), ARGB.green(color), ARGB.blue(color));
        for (int index = 0; index < last; index++)
        {
            var a = points[index];
            var b = points[index + 1];
            vertex(pose, buffer, a.add(edges[index]), argb);
            vertex(pose, buffer, b.add(edges[index + 1]), argb);
            vertex(pose, buffer, b.subtract(edges[index + 1]), argb);
            vertex(pose, buffer, a.subtract(edges[index]), argb);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int argb)
    {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(argb);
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
