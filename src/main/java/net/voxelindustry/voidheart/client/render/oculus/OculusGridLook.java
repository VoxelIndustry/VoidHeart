package net.voxelindustry.voidheart.client.render.oculus;

import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * How the grid layer reads a flow, and what the eye rests on. Pure, so it is unit tested.
 * <ul>
 *     <li>An arc's ink climbs with its load, from a steel blue line through pale blue to white, turning amber only at its pylons' cap, so a
 *     warning stays one.</li>
 *     <li>Dashes run along a thread the way the current does, faster the more of the cap it carries.</li>
 *     <li>The amount of a thread shows only while the view ray passes within reach of it, the nearest one winning, and a gem within reach wins over
 *     any thread.</li>
 * </ul>
 */
final class OculusGridLook
{
    private static final float[] LOAD_STOPS  = { 0, 0.6F, 0.85F, 0.95F, 1 };
    private static final int[]   LOAD_COLORS = { 0x5A86B8, 0xBFDDF7, 0xF4FAFF, 0xF4FAFF, 0xF2B84C };

    /**
     * Hologram blocks per tick a mote runs along an arc barely carrying anything, and one at its cap.
     */
    static final float MOTE_SPEED_MIN = 0.0015F;
    static final float MOTE_SPEED_MAX = 0.03F;

    private OculusGridLook()
    {
    }

    /**
     * Share of a cap a flow takes, from 0 to 1.
     */
    static float load(long flow, long cap)
    {
        return cap <= 0 ? 0 : Math.clamp(Math.abs(flow) / (float) cap, 0, 1);
    }

    static int loadColor(float load)
    {
        for (int i = 1; i < LOAD_STOPS.length; i++)
        {
            if (load <= LOAD_STOPS[i])
            {
                float t = (load - LOAD_STOPS[i - 1]) / (LOAD_STOPS[i] - LOAD_STOPS[i - 1]);
                return ARGB.srgbLerp(Math.clamp(t, 0, 1), LOAD_COLORS[i - 1], LOAD_COLORS[i]) & 0xFFFFFF;
            }
        }
        return LOAD_COLORS[LOAD_COLORS.length - 1];
    }

    /**
     * Hologram blocks per tick, rising with the square root of the load so small flows still visibly move.
     */
    static float moteSpeed(float load)
    {
        return load <= 0 ? 0 : MOTE_SPEED_MIN + (MOTE_SPEED_MAX - MOTE_SPEED_MIN) * (float) Math.sqrt(load);
    }

    /**
     * Where the ray comes nearest to a segment.
     *
     * @param point    the nearest point of the segment
     * @param distance how far the ray passes from it
     */
    record Near(Vec3 point, double distance)
    {
    }

    /**
     * The nearest approach of a ray, going forward only, to a segment.
     */
    static Near nearest(Vec3 origin, Vec3 direction, Vec3 a, Vec3 b)
    {
        var dir = direction.normalize();
        var segment = b.subtract(a);
        var w = a.subtract(origin);
        double aa = segment.dot(segment);
        double ab = segment.dot(dir);
        double aw = segment.dot(w);
        double bw = dir.dot(w);
        double denominator = aa - ab * ab;
        double s = aa <= 1.0E-12 ? 0 : denominator <= 1.0E-12 ? 0 : Math.clamp((ab * bw - aw) / denominator, 0, 1);
        var point = a.add(segment.scale(s));
        double along = Math.max(0, point.subtract(origin).dot(dir));
        // The segment point nearest the ray's nearest point, then the ray point nearest that
        if (aa > 1.0E-12)
        {
            var onRay = origin.add(dir.scale(along));
            s = Math.clamp(onRay.subtract(a).dot(segment) / aa, 0, 1);
            point = a.add(segment.scale(s));
            along = Math.max(0, point.subtract(origin).dot(dir));
        }
        return new Near(point, point.distanceTo(origin.add(dir.scale(along))));
    }

    /**
     * How far off the ray a near point looks from the origin: its distance over how far away it lies, a near point never counted closer than a
     * quarter block.
     */
    static double angle(Vec3 origin, Near near)
    {
        return near.distance() / Math.max(0.25, near.point().distanceTo(origin));
    }

    /**
     * The nearest approach of a ray to a polyline whose missing points break it into pieces, judged by how near it looks from the origin, or null
     * when none of it is drawn. A far piece can pass farther from the ray in blocks and still look nearer.
     */
    static @Nullable Near nearest(Vec3 origin, Vec3 direction, List<@Nullable Vec3> points)
    {
        Near best = null;
        double bestAngle = Double.MAX_VALUE;
        for (int i = 1; i < points.size(); i++)
        {
            var a = points.get(i - 1);
            var b = points.get(i);
            if (a == null || b == null)
                continue;
            var near = nearest(origin, direction, a, b);
            double angle = angle(origin, near);
            if (angle < bestAngle)
            {
                best = near;
                bestAngle = angle;
            }
        }
        return best;
    }
}
