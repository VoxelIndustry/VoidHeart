package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The faint ring of light a Gunlayer's aiming line lays on each rib its round will glance off: an amber annulus flat on the iron's face, a hair out from
 * it, pulsing as the line is laid and brightening once it no longer follows.
 * <p>
 * Drawn with {@link VoidHeartRenderTypes#MARKER}: blended so its amber holds in a lit room, depth tested without writing depth, and lifted off the face so
 * it never fights the block for depth. Thirty-two quads.
 */
public final class GlanceRing
{
    private static final int SEGMENTS = 16;
    private static final float OUTER = 0.3F;
    private static final float INNER = 0.22F;
    /** How far out from the face it is drawn. */
    private static final float LIFT = 0.02F;
    private static final int COLOR = 0xF0A030;
    private static final int LOCKED_COLOR = 0xFFD890;
    private static final int ALPHA = 90;
    private static final int LOCKED_ALPHA = 190;
    private static final float PULSE_RATE = 0.5F;
    private static final float PULSE_DEPTH = 0.4F;

    private GlanceRing()
    {
    }

    /**
     * @param axis     the axis the face lies across, 0 x, 1 y, 2 z, with the pose at the point the round strikes it
     * @param positive whether the face looks the positive way along it
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, int axis, boolean positive, boolean locked, float ticks)
    {
        float pulse = locked ? 1 : 1 - PULSE_DEPTH * (0.5F + 0.5F * Mth.sin(ticks * PULSE_RATE));
        int color = ARGB.color(Math.round((locked ? LOCKED_ALPHA : ALPHA) * pulse), locked ? LOCKED_COLOR : COLOR);
        float lift = positive ? LIFT : -LIFT;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int step = 0; step < SEGMENTS; step++)
            {
                float a0 = Mth.TWO_PI * step / SEGMENTS;
                float a1 = Mth.TWO_PI * (step + 1) / SEGMENTS;
                vertex(pose, buffer, axis, lift, Mth.cos(a0) * INNER, Mth.sin(a0) * INNER, color);
                vertex(pose, buffer, axis, lift, Mth.cos(a1) * INNER, Mth.sin(a1) * INNER, color);
                vertex(pose, buffer, axis, lift, Mth.cos(a1) * OUTER, Mth.sin(a1) * OUTER, color);
                vertex(pose, buffer, axis, lift, Mth.cos(a0) * OUTER, Mth.sin(a0) * OUTER, color);
            }
        });
    }

    /** A point of the ring: across the face's two other axes, lifted off it along its own. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int axis, float lift, float u, float v, int color)
    {
        switch (axis)
        {
            case 0 -> buffer.addVertex(pose, lift, u, v).setColor(color);
            case 1 -> buffer.addVertex(pose, u, lift, v).setColor(color);
            default -> buffer.addVertex(pose, u, v, lift).setColor(color);
        }
    }
}
