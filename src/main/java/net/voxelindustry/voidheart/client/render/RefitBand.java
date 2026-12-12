package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The mark of a refitted unit of the Underway: a lit teal band girding it, so it is told from the rest at a glance. The band is a ring of quads
 * just outside the unit's box, its middle lit and its rims darker, breathing slowly.
 * <p>
 * Drawn with {@link VoidHeartRenderTypes#MARKER}: blended rather than added, so its teal holds against a lit room, and depth tested without
 * writing depth, so the unit's own body hides the far side of the ring. A few dozen quads a unit, built each frame.
 */
public final class RefitBand
{
    private static final int SEGMENTS = 16;
    /** The teal of the glyph bands, brighter where the band is lit. */
    private static final int CORE_COLOR = 0x5FF2D6;
    private static final int RIM_COLOR = 0x1E6E62;
    private static final int CORE_ALPHA = 220;
    private static final int RIM_ALPHA = 200;
    private static final float CORE_HEIGHT = 1.5F / 16;
    private static final float RIM_HEIGHT = 0.75F / 16;
    /** How far outside the unit's box it stands, so it never meets the model. */
    private static final float CLEARANCE = 0.05F;
    private static final float BREATH_RATE = 0.08F;
    private static final float BREATH_DEPTH = 0.25F;

    private RefitBand()
    {
    }

    /**
     * A ring round a machine that is about as deep as it is wide.
     *
     * @param centerY   how high over the pose's origin the band's middle runs
     * @param halfWidth how far out from its middle the machine's body reaches at that height, which the band stands just outside of
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, float centerY, float halfWidth, float ticks)
    {
        submit(poseStack, collector, centerY, halfWidth, halfWidth, true, ticks);
    }

    /**
     * A band round a box, for a machine much longer than it is wide, which a ring would cut through. The pose must already face the way the
     * machine does, its length along z.
     */
    public static void submitBox(PoseStack poseStack, SubmitNodeCollector collector, float centerY, float halfAcross, float halfAlong, float ticks)
    {
        submit(poseStack, collector, centerY, halfAcross, halfAlong, false, ticks);
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, float centerY, float halfX, float halfZ, boolean round, float ticks)
    {
        float x = halfX + CLEARANCE;
        float z = halfZ + CLEARANCE;
        float breath = 1 - BREATH_DEPTH * (0.5F + 0.5F * Mth.sin(ticks * BREATH_RATE));
        int core = ARGB.color(Math.round(CORE_ALPHA * breath), CORE_COLOR);
        int rim = ARGB.color(RIM_ALPHA, RIM_COLOR);
        float coreLow = centerY - CORE_HEIGHT / 2;
        float coreHigh = centerY + CORE_HEIGHT / 2;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            band(pose, buffer, round, x, z, coreLow - RIM_HEIGHT, coreLow, rim);
            band(pose, buffer, round, x, z, coreLow, coreHigh, core);
            band(pose, buffer, round, x, z, coreHigh, coreHigh + RIM_HEIGHT, rim);
        });
    }

    private static void band(PoseStack.Pose pose, VertexConsumer buffer, boolean round, float x, float z, float low, float high, int color)
    {
        if (round)
            ring(pose, buffer, x, low, high, color);
        else
            box(pose, buffer, x, z, low, high, color);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float low, float high, int color)
    {
        float[][] corners = { { -x, -z }, { x, -z }, { x, z }, { -x, z } };
        for (int side = 0; side < corners.length; side++)
        {
            var from = corners[side];
            var to = corners[(side + 1) % corners.length];
            buffer.addVertex(pose, from[0], low, from[1]).setColor(color);
            buffer.addVertex(pose, to[0], low, to[1]).setColor(color);
            buffer.addVertex(pose, to[0], high, to[1]).setColor(color);
            buffer.addVertex(pose, from[0], high, from[1]).setColor(color);
        }
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, float radius, float low, float high, int color)
    {
        for (int segment = 0; segment < SEGMENTS; segment++)
        {
            float a0 = Mth.TWO_PI * segment / SEGMENTS;
            float a1 = Mth.TWO_PI * (segment + 1) / SEGMENTS;
            float x0 = Mth.cos(a0) * radius;
            float z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float z1 = Mth.sin(a1) * radius;
            buffer.addVertex(pose, x0, low, z0).setColor(color);
            buffer.addVertex(pose, x1, low, z1).setColor(color);
            buffer.addVertex(pose, x1, high, z1).setColor(color);
            buffer.addVertex(pose, x0, high, z0).setColor(color);
        }
    }
}
