package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierOrreryTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Great Orrery hung from the crown of the Orrery Hall's dome: a rod down to a glowing sun, and round it brass rings each carrying a dark
 * planet on an arm, every arm turning at its own slow pace. About three hundred boxes a frame, only drawn within the hall's reach.
 */
public class AtelierOrreryRender implements BlockEntityRenderer<AtelierOrreryTile, AtelierOrreryRender.State>
{
    private static final Identifier BRASS_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/brass.png");
    /** Each ring's planet its own world: ember, ice, a banded giant, verdigris, and the void world outermost. */
    private static final Identifier[] PLANET_TEXTURES = new Identifier[5];
    /** The banded giant wears a ring of its own, this much wider than it. */
    private static final int RINGED = 2;
    private static final float PLANET_RING = 1.9F;
    private static final int PLANET_RING_SEGMENTS = 24;
    private static final float FINIAL = 0.3F;
    private static final Identifier SUN_TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/lamp_lit.png");
    private static final Identifier DARK_SUN       = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/lamp_off.png");
    /** Once woken, how long the arms take to come up to speed and the sun to brighten, in seconds. */
    private static final float SPIN_UP = 4;
    /** Once the Mess bares its core: how much faster than its usual pace the orrery comes to turn, and over how many seconds. */
    private static final float HASTE_EXTRA = 1.5F, HASTE_RAMP = 3;
    /** How long it takes to slow to a stand once the Mess falls, in seconds. */
    private static final float STOP_SECONDS = 6;
    private static final float BRIGHTEN = 2;

    /** How far under the boss the sun hangs, in blocks. */
    private static final float SUN_DROP = 21;
    private static final float SUN_RADIUS = 1.6F;
    private static final float ROD = 0.16F;
    private static final float RING_HALF = 0.09F;
    private static final float ARM_HALF = 0.07F;
    private static final int RING_SEGMENTS = 48;
    /** Each ring: its radius, how far under the sun's middle it hangs, its planet's half size and how many seconds its arm takes round. */
    private static final float[][] RINGS = {
            { 4F, -0.6F, 0.5F, 24 },
            { 7.5F, 0.4F, 0.8F, 38 },
            { 11F, 1.2F, 1.2F, 57 },
            { 14.5F, 2F, 0.9F, 83 },
            { 18F, 2.8F, 1.6F, 120 },
    };
    /** Light the orrery is drawn at: the hall's lamps are far below it, so it would be black by the world's light. */
    private static final int LIGHT = LightCoordsUtil.pack(9, 0);
    private static final int WHITE = 0xFFFFFFFF;
    private static final int VIEW_DISTANCE = 128;

    public static class State extends BlockEntityRenderState
    {
        /** How far round its arms have come, in seconds turning at full speed; 0 while asleep. In double, since one long awake has turned for days. */
        double seconds;
        /** The sun's light, from the orrery's own to full as it brightens. */
        int sunLight = LIGHT;
        boolean awake;
    }

    public AtelierOrreryRender(BlockEntityRendererProvider.Context context)
    {
    }

    static
    {
        for (int planet = 0; planet < PLANET_TEXTURES.length; planet++)
            PLANET_TEXTURES[planet] = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/prop/planet_" + planet + ".png");
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(AtelierOrreryTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.awake = tile.isAwake() && tile.getLevel() != null;
        if (!state.awake)
        {
            state.seconds = 0;
            state.sunLight = LIGHT;
            return;
        }
        float since = Math.max(0, (tile.getLevel().getGameTime() - tile.getWokeAt() + partialTicks) / 20F);
        long now = tile.getLevel().getGameTime();
        state.seconds = turned(tile, now, partialTicks);
        int block = Math.round(LightCoordsUtil.block(LIGHT) + (15 - LightCoordsUtil.block(LIGHT)) * Math.min(1, since / BRIGHTEN));
        state.sunLight = LightCoordsUtil.pack(block, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(BRASS_TEXTURE), (pose, buffer) ->
        {
            var turning = new PoseStack();
            turning.last().pose().set(pose.pose());
            turning.last().normal().set(pose.normal());
            // The spindle runs from the boss down through the sun to below the lowest arm, which every arm turns on
            float bottom = lowestArm() - FINIAL;
            AtelierGeometry.box(turning.last(), buffer, -ROD, bottom, -ROD, ROD, 0, ROD, WHITE, LIGHT);
            AtelierGeometry.box(turning.last(), buffer, -FINIAL, bottom - FINIAL, -FINIAL, FINIAL, bottom, FINIAL, WHITE, LIGHT);
            for (float[] ring : RINGS)
            {
                float y = -SUN_DROP - ring[1];
                float length = (float) (Math.PI * ring[0] / RING_SEGMENTS) * 1.08F;
                for (int segment = 0; segment < RING_SEGMENTS; segment++)
                {
                    turning.pushPose();
                    turning.rotate(Axis.YP.rotation((float) (Math.PI * 2 * segment / RING_SEGMENTS)));
                    AtelierGeometry.box(turning.last(), buffer, ring[0] - RING_HALF, y - RING_HALF, -length, ring[0] + RING_HALF, y + RING_HALF, length, WHITE, LIGHT);
                    turning.popPose();
                }
                turning.pushPose();
                turning.rotate(Axis.YP.rotation(angle(state, ring)));
                AtelierGeometry.box(turning.last(), buffer, ROD, y + RING_HALF, -ARM_HALF, ring[0], y + RING_HALF + 2 * ARM_HALF, ARM_HALF, WHITE, LIGHT);
                AtelierGeometry.box(turning.last(), buffer, ring[0] - ARM_HALF, y + RING_HALF + 2 * ARM_HALF, -ARM_HALF, ring[0] + ARM_HALF, y + ring[2] + 0.5F, ARM_HALF, WHITE,
                        LIGHT);
                if (ring == RINGS[RINGED])
                    planetRing(turning, buffer, ring, y + 2 * ring[2] + 0.5F);
                turning.popPose();
            }
        });
        for (int planet = 0; planet < RINGS.length; planet++)
        {
            float[] ring = RINGS[planet];
            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(PLANET_TEXTURES[planet]), (pose, buffer) ->
            {
                var turning = new PoseStack();
                turning.last().pose().set(pose.pose());
                turning.last().normal().set(pose.normal());
                turning.rotate(Axis.YP.rotation(angle(state, ring)));
                sphere(turning.last(), buffer, ring[0], -SUN_DROP - ring[1] + 2 * ring[2] + 0.5F, 0, ring[2], LIGHT);
            });
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(state.awake ? SUN_TEXTURE : DARK_SUN), (pose, buffer) ->
                sphere(pose, buffer, 0, -SUN_DROP, 0, SUN_RADIUS, state.sunLight));
        poseStack.popPose();
    }

