package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.world.phys.Vec3;

/**
 * Whether a watcher's look takes in a point: within {@link #RANGE} blocks and inside a cone about as wide as the middle of the screen. Pure, so it is unit
 * tested; whether walls stand between them is the caller's to check.
 */
public final class SentinelGaze
{
    /** How far a watcher holds a sentinel still. */
    public static final double RANGE = 64;
    /** The cosine of the cone's half angle, about 63 degrees, a little wider than the default field of view's middle. */
    public static final double CONE = 0.45;

    private SentinelGaze()
    {
    }

    /**
     * @param eye  the watcher's eye
     * @param look the watcher's look, of unit length
     */
    public static boolean takesIn(Vec3 eye, Vec3 look, Vec3 point)
    {
        var toward = point.subtract(eye);
        double distanceSqr = toward.lengthSqr();
        if (distanceSqr > RANGE * RANGE)
            return false;
        // Standing inside it, it is seen whichever way one looks
        if (distanceSqr < 1.0E-6)
            return true;
        return toward.dot(look) / Math.sqrt(distanceSqr) > CONE;
    }
}
