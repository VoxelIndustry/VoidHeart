package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The amber ring round whom a Marshal has marked: a band of dashes at their waist, turning slowly, over a thinner whole ring at their feet, both
 * pulsing as its lamp would. It tells the marked player and their party who the section hunts.
 * <p>
 * Drawn with {@link VoidHeartRenderTypes#MARKER}, as {@link RefitBand} is: blended so its amber holds in a lit room, depth tested without writing depth,
 * so walls and the player's own body hide it where they stand in front of it. About sixty quads, built each frame.
 */
public final class MarshalMarkRing
{
    private static final int DASHES = 12;
    /** How much of each dash's arc is lit; the rest is the gap before the next. */
    private static final float DASH_FILL = 0.6F;
    private static final int DASH_STEPS = 3;
    private static final int FOOT_SEGMENTS = 24;
    /** The amber of its lamp and of the fort's aiming lines. */
    private static final int COLOR = 0xFFB040;
    private static final int RIM_COLOR = 0x8A4A10;
    private static final int ALPHA = 230;
    private static final int FOOT_ALPHA = 170;
    private static final float WAIST = 0.55F;
    private static final float BAND_HEIGHT = 2.5F / 16;
    private static final float RIM_HEIGHT = 0.75F / 16;
    private static final float FOOT_HEIGHT = 1F / 16;
    private static final float FOOT_LIFT = 0.05F;
    /** How far outside their box it stands. */
    private static final float CLEARANCE = 0.3F;
    private static final float TURN_RATE = 0.03F;
    private static final float PULSE_RATE = 0.4F;
    private static final float PULSE_DEPTH = 0.35F;

    private MarshalMarkRing()
    {
    }

    /**
     * @param width  how wide whom it marked is
     * @param height how tall they are
     * @param ticks  the age the ring turns and pulses by
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, float width, float height, float ticks)
    {
        float radius = width / 2 + CLEARANCE;
        float pulse = 1 - PULSE_DEPTH * (0.5F + 0.5F * Mth.sin(ticks * PULSE_RATE));
        int core = ARGB.color(Math.round(ALPHA * pulse), COLOR);
        int rim = ARGB.color(Math.round(ALPHA * pulse), RIM_COLOR);
        int foot = ARGB.color(Math.round(FOOT_ALPHA * pulse), COLOR);
        float middle = height * WAIST;
        float low = middle - BAND_HEIGHT / 2;
        float high = middle + BAND_HEIGHT / 2;
        float turn = ticks * TURN_RATE;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int dash = 0; dash < DASHES; dash++)
            {
                float from = turn + Mth.TWO_PI * dash / DASHES;
                float to = from + Mth.TWO_PI * DASH_FILL / DASHES;
                arc(pose, buffer, radius, from, to, DASH_STEPS, low - RIM_HEIGHT, low, rim);
                arc(pose, buffer, radius, from, to, DASH_STEPS, low, high, core);
                arc(pose, buffer, radius, from, to, DASH_STEPS, high, high + RIM_HEIGHT, rim);
            }
            arc(pose, buffer, radius, 0, Mth.TWO_PI, FOOT_SEGMENTS, FOOT_LIFT, FOOT_LIFT + FOOT_HEIGHT, foot);
        });
    }

    private static void arc(PoseStack.Pose pose, VertexConsumer buffer, float radius, float from, float to, int steps, float low, float high, int color)
    {
        for (int step = 0; step < steps; step++)
        {
            float a0 = Mth.lerp((float) step / steps, from, to);
            float a1 = Mth.lerp((float) (step + 1) / steps, from, to);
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
