package net.voxelindustry.voidheart.client.model.mob;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * How a Verger's segments lie along the joints its limbs stand at: each on a curve through them, facing the way to its head, its back turned away from the
 * pier it holds or, off it, up. Everything is in blocks from its position. Unit tested.
 */
public final class VergerPose
{
    public static final int SEGMENTS = 32;
    /** Under this much of a back left over once it is squared to the way a segment faces, it takes most of it from the segment behind. */
    private static final float STEEP = 0.5F;

    /** Where its joints stand, and how far its plates gape at each. */
    public final Vector3f[] joints;
    public final float[]    gapes;
    /** Where each segment's middle is, its head first, how it is turned as the model takes it, and how far its plates gape. */
    public final Vector3f[] places = new Vector3f[SEGMENTS + 1];
    public final Vector3f[] turns  = new Vector3f[SEGMENTS + 1];
    public final float[]    open   = new float[SEGMENTS + 1];

    private final Matrix3f turned = new Matrix3f();
    private final Vector3f ahead = new Vector3f(), back = new Vector3f(), before = new Vector3f(), side = new Vector3f(), from = new Vector3f(), to = new Vector3f();

    public VergerPose()
    {
        int count = net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.JOINTS;
        joints = new Vector3f[count];
        gapes = new float[count];
        for (int i = 0; i < count; i++)
            joints[i] = new Vector3f();
        for (int i = 0; i <= SEGMENTS; i++)
        {
            places[i] = new Vector3f();
            turns[i] = new Vector3f();
        }
    }

    /**
     * @param nextX the second pier it holds, from the first, or NaN if it holds only one
     */
    public void lay(float nextX, float nextZ)
    {
        before.set(0, 1, 0);
        // From its tail on, so that where a segment stands on end its back follows on from the one behind it
        for (int i = SEGMENTS; i >= 0; i--)
        {
            float at = i == 0 ? 0 : (i - 0.5F) * (joints.length - 1) / SEGMENTS;
            along(at, places[i]);
            along(Math.max(0, at - 0.25F), to);
            along(Math.min(joints.length - 1, at + 0.25F), from);
            to.sub(from, ahead).normalize();
            int joint = Math.min(joints.length - 2, (int) at);
            float gape = gapes[joint] + (gapes[joint + 1] - gapes[joint]) * (at - joint);
            open[i] = gape;

            var place = places[i];
            boolean second = !Float.isNaN(nextX) && Math.hypot(place.x - nextX, place.z - nextZ) < Math.hypot(place.x, place.z);
            back.set(place.x - (second ? nextX : 0), 0, place.z - (second ? nextZ : 0)).normalize().mul(1 - gape).add(0, gape, 0);
            square(back);
            float left = back.length();
            square(before);
            if (left < STEEP || before.dot(back) < 0)
                back.mul(left < 1e-3F ? 0 : 0.3F).add(before);
            else
                back.normalize().add(before.mul(0.5F));
            square(back);
            back.normalize();
            before.set(back);
            turn(turns[i]);
        }
    }

    private void square(Vector3f vector)
    {
        vector.fma(-vector.dot(ahead), ahead);
    }

    /** The model faces -z with -y up, and is drawn turned half round its x axis from the world. */
    private void turn(Vector3f turn)
    {
        var z = new Vector3f(-ahead.x, ahead.y, ahead.z);
        var y = new Vector3f(-back.x, back.y, back.z);
        y.cross(z, side);
        turned.set(side.x, side.y, side.z, y.x, y.y, y.z, z.x, z.y, z.z);
        turned.getEulerAnglesZYX(turn);
    }

    /** A place on the curve through its joints, so many of them from its head. */
    private void along(float at, Vector3f place)
    {
        int i = Math.min(joints.length - 2, (int) at);
        float t = at - i;
        var a = joints[Math.max(0, i - 1)];
        var b = joints[i];
        var c = joints[i + 1];
        var d = joints[Math.min(joints.length - 1, i + 2)];
        place.set(catmull(a.x, b.x, c.x, d.x, t), catmull(a.y, b.y, c.y, d.y, t), catmull(a.z, b.z, c.z, d.z, t));
    }

    private static float catmull(float a, float b, float c, float d, float t)
    {
        return 0.5F * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }
}
