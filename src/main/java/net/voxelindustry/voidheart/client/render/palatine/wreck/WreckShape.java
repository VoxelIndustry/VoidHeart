package net.voxelindustry.voidheart.client.render.palatine.wreck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A machine's shape worked out once, in blocks, and written out as it is drawn. Every face takes its texture from its material's swatch by where it lies, a
 * pixel a sixteenth of a block whatever its size, so faces longer than a swatch are cut where it starts over.
 */
final class WreckShape
{
    /** A swatch of the machines' sheet: where it starts and its size, in pixels. */
    enum Material
    {
        FRAME(0, 0, 64, 64), BRASS(64, 0, 64, 64), IRON(128, 0, 64, 64), STEEL(0, 64, 64, 64), CABLE(128, 64, 64, 64), DARK(192, 64, 64, 64),
        PEWTER(0, 128, 64, 64), TRACK(192, 128, 64, 64), PLATE(0, 192, 128, 64), GRILLE(128, 192, 64, 64), TORN(192, 192, 64, 64);

        final int u, v, wide, high;

        Material(int u, int v, int wide, int high)
        {
            this.u = u;
            this.v = v;
            this.wide = wide;
            this.high = high;
        }
    }

    private static final float SHEET = 256, PIXELS = 16;
    /** Kept inside a swatch's edges, so its neighbour never shows along a cut. */
    private static final float INSET = 0.02F;
    private static final int   VERTEX = 9;

    private float[] data;
    private List<float[]> building = new ArrayList<>();
    private final Matrix4f place = new Matrix4f();
    private float shade = 1;

    /** Bakes a shape. */
    static WreckShape of(Consumer<WreckShape> build)
    {
        var shape = new WreckShape();
        build.accept(shape);
        shape.data = new float[shape.building.size() * VERTEX];
        for (int i = 0; i < shape.building.size(); i++)
            System.arraycopy(shape.building.get(i), 0, shape.data, i * VERTEX, VERTEX);
        shape.building = null;
        return shape;
    }

