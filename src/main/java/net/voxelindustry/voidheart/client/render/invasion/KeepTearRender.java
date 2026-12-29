package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHold;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTearTile;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.Random;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's tear, held open in its maker's iron: a tall slit, one upright quad that {@code keep_tear.fsh} cuts to its shape and fills with cold depth and
 * the suture's stitches, inside three iron bands turning on one another like an armillary's, the outermost on an axle from the chamber's floor to its
 * roof. Closing, the bands slow to a stop, the slit draws shut, then the bands slip off the axle and fall flat on the floor, where they lie in the ruin.
 * <p>
 * The slit is opaque and writes depth, never culled, so both its faces show; the bands are solid iron taking the chamber's light. One quad and about
 * five hundred band faces a keep, nothing cached: there is one tear a keep.
 */
public class KeepTearRender implements BlockEntityRenderer<KeepTearTile, KeepTearRender.State>
{
    private static final Identifier IRON_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/iron.png");

    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/keep_tear"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/keep_tear"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/keep_tear"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    private static final RenderType SLIT = RenderType.create(MODID + "_keep_tear",
            RenderSetup.builder(PIPELINE).withTexture("Sampler0", IRON_TEXTURE).createRenderSetup());
    private static final RenderType IRON = RenderTypes.entitySolid(IRON_TEXTURE);

    /** The slit, in blocks, its middle at the block's middle. */
    private static final float SLIT_WIDTH  = 0.85F;
    private static final float SLIT_HEIGHT = 3.0F;
    /** Room past its edges for the stitches' ends. */
    private static final float SLIT_MARGIN = 0.32F;
    private static final int   SIZE_UNITS  = 64;

    /** The bands, outermost first: radius, half thickness, links, and how fast each turns on the last, in radians a tick. */
    private static final float[] RADII  = { 2.3F, 1.95F, 1.65F };
    private static final float[] HALVES = { 0.095F, 0.085F, 0.075F };
    private static final int[]   LINKS  = { 32, 28, 24 };
    private static final float[] SPEEDS = { 0.018F, -0.029F, 0.043F };
    /** Every so many links a band swells into a collar. */
    private static final int     COLLAR_EVERY  = 4;
    private static final float   COLLAR_GROWTH = 1.4F;
    private static final float   AXLE_HALF     = 0.07F;
    private static final float   PIN_HALF      = 0.055F;
    /** How far the texture repeats per block along a band. */
    private static final float   UV_PER_BLOCK  = 1F;
    /** Where the fallen bands lie, scattered at most this far, each turned its own way. */
    private static final float   SCATTER       = 0.18F;

    private static final int VIEW_DISTANCE = 160;

    public static class State extends BlockEntityRenderState
    {
        float open;
        float sutured;
        boolean pouring;
        long  seed;
        float yaw;
        float[] angles = new float[3];
        float fallen;
        boolean closed;
    }

    public KeepTearRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(KeepTearTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.seed = tile.seed();
        int[] out = KeepPlan.turned(0, 1, KeepPlan.of(tile.seed()).turns());
        state.yaw = (float) Math.atan2(-out[0], out[1]);
        state.sutured = tile.sutured();
        state.pouring = tile.held() && tile.sutured() < 1;
        state.closed = tile.isClosed();

        // Kept in double, as a float clock steps in a world some days old
        long gameTime = tile.getLevel() == null ? 0 : tile.getLevel().getGameTime();
        double turned = GameClock.exact(gameTime, partialTicks);
        state.open = 1;
        state.fallen = 0;
        if (tile.closingSince() >= 0)
        {
            float since = (float) Math.max(0, gameTime - tile.closingSince() + (double) partialTicks);
            // The angle they turned to, slowing as they stop: the integral of their slowing speed
            float stop = KeepBalance.BANDS_STOP;
            float left = 1 - Math.min(since, stop) / stop;
            turned = (double) tile.closingSince() + stop / 3 * (1 - left * left * left);
            state.open = 1 - KeepHold.shut(since);
            state.fallen = state.closed ? 1 : KeepHold.fallen(since);
        }
        for (int ring = 0; ring < 3; ring++)
            state.angles[ring] = (float) (turned * SPEEDS[ring] % (Math.PI * 2)) + ring * 1.3F;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        submitAxle(state, poseStack, collector);
        submitBands(state, poseStack, collector);
        if (state.open > 0)
            submitSlit(state, poseStack, collector);
        poseStack.popPose();
    }

    private static void submitSlit(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float normalX = -Mth.sin(state.yaw), normalZ = Mth.cos(state.yaw);
        float rightX = normalZ, rightZ = -normalX;
        float half = SLIT_WIDTH / 2 + SLIT_MARGIN;
        float foot = -SLIT_HEIGHT / 2;
        int color = ARGB.colorFromFloat(1, state.open, state.sutured, state.pouring ? 1 : 0);
        int seedU = (int) (state.seed & 0x7FFF), seedV = (int) (state.seed >>> 15 & 0x7FFF);
        int size = Math.round(SLIT_WIDTH * SIZE_UNITS) | Math.round(SLIT_HEIGHT * SIZE_UNITS) << 16;
        collector.submitCustomGeometry(poseStack, SLIT, (pose, buffer) ->
        {
            for (int corner = 0; corner < 4; corner++)
            {
                float u = (corner == 1 || corner == 2) ? half : -half;
                float v = corner >= 2 ? SLIT_HEIGHT : 0;
                buffer.addVertex(pose, rightX * u, foot + v, rightZ * u)
                        .setColor(color)
                        .setUv(u, v)
                        .setUv1(seedU, seedV)
                        .setLight(size)
                        .setNormal(pose, normalX, 0, normalZ);
            }
        });
    }

    /** The outermost band's axle, from the floor up to its foot and from its head up to the roof. It stays when the bands fall. */
    private static void submitAxle(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float floor = KeepPlan.CHAMBER_FEET - KeepPlan.TEAR_Y - 0.5F;
        float roof = KeepPlan.KEEP_ROOF - KeepPlan.TEAR_Y - 0.5F;
        float reach = RADII[0] + HALVES[0];
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, IRON, (pose, buffer) ->
        {
            box(pose, buffer, -AXLE_HALF, floor, -AXLE_HALF, AXLE_HALF, -reach, AXLE_HALF, light);
            box(pose, buffer, -AXLE_HALF, reach, -AXLE_HALF, AXLE_HALF, roof, AXLE_HALF, light);
            // Collars where it meets the floor and the roof
            box(pose, buffer, -AXLE_HALF * 2.2F, floor, -AXLE_HALF * 2.2F, AXLE_HALF * 2.2F, floor + 0.12F, AXLE_HALF * 2.2F, light);
            box(pose, buffer, -AXLE_HALF * 2.2F, roof - 0.12F, -AXLE_HALF * 2.2F, AXLE_HALF * 2.2F, roof, AXLE_HALF * 2.2F, light);
        });
    }

    /**
     * The bands, each turning on the one outside it: the outermost about the axle, the middle about the outermost's level axis, the innermost about the
     * middle's upright one. Falling, each slips toward lying flat where it lands.
     */
    private static void submitBands(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var random = new Random(state.seed ^ 0x62616E64L);
        var frame = new Quaternionf().rotateY(state.yaw);
        float rest = KeepPlan.CHAMBER_FEET - KeepPlan.TEAR_Y - 0.5F;
        for (int ring = 0; ring < 3; ring++)
        {
            frame = switch (ring)
            {
                case 0 -> frame.rotateY(state.angles[0]);
                case 1 -> frame.rotateX(state.angles[1]);
                default -> frame.rotateY(state.angles[2]);
            };
            float scatterX = (random.nextFloat() * 2 - 1) * SCATTER, scatterZ = (random.nextFloat() * 2 - 1) * SCATTER;
            float lyingYaw = random.nextFloat() * Mth.TWO_PI;
            var pose = new Quaternionf(frame);
            float drop = 0;
            if (state.fallen > 0)
            {
                // Flat is the band's own plane laid on the floor
                var flat = new Quaternionf().rotateY(lyingYaw).rotateX(Mth.HALF_PI);
                pose.slerp(flat, state.fallen);
                drop = state.fallen;
            }
            poseStack.pushPose();
            poseStack.translate(scatterX * drop, (rest + HALVES[ring]) * drop, scatterZ * drop);
            poseStack.rotate(pose);
            int finalRing = ring;
            int light = state.lightCoords;
            collector.submitCustomGeometry(poseStack, IRON, (matrix, buffer) ->
            {
                band(matrix, buffer, finalRing, light);
                if (state.fallen <= 0 && finalRing > 0)
                    pins(matrix, buffer, finalRing, light);
            });
            poseStack.popPose();
        }
    }

    private static void band(PoseStack.Pose pose, VertexConsumer buffer, int ring, int light)
    {
        int links = LINKS[ring];
        for (int link = 0; link < links; link++)
        {
            float half = HALVES[ring] * (link % COLLAR_EVERY == 0 ? COLLAR_GROWTH : 1);
            link(pose, buffer, link * Mth.TWO_PI / links, (link + 1) * Mth.TWO_PI / links, RADII[ring], half, light);
        }
    }

    /**
     * The two pins a band turns on inside the one outside it, along its axis of turning: the middle's level, the innermost's upright.
     */
    private static void pins(PoseStack.Pose pose, VertexConsumer buffer, int ring, int light)
    {
        float from = RADII[ring] + HALVES[ring];
        float to = RADII[ring - 1] - HALVES[ring - 1] * 0.5F;
        for (int side = -1; side <= 1; side += 2)
        {
            float a = Math.min(side * from, side * to), b = Math.max(side * from, side * to);
            if (ring == 1)
                box(pose, buffer, a, -PIN_HALF, -PIN_HALF, b, PIN_HALF, PIN_HALF, light);
            else
                box(pose, buffer, -PIN_HALF, a, -PIN_HALF, PIN_HALF, b, PIN_HALF, light);
        }
    }

    /** One link of a band: a cuboid bent to follow it, in the plane z = 0, its faces wound counter-clockwise seen from outside. */
    private static void link(PoseStack.Pose pose, VertexConsumer buffer, float from, float to, float radius, float half, int light)
    {
        float in = radius - half, out = radius + half;
        float c0 = Mth.cos(from), s0 = Mth.sin(from), c1 = Mth.cos(to), s1 = Mth.sin(to);
        float u = (to - from) * radius * UV_PER_BLOCK;
        float v = 2 * half * UV_PER_BLOCK;
        float mid = (from + to) / 2;
        float nx = Mth.cos(mid), ny = Mth.sin(mid);
        // Outer
        quad(pose, buffer, c0 * out, s0 * out, -half, c1 * out, s1 * out, -half, c1 * out, s1 * out, half, c0 * out, s0 * out, half, u, v, light, nx, ny, 0);
        // Inner
        quad(pose, buffer, c0 * in, s0 * in, half, c1 * in, s1 * in, half, c1 * in, s1 * in, -half, c0 * in, s0 * in, -half, u, v, light, -nx, -ny, 0);
        // Front and back
        quad(pose, buffer, c0 * in, s0 * in, half, c0 * out, s0 * out, half, c1 * out, s1 * out, half, c1 * in, s1 * in, half, v, u, light, 0, 0, 1);
        quad(pose, buffer, c1 * in, s1 * in, -half, c1 * out, s1 * out, -half, c0 * out, s0 * out, -half, c0 * in, s0 * in, -half, v, u, light, 0, 0, -1);
        // Ends, which show where a collar swells
        quad(pose, buffer, c0 * in, s0 * in, -half, c0 * out, s0 * out, -half, c0 * out, s0 * out, half, c0 * in, s0 * in, half, v, v, light, s0, -c0, 0);
        quad(pose, buffer, c1 * in, s1 * in, half, c1 * out, s1 * out, half, c1 * out, s1 * out, -half, c1 * in, s1 * in, -half, v, v, light, -s1, c1, 0);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int light)
    {
        float dx = (x1 - x0) * UV_PER_BLOCK, dy = (y1 - y0) * UV_PER_BLOCK, dz = (z1 - z0) * UV_PER_BLOCK;
        quad(pose, buffer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, dx, dy, light, 0, 0, 1);
        quad(pose, buffer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, dx, dy, light, 0, 0, -1);
        quad(pose, buffer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, dz, dy, light, -1, 0, 0);
        quad(pose, buffer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, dz, dy, light, 1, 0, 0);
        quad(pose, buffer, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, dx, dz, light, 0, 1, 0);
        quad(pose, buffer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, dx, dz, light, 0, -1, 0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             float uMax, float vMax, int light, float nx, float ny, float nz)
    {
        vertex(pose, buffer, x0, y0, z0, 0, vMax, light, nx, ny, nz);
        vertex(pose, buffer, x1, y1, z1, uMax, vMax, light, nx, ny, nz);
        vertex(pose, buffer, x2, y2, z2, uMax, 0, light, nx, ny, nz);
        vertex(pose, buffer, x3, y3, z3, 0, 0, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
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