    /**
     * @return how far its arms have come by now, counted in seconds at its usual pace: spun up from waking, held back while the alarm brakes it,
     * faster once hastened, and once stopped slowing evenly from the pace it had to a stand
     */
    private static double turned(AtelierOrreryTile tile, long now, float partialTicks)
    {
        long until = tile.isStopped() ? Math.min(now, tile.getStoppedAt()) : now;
        float extra = tile.isStopped() && now > tile.getStoppedAt() ? 0 : partialTicks;
        double since = Math.max(0, GameClock.exact(until - tile.getWokeAt(), extra) / 20);
        double turned = spunUp(since, SPIN_UP);
        double pace = Math.min(1, since / SPIN_UP);
        turned -= tile.brakeLost(until, extra) / 20F;
        pace -= tile.brakeBite(until, extra);
        if (tile.isHastened())
        {
            double hastened = Math.max(0, GameClock.exact(until - tile.getHastenedAt(), extra) / 20);
            turned += HASTE_EXTRA * spunUp(hastened, HASTE_RAMP);
            pace += HASTE_EXTRA * Math.min(1, hastened / HASTE_RAMP);
        }
        if (tile.isStopped() && now >= tile.getStoppedAt())
        {
            float slowing = Math.min(STOP_SECONDS, (now - tile.getStoppedAt() + partialTicks) / 20F);
            turned += pace * slowing - pace * slowing * slowing / (2 * STOP_SECONDS);
        }
        return turned;
    }

    /** @return how far something speeding up evenly to full over {@code rampSeconds} has gone, counted in seconds at full speed */
    static double spunUp(double seconds, double rampSeconds)
    {
        return seconds < rampSeconds ? seconds * seconds / (2 * rampSeconds) : seconds - rampSeconds / 2;
    }

    private static float lowestArm()
    {
        float lowest = 0;
        for (float[] ring : RINGS)
            lowest = Math.min(lowest, -SUN_DROP - ring[1]);
        return lowest;
    }

    /** A thin flat ring round a planet, at its middle, its links meeting edge to edge so no two faces lie over each other. */
    private static void planetRing(PoseStack turning, com.mojang.blaze3d.vertex.VertexConsumer buffer, float[] ring, float y)
    {
        float radius = ring[2] * PLANET_RING;
        turning.pushPose();
        turning.translate(ring[0], y, 0);
        turning.rotate(Axis.XP.rotationDegrees(90));
        for (int segment = 0; segment < PLANET_RING_SEGMENTS; segment++)
        {
            float from = (float) (Math.PI * 2 * segment / PLANET_RING_SEGMENTS), to = (float) (Math.PI * 2 * (segment + 1) / PLANET_RING_SEGMENTS);
            AtelierGeometry.link(turning.last(), buffer, from, to, radius, 0.12F, -0.03F, 0.03F, WHITE, LIGHT);
        }
        turning.popPose();
    }

    private static float angle(State state, float[] ring)
    {
        return (float) (Math.PI * 2 * (state.seconds % ring[3]) / ring[3]);
    }

    /** A ball of three crossed boxes, the way the props are rounded. */
    private static void sphere(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, float x, float y, float z, float radius, int light)
    {
        float inner = radius * 0.62F;
        AtelierGeometry.box(pose, buffer, x - inner, y - radius, z - inner, x + inner, y + radius, z + inner, WHITE, light);
        AtelierGeometry.box(pose, buffer, x - radius, y - inner, z - inner, x - inner, y + inner, z + inner, WHITE, light);
        AtelierGeometry.box(pose, buffer, x + inner, y - inner, z - inner, x + radius, y + inner, z + inner, WHITE, light);
        AtelierGeometry.box(pose, buffer, x - inner, y - inner, z - radius, x + inner, y + inner, z - inner, WHITE, light);
        AtelierGeometry.box(pose, buffer, x - inner, y - inner, z + inner, x + inner, y + inner, z + radius, WHITE, light);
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