    void draw(PoseStack.Pose pose, VertexConsumer buffer, int light)
    {
        for (int i = 0; i < data.length; i += VERTEX)
        {
            int level = Math.round(data[i + 8] * 255);
            buffer.addVertex(pose, data[i], data[i + 1], data[i + 2])
                    .setColor(ARGB.color(255, level, level, level))
                    .setUv(data[i + 3], data[i + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, data[i + 5], data[i + 6], data[i + 7]);
        }
    }

    /** Builds a part turned and moved: what it adds is placed by {@code turn} first. */
    void placed(Consumer<Matrix4f> turn, Consumer<WreckShape> part)
    {
        var before = new Matrix4f(place);
        turn.accept(place);
        part.accept(this);
        place.set(before);
    }

    /** Builds a part darker than the light it stands in, such as what lies inside. */
    void shaded(float part, Consumer<WreckShape> build)
    {
        float before = shade;
        shade *= part;
        build.accept(this);
        shade = before;
    }

    void box(Material material, float x0, float y0, float z0, float x1, float y1, float z1)
    {
        var v = new Vector3f[] { p(x0, y0, z1), p(x1, y0, z1), p(x1, y1, z1), p(x0, y1, z1), p(x1, y0, z0), p(x0, y0, z0), p(x0, y1, z0), p(x1, y1, z0) };
        face(material, v[0], v[1], v[2], v[3]);
        face(material, v[4], v[5], v[6], v[7]);
        face(material, v[1], v[4], v[7], v[2]);
        face(material, v[5], v[0], v[3], v[6]);
        face(material, v[3], v[2], v[7], v[6]);
        face(material, v[5], v[4], v[1], v[0]);
    }

    /** A bar square across, between two places. */
    void bar(Material material, Vector3f from, Vector3f to, float half)
    {
        var along = new Vector3f(to).sub(from);
        float length = along.length();
        placed(turn -> turn.translate(from).rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), along.normalize())),
                shape -> shape.box(material, -half, 0, -half, half, length, half));
    }

    /** A drum standing on {@code y0}, its sides {@code sides} flats, narrowing from one radius to the other. */
    void drum(Material side, Material end, int sides, float y0, float y1, float low, float high)
    {
        for (int i = 0; i < sides; i++)
        {
            float a = (i - 0.5F) * Mth.TWO_PI / sides, b = (i + 0.5F) * Mth.TWO_PI / sides;
            var ends = new Vector3f[] { p(Mth.sin(a), 0, Mth.cos(a)), p(Mth.sin(b), 0, Mth.cos(b)) };
            face(side, at(ends[0], low, y0), at(ends[1], low, y0), at(ends[1], high, y1), at(ends[0], high, y1));
            face(end, at(ends[0], high, y1), at(ends[1], high, y1), at(ends[1], 0, y1), at(ends[0], 0, y1));
            face(end, at(ends[1], low, y0), at(ends[0], low, y0), at(ends[0], 0, y0), at(ends[1], 0, y0));
        }
    }

    /** A ring round the axis up, {@code half} high either way, from one radius to the other. */
    void ring(Material material, int sides, float inner, float outer, float half)
    {
        for (int i = 0; i < sides; i++)
        {
            float a = i * Mth.TWO_PI / sides, b = (i + 1) * Mth.TWO_PI / sides;
            var from = p(Mth.sin(a), 0, Mth.cos(a));
            var to = p(Mth.sin(b), 0, Mth.cos(b));
            face(material, at(from, outer, -half), at(to, outer, -half), at(to, outer, half), at(from, outer, half));
            face(material, at(to, inner, -half), at(from, inner, -half), at(from, inner, half), at(to, inner, half));
            face(material, at(from, outer, half), at(to, outer, half), at(to, inner, half), at(from, inner, half));
            face(material, at(to, outer, -half), at(from, outer, -half), at(from, inner, -half), at(to, inner, -half));
        }
    }

    /**
     * A side cut out along an outline and run through from one {@code x} to the other. The outline is convex, {@code z} and {@code y} by turns, going round
     * from its lowest place forward and up.
     */
    void slab(Material side, Material rim, float x0, float x1, float... outline)
    {
        int corners = outline.length / 2;
        for (int i = 0; i < corners; i++)
        {
            int next = (i + 1) % corners;
            float za = outline[2 * i], ya = outline[2 * i + 1], zb = outline[2 * next], yb = outline[2 * next + 1];
            face(rim, p(x0, ya, za), p(x1, ya, za), p(x1, yb, zb), p(x0, yb, zb));
        }
        var cuts = new java.util.TreeSet<Float>();
        for (int i = 0; i < corners; i++)
            cuts.add(outline[2 * i]);
        Float before = null;
        for (float cut : cuts)
        {
            if (before != null)
            {
                float a = before + 1.0E-4F, b = cut - 1.0E-4F;
                float[] low = span(outline, a), high = span(outline, b);
                face(side, p(x1, high[0], cut), p(x1, low[0], before), p(x1, low[1], before), p(x1, high[1], cut));
                face(side, p(x0, low[0], before), p(x0, high[0], cut), p(x0, high[1], cut), p(x0, low[1], before));
            }
            before = cut;
        }
    }

    /** How low and high an outline runs at a {@code z}. */
    private static float[] span(float[] outline, float z)
    {
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        int corners = outline.length / 2;
        for (int i = 0; i < corners; i++)
        {
            int next = (i + 1) % corners;
            float za = outline[2 * i], ya = outline[2 * i + 1], zb = outline[2 * next], yb = outline[2 * next + 1];
            if (z < Math.min(za, zb) || z > Math.max(za, zb) || za == zb)
                continue;
            float y = Mth.lerp((z - za) / (zb - za), ya, yb);
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        return new float[] { low, high };
    }

    static Vector3f p(float x, float y, float z)
    {
        return new Vector3f(x, y, z);
    }

    private static Vector3f at(Vector3f way, float radius, float y)
    {
        return p(way.x * radius, y, way.z * radius);
    }

    /**
     * One face, its corners counter-clockwise from outside, the first two along its foot. It is laid on the swatch across that foot and up from it, and cut
     * into as many pieces as start the swatch over.
     */
    void face(Material material, Vector3f a, Vector3f b, Vector3f c, Vector3f d)
    {
        var normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
        if (normal.lengthSquared() < 1.0E-9F)
            normal = new Vector3f(c).sub(b).cross(new Vector3f(d).sub(b));
        normal.normalize();
        // Laid by where it lies: up a wall by its height, over a floor by the ground's own two axes
        boolean flat = Math.abs(normal.y) > 0.8F;
        var across = flat ? p(1, 0, 0) : new Vector3f(0, 1, 0).cross(normal).normalize();
        var up = flat ? p(0, 0, -1) : new Vector3f(normal).cross(across);
        if (material == Material.TRACK && Math.abs(normal.x) < 0.5F)
        {
            // Links lie across the belt whichever way it runs
            across = p(1, 0, 0);
            up = new Vector3f(normal).cross(across);
        }
        var corners = new ArrayList<float[]>();
        for (var corner : new Vector3f[] { a, b, c, d })
            corners.add(new float[] { corner.x, corner.y, corner.z, corner.dot(across) * PIXELS, -corner.dot(up) * PIXELS });
        var turned = place.transformDirection(new Vector3f(normal)).normalize();
        for (var column : cut(List.of((List<float[]>) corners), 3, material.wide))
        {
            for (var piece : cut(List.of(column), 4, material.high))
                emit(material, piece, turned);
        }
    }

    private void emit(Material material, List<float[]> piece, Vector3f normal)
    {
        if (piece.size() < 3)
            return;
        float mu = 0, mv = 0;
        for (var corner : piece)
        {
            mu += corner[3] / piece.size();
            mv += corner[4] / piece.size();
        }
        float u0 = Mth.floor(mu / material.wide) * material.wide, v0 = Mth.floor(mv / material.high) * material.high;
        // As quads fanned from its first corner, a last one of three with its end doubled
        for (int i = 1; i + 1 < piece.size(); i += 2)
        {
            for (int corner : new int[] { 0, i, i + 1, Math.min(i + 2, piece.size() - 1) })
            {
                var at = piece.get(corner);
                var placed = place.transformPosition(new Vector3f(at[0], at[1], at[2]));
                float u = Mth.clamp(at[3] - u0, INSET, material.wide - INSET), v = Mth.clamp(at[4] - v0, INSET, material.high - INSET);
                building.add(new float[] { placed.x, placed.y, placed.z, (material.u + u) / SHEET, (material.v + v) / SHEET, normal.x, normal.y, normal.z, shade });
            }
        }
    }

    /** Cuts convex pieces wherever one of their corners' values passes a multiple of a step. */
    private static List<List<float[]>> cut(List<List<float[]>> pieces, int value, int step)
    {
        var out = new ArrayList<List<float[]>>();
        for (var piece : pieces)
        {
            float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
            for (var corner : piece)
            {
                low = Math.min(low, corner[value]);
                high = Math.max(high, corner[value]);
            }
            for (int at = Mth.floor((low + 1.0E-3F) / step); at * step < high - 1.0E-3F; at++)
            {
                var part = clip(clip(piece, value, at * step, 1), value, (at + 1) * step, -1);
                if (part.size() >= 3)
                    out.add(part);
            }
        }
        return out;
    }

    private static List<float[]> clip(List<float[]> piece, int value, float edge, int side)
    {
        var out = new ArrayList<float[]>();
        for (int i = 0; i < piece.size(); i++)
        {
            var from = piece.get(i);
            var to = piece.get((i + 1) % piece.size());
            float a = (from[value] - edge) * side, b = (to[value] - edge) * side;
            if (a >= 0)
                out.add(from);
            if (a > 0 && b < 0 || a < 0 && b > 0)
            {
                float t = a / (a - b);
                var between = new float[from.length];
                for (int k = 0; k < between.length; k++)
                    between[k] = Mth.lerp(t, from[k], to[k]);
                out.add(between);
            }
        }
        return out;
    }
}
