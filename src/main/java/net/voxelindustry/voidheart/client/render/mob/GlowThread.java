package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * A taut thread of light between two points, a strip of flat quads each turned about its own length to face the eye, for
 * {@link net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes#GLOW}. It wavers a little halfway, held at both ends, light runs along it in
 * pulses, and its last stretch, at its end, burns brighter. A thread is usually drawn twice, a wide faint halo under a narrow bright core.
 */
public final class GlowThread
{
    /**
     * How a thread wavers and how light runs along it.
     *
     * @param segments          quads along it
     * @param waver             how far it sways halfway, in blocks
     * @param pulseSpacing      blocks between its pulses
     * @param pulseRate         how fast they run from its start to its end; below 0 they run from its end back to its start
     * @param pulseDepth        how deep it dims between pulses
     * @param tipLength         blocks of its end that burn brighter, by tipBoost
     * @param halfWidthPerBlock widening with distance from the eye, so a far thread stays about a pixel wide
     */
    public record Look(int segments, float waver, float waverRate, float pulseSpacing, float pulseRate, float pulseDepth, float tipLength, float tipBoost,
                       float halfWidthPerBlock)
    {
    }

    private GlowThread()
    {
    }

    /** One strip of the thread from start to end, eye being the camera in the same frame. */
    public static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f start, Vector3f end, float age, Look look, int color, float alpha,
                             float halfWidth)
    {
        float length = start.distance(end);
        if (length < 1.0E-3F)
            return;
        var previous = new Vector3f();
        var next = new Vector3f();
        float previousAlpha = 0;
        for (int s = 0; s <= look.segments(); s++)
        {
            float along = s / (float) look.segments();
            next.set(start).lerp(end, along);
            // Taut, it wavers only a little halfway, held where it leaves and where it is tied
            float hold = Mth.sin(along * Mth.PI);
            next.add(Mth.sin(age * look.waverRate() + along * 6.1F) * look.waver() * hold,
                    Mth.cos(age * look.waverRate() * 0.8F + along * 4.7F) * look.waver() * hold, 0);
            float pulse = 0.5F + 0.5F * Mth.sin(along * length / look.pulseSpacing() * Mth.TWO_PI - age * look.pulseRate());
            float tip = (1 - along) * length < look.tipLength() ? look.tipBoost() : 1;
            float a = Math.min(1, alpha * (1 - look.pulseDepth() * pulse) * tip);
            if (s > 0)
                segment(pose, buffer, eye, previous, previousAlpha, next, a, color, halfWidth, look.halfWidthPerBlock());
            previous.set(next);
            previousAlpha = a;
        }
    }

    /** A flat quad along the line, turned about its own length to face the eye. */
    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, float alphaA, Vector3f b, float alphaB, int color,
                                float halfWidth, float halfWidthPerBlock)
    {
        var along = new Vector3f(b).sub(a);
        var middle = new Vector3f(a).add(b).mul(0.5F);
        var toEye = new Vector3f(eye).sub(middle);
        float half = halfWidth + toEye.length() * halfWidthPerBlock;
        var side = along.cross(toEye, new Vector3f());
        if (side.lengthSquared() < 1.0E-10F)
            return;
        side.normalize(half);

        int colorA = ARGB.color(Math.round(alphaA * 255), color);
        int colorB = ARGB.color(Math.round(alphaB * 255), color);
        buffer.addVertex(pose, a.x - side.x, a.y - side.y, a.z - side.z).setColor(colorA);
        buffer.addVertex(pose, a.x + side.x, a.y + side.y, a.z + side.z).setColor(colorA);
        buffer.addVertex(pose, b.x + side.x, b.y + side.y, b.z + side.z).setColor(colorB);
        buffer.addVertex(pose, b.x - side.x, b.y - side.y, b.z - side.z).setColor(colorB);
    }
}
