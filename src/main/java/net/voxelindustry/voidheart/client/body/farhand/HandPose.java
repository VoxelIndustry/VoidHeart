package net.voxelindustry.voidheart.client.body.farhand;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** How a far hand stands out of its stain to touch a point, lengths in blocks: {@code forward} is the way it bends, square to the forearm. */
public record HandPose(Vector3fc arm, float length, float bend, Vector3fc forward)
{
    public static final float HAND = 6.5F * FarHandShape.PX;
    /** How much the forearm leans to what the hand touches, against standing straight out of the stain. */
    private static final float LEAN = 0.75F;
    private static final float SHORTEST = 2 * FarHandShape.PX, LONGEST = FarHandShape.FOREARM * FarHandShape.PX;
    private static final float MOST_BEND = 1.35F;
    private static final int   TRIES = 24;
    /** How a hand with something in it stands: how far back its forearm leans, how much of it is out and how its wrist bends. */
    private static final float BACK = 0.4F, HELD_LENGTH = 6 * FarHandShape.PX, HELD_BEND = 0.1F;
    /** How much nearer a longer forearm must bring the fingertips to be worth having. */
    private static final float CLOSER = 0.01F;

    public static HandPose touching(Direction out, Vector3fc touch)
    {
        var arm = new Vector3f(touch).normalize(LEAN).add(out.getUnitVec3f()).normalize();
        HandPose best = null;
        float off = Float.MAX_VALUE;
        for (int i = 0; i <= TRIES; i++)
        {
            var tried = bent(arm, Mth.lerp(i / (float) TRIES, SHORTEST, LONGEST), touch);
            float far = tried.tip().distance(touch);
            if (far < off - CLOSER)
            {
                off = far;
                best = tried;
            }
        }
        return best;
    }

    /** How a hand stands with something in it: upright before what it works and leaning back from it, so that what it carries comes down there. */
    public static HandPose holding(Direction out, Vector3fc touch)
    {
        var to = new Vector3f(touch).sub(new Vector3f(out.getUnitVec3f()).mul(touch.dot(out.getUnitVec3f())));
        if (to.lengthSquared() < 1.0E-4F)
            to.set(any(out.getUnitVec3f()));
        to.normalize();
        var arm = new Vector3f(out.getUnitVec3f()).add(new Vector3f(to).mul(-BACK)).normalize();
        return new HandPose(arm, HELD_LENGTH, HELD_BEND, new Vector3f(to).sub(new Vector3f(arm).mul(to.dot(arm))).normalize());
    }

    private static HandPose bent(Vector3f arm, float length, Vector3fc touch)
    {
        var hand = new Vector3f(touch).sub(new Vector3f(arm).mul(length)).normalize();
        var forward = new Vector3f(hand).sub(new Vector3f(arm).mul(hand.dot(arm)));
        if (forward.lengthSquared() < 1.0E-4F)
            forward.set(any(arm));
        float bend = (float) Math.acos(Mth.clamp(hand.dot(arm), -1, 1));
        return new HandPose(arm, length, Math.min(bend, MOST_BEND), forward.normalize());
    }

    private static Vector3f any(Vector3fc arm)
    {
        var off = Math.abs(arm.y()) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        return off.sub(new Vector3f(arm).mul(off.dot(arm)));
    }

    /** The turn from a hand's own space, its fingers along y and its palm along z, to the world's. */
    public Matrix4f turn()
    {
        var side = new Vector3f(arm).cross(forward);
        return new Matrix4f(
                side.x, side.y, side.z, 0,
                arm.x(), arm.y(), arm.z(), 0,
                forward.x(), forward.y(), forward.z(), 0,
                0, 0, 0, 1);
    }

    public Vector3f tip()
    {
        return new Vector3f(arm).mul(length + Mth.cos(bend) * HAND).add(new Vector3f(forward).mul(Mth.sin(bend) * HAND));
    }
}
