package net.voxelindustry.voidheart.client.render.palatine.quickening;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Draws what grows at the Seat's foot piece by piece, as {@code quickening_void.fsh} takes it: every piece a box drawn out from one place to another. */
final class QuickShape
{
    /** What a piece is made of. */
    enum Matter { BODY, CRYSTAL }

    private static final float SIZE_UNITS = 64;

    /** Which edges of a face are the piece's outline as the eye sees it: the first and last across it, then the first and last down it. */
    private static final int NEAR = 1, FAR = 2, FIRST = 4, LAST = 8;

    private final PoseStack.Pose pose;
    private final VertexConsumer buffer;
    private final Vector3f eye;
    private int color;
    private int matter;

    /** @param eye where it is seen from, in the pose's own terms */
    QuickShape(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye)
    {
        this.pose = pose;
        this.buffer = buffer;
        this.eye = eye;
    }

    /**
     * What the pieces after this are drawn as.
     *
     * @param soft     how strongly their veins beat
     * @param rim      how strongly their edges show
     * @param white    how far they are whitened
     * @param presence how much of them is there, the rest dissolved
     */
    QuickShape as(Matter matter, float soft, float rim, float white, float presence)
    {
        color = ARGB.color(channel(presence), channel(soft), channel(rim), channel(white));
        this.matter = matter == Matter.CRYSTAL ? 1 : 0;
        return this;
    }

    private static int channel(float value)
    {
        return Mth.clamp(Math.round(value * 255), 0, 255);
    }

    /** A square piece from one place to another, half as wide as given at each end. */
    void bar(Vector3f from, Vector3f to, float wide, float then)
    {
        piece(from, to, wide, wide, then, then, null);
    }

    /**
     * A piece from one place to another, narrowing or widening on the way.
     *
     * @param wideA half its width at its start, along the way given
     * @param deepA half its depth there
     * @param along the way its width runs, or null for any
     */
    void piece(Vector3f from, Vector3f to, float wideA, float deepA, float wideB, float deepB, Vector3f along)
    {
        var way = new Vector3f(to).sub(from);
        float length = way.length();
        if (length < 1.0E-3F)
            return;
        way.div(length);
        var u = along == null ? new Vector3f(Math.abs(way.y) > 0.9F ? 1 : 0, Math.abs(way.y) > 0.9F ? 0 : 1, 0).cross(way) : new Vector3f(along).fma(-along.dot(way), way);
        if (u.lengthSquared() < 1.0E-6F)
            u.set(way.z, way.x, way.y).cross(way);
        u.normalize();
        var v = new Vector3f(way).cross(u);
        // Which of its sides the eye sees, so that only its outline is drawn and not every edge of every piece
        var toEye = new Vector3f(eye).sub(new Vector3f(from).lerp(to, 0.5F));
        float acrossU = toEye.dot(u), acrossV = toEye.dot(v), wide = (wideA + wideB) / 2, deep = (deepA + deepB) / 2;
        boolean seesU = acrossU > wide, seesBackU = acrossU < -wide, seesV = acrossV > deep, seesBackV = acrossV < -deep;
        side(from, to, u, v, wideA, deepA, wideB, deepB, length, (seesBackV ? 0 : NEAR) | (seesV ? 0 : FAR));
        side(from, to, new Vector3f(u).negate(), new Vector3f(v).negate(), wideA, deepA, wideB, deepB, length, (seesV ? 0 : NEAR) | (seesBackV ? 0 : FAR));
        side(from, to, v, new Vector3f(u).negate(), deepA, wideA, deepB, wideB, length, (seesU ? 0 : NEAR) | (seesBackU ? 0 : FAR));
        side(from, to, new Vector3f(v).negate(), u, deepA, wideA, deepB, wideB, length, (seesBackU ? 0 : NEAR) | (seesU ? 0 : FAR));
        int ends = (seesBackU ? 0 : NEAR) | (seesU ? 0 : FAR) | (seesBackV ? 0 : FIRST) | (seesV ? 0 : LAST);
        end(from, new Vector3f(way).negate(), u, v, wideA, deepA, ends);
        end(to, way, u, v, wideB, deepB, ends);
    }

    /** The side facing one way, as far out as {@code outA} and {@code outB}, its width along the other. */
    private void side(Vector3f from, Vector3f to, Vector3f face, Vector3f across, float outA, float halfA, float outB, float halfB, float length, int outline)
    {
        corner(from, face, outA, across, -halfA, 0, 0, halfA * 2, length, face, outline);
        corner(from, face, outA, across, halfA, halfA * 2, 0, halfA * 2, length, face, outline);
        corner(to, face, outB, across, halfB, halfB * 2, length, halfB * 2, length, face, outline);
        corner(to, face, outB, across, -halfB, 0, length, halfB * 2, length, face, outline);
    }

    private void end(Vector3f at, Vector3f face, Vector3f u, Vector3f v, float wide, float deep, int outline)
    {
        if (wide < 0.02F || deep < 0.02F)
            return;
        for (int corner = 0; corner < 4; corner++)
        {
            float a = corner == 1 || corner == 2 ? wide : -wide, b = corner >= 2 ? deep : -deep;
            corner(new Vector3f(at).fma(a, u), v, b, u, 0, a + wide, b + deep, wide * 2, deep * 2, face, outline);
        }
    }

    private void corner(Vector3f at, Vector3f one, float byOne, Vector3f other, float byOther, float s, float t, float sizeS, float sizeT, Vector3f face, int outline)
    {
        buffer.addVertex(pose, at.x + one.x * byOne + other.x * byOther, at.y + one.y * byOne + other.y * byOther, at.z + one.z * byOne + other.z * byOther)
                .setColor(color)
                .setUv(s, t)
                .setUv1(Math.round(sizeS * SIZE_UNITS), Math.round(sizeT * SIZE_UNITS))
                .setLight(LightCoordsUtil.pack(matter, outline))
                .setNormal(pose, face.x, face.y, face.z);
    }

    // Curves

    static Vector3f mix(Vector3f from, Vector3f to, float share)
    {
        return new Vector3f(from).lerp(to, share);
    }

    /** A place on the curve from one place to another, drawn toward two on the way. */
    static Vector3f curve(Vector3f from, Vector3f one, Vector3f two, Vector3f to, float share)
    {
        float left = 1 - share;
        return new Vector3f(from).mul(left * left * left).fma(3 * left * left * share, one).fma(3 * left * share * share, two).fma(share * share * share, to);
    }

    /** A place so far round from where it faces, to its right, so far out and so high. */
    static Vector3f round(double degrees, double out, double high)
    {
        double angle = Math.toRadians(degrees);
        return new Vector3f((float) (-Math.sin(angle) * out), (float) high, (float) (Math.cos(angle) * out));
    }
}
