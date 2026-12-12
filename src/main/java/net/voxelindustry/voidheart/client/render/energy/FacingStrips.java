package net.voxelindustry.voidheart.client.render.energy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;

/**
 * Camera-facing strips and discs for additive glow, with the camera at a given point of the pose's space, or at its origin. The pylons' grid, the Deep
 * Siphon and the relay link preview draw with them.
 */
public final class FacingStrips
{
    private static final int DISC_SEGMENTS = 16;
    // A sharp bend widens its joint to keep the strip's width across it, but never past this, so a hairpin doesn't spike
    private static final float MAX_MITER = 2;
    private static final int   STRETCH_SLICES = 6;

    private FacingStrips()
    {
    }

    public static Vector3f perpendicular(Vector3f direction)
    {
        var side = new Vector3f(direction).cross(0, 1, 0);
        if (side.lengthSquared() < 1.0E-6F)
            side = new Vector3f(direction).cross(1, 0, 0);
        return side.normalize();
    }

    /**
     * A strip from start to end turned to face the camera, its color fading from one end to the other.
     */
    public static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f start, Vector3f end, float halfWidth, int startColor,
                              int endColor)
    {
        var direction = new Vector3f(end).sub(start);
        var toCamera = new Vector3f(camera).sub(new Vector3f(start).add(end).mul(0.5F));
        var side = direction.cross(toCamera);
        if (side.lengthSquared() < 1.0E-8F)
            return;
        side.normalize(halfWidth);

        buffer.addVertex(pose, start.x - side.x, start.y - side.y, start.z - side.z).setColor(startColor);
        buffer.addVertex(pose, start.x + side.x, start.y + side.y, start.z + side.z).setColor(startColor);
        buffer.addVertex(pose, end.x + side.x, end.y + side.y, end.z + side.z).setColor(endColor);
        buffer.addVertex(pose, end.x - side.x, end.y - side.y, end.z - side.z).setColor(endColor);
    }

    public static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f start, Vector3f end, float halfWidth, int color)
    {
        ribbon(pose, buffer, camera, start, end, halfWidth, color, color);
    }

    /**
     * A strip from start to end turned to face a camera at the origin.
     */
    public static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f start, Vector3f end, float halfWidth, int color)
    {
        ribbon(pose, buffer, new Vector3f(), start, end, halfWidth, color, color);
    }

    /**
     * A strip along a polyline, turned to face the camera, each point's edges shared by the two segments meeting there. A ribbon per segment notches at
     * every bend instead: a gap on its outside, and on its inside an overlap that additive blending draws twice as bright.
     */
    public static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f[] points, int count, float halfWidth, int[] colors)
    {
        if (count < 2)
            return;
        var sides = new Vector3f[count];
        for (int i = 0; i < count; i++)
        {
            var in = i > 0 ? new Vector3f(points[i]).sub(points[i - 1]) : null;
            var out = i + 1 < count ? new Vector3f(points[i + 1]).sub(points[i]) : null;
            if (in != null && in.lengthSquared() > 1.0E-10F)
                in.normalize();
            else
                in = null;
            if (out != null && out.lengthSquared() > 1.0E-10F)
                out.normalize();
            else
                out = null;
            var tangent = in == null ? out : out == null ? in : new Vector3f(in).add(out);
            if (tangent == null || tangent.lengthSquared() < 1.0E-10F)
                tangent = in != null ? in : out != null ? out : new Vector3f(0, 1, 0);
            tangent.normalize();

            var side = new Vector3f(tangent).cross(new Vector3f(camera).sub(points[i]));
            if (side.lengthSquared() < 1.0E-10F)
                side = perpendicular(tangent);
            // Seen nearly end-on, the side can swing round between two points; keep it on the previous one's side so no quad twists
            if (i > 0 && side.dot(sides[i - 1]) < 0)
                side.negate();
            // Widened at a bend by how far the tangent turns off the segments, so both keep their width
            float along = in == null ? 1 : Math.abs(tangent.dot(in));
            sides[i] = side.normalize(halfWidth * Math.min(MAX_MITER, 1 / Math.max(along, 1 / MAX_MITER)));
        }

        for (int i = 0; i + 1 < count; i++)
        {
            var a = points[i];
            var b = points[i + 1];
            var sideA = sides[i];
            var sideB = sides[i + 1];
            buffer.addVertex(pose, a.x - sideA.x, a.y - sideA.y, a.z - sideA.z).setColor(colors[i]);
            buffer.addVertex(pose, a.x + sideA.x, a.y + sideA.y, a.z + sideA.z).setColor(colors[i]);
            buffer.addVertex(pose, b.x + sideB.x, b.y + sideB.y, b.z + sideB.z).setColor(colors[i + 1]);
            buffer.addVertex(pose, b.x - sideB.x, b.y - sideB.y, b.z - sideB.z).setColor(colors[i + 1]);
        }
    }

    public static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f[] points, float halfWidth, int color)
    {
        var colors = new int[points.length];
        java.util.Arrays.fill(colors, color);
        strip(pose, buffer, camera, points, points.length, halfWidth, colors);
    }

    /**
     * Distances along a polyline from its first point, for {@link #stretch}.
     */
    public static float[] lengths(Vector3f[] points)
    {
        var lengths = new float[points.length];
        for (int i = 1; i < points.length; i++)
            lengths[i] = lengths[i - 1] + points[i].distance(points[i - 1]);
        return lengths;
    }

    /**
     * The part of a polyline between two distances along it as one joined strip, brightest in its middle and fading to nothing at both ends, so it reads
     * as light running along it. Its bends are the polyline's own, plus a few points between so the fade is smooth.
     */
    public static void stretch(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f[] points, float[] lengths, float start, float end,
                               float halfWidth, int rgb, float alpha)
    {
        float total = lengths[lengths.length - 1];
        float from = Math.max(0, start);
        float to = Math.min(total, end);
        if (to - from < 1.0E-4F || end - start < 1.0E-4F)
            return;

        var distances = new java.util.ArrayList<Float>();
        distances.add(from);
        for (int s = 1; s < STRETCH_SLICES; s++)
        {
            float d = start + (end - start) * s / STRETCH_SLICES;
            if (d > from && d < to)
                distances.add(d);
        }
        for (float joint : lengths)
            if (joint > from && joint < to)
                distances.add(joint);
        distances.add(to);
        distances.sort(Float::compare);

        var strip = new Vector3f[distances.size()];
        var colors = new int[distances.size()];
        int segment = 0;
        for (int i = 0; i < strip.length; i++)
        {
            float d = distances.get(i);
            while (segment + 2 < lengths.length && lengths[segment + 1] < d)
                segment++;
            float span = lengths[segment + 1] - lengths[segment];
            float t = span <= 0 ? 0 : (d - lengths[segment]) / span;
            strip[i] = new Vector3f(points[segment]).lerp(points[segment + 1], Math.clamp(t, 0, 1));
            float strength = (float) Math.sin(Math.PI * (d - start) / (end - start));
            colors[i] = ARGB.color((int) (alpha * Math.max(0, strength)), rgb);
        }
        strip(pose, buffer, camera, strip, strip.length, halfWidth, colors);
    }

    /**
     * A camera-facing disc fading from its color at the center to nothing at its rim, as degenerate quads.
     */
    public static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f center, float radius, int color)
    {
        var toCamera = new Vector3f(camera).sub(center);
        if (toCamera.lengthSquared() < 1.0E-6F)
            return;
        var right = perpendicular(toCamera).mul(radius);
        var up = new Vector3f(toCamera).cross(right).normalize(radius);
        int rim = ARGB.color(0, color);
        for (int i = 0; i < DISC_SEGMENTS; i++)
        {
            double a = Math.PI * 2 * i / DISC_SEGMENTS;
            double b = Math.PI * 2 * (i + 1) / DISC_SEGMENTS;
            var edgeA = new Vector3f(center).add(new Vector3f(right).mul((float) Math.cos(a))).add(new Vector3f(up).mul((float) Math.sin(a)));
            var edgeB = new Vector3f(center).add(new Vector3f(right).mul((float) Math.cos(b))).add(new Vector3f(up).mul((float) Math.sin(b)));
            buffer.addVertex(pose, center.x, center.y, center.z).setColor(color);
            buffer.addVertex(pose, center.x, center.y, center.z).setColor(color);
            buffer.addVertex(pose, edgeA.x, edgeA.y, edgeA.z).setColor(rim);
            buffer.addVertex(pose, edgeB.x, edgeB.y, edgeB.z).setColor(rim);
        }
    }

    /**
     * A disc facing a camera at the origin.
     */
    public static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, float radius, int color)
    {
        disc(pose, buffer, new Vector3f(), center, radius, color);
    }
}
