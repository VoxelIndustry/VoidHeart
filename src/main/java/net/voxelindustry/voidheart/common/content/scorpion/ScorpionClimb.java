package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.world.phys.Vec3;

/**
 * Which way a scorpion clinging to a wall goes for what its driver holds and where they look: forward goes where they look, laid on the wall, so that
 * looking into the wall climbs it, looking along it goes along it, and looking well down or away from it comes back down. Pure and unit tested.
 */
public final class ScorpionClimb
{
    /** How much the look's own rise and fall counts beside how squarely it faces the wall. */
    private static final double PITCH_SHARE = 1.5;
    private static final double STILL = 1e-3;

    /** A way over the wall: how much along {@link #along}, and how much up, together never longer than 1. */
    public record Way(double along, double up)
    {
        public static final Way NONE = new Way(0, 0);
    }

    private ScorpionClimb()
    {
    }

    /** The level way along a wall that lies to the right of whoever faces it. */
    public static Vec3 along(Vec3 into)
    {
        return new Vec3(-into.z, 0, into.x);
    }

    /**
     * @param look    where the driver looks, a unit vector
     * @param into    the level unit vector into the wall
     * @param forward how much they hold forward, -1 to 1, and {@code left} to the left
     */
    public static Way steer(Vec3 look, Vec3 into, double forward, double left)
    {
        var along = along(into);
        double ahead = look.dot(along);
        double rise = look.dot(into) + look.y * PITCH_SHARE;
        double length = Math.hypot(ahead, rise);
        if (length > STILL)
        {
            ahead /= length;
            rise /= length;
        }
        // To the left of the way ahead, both seen from off the wall
        double way = ahead * forward - rise * left;
        double up = rise * forward + ahead * left;
        double held = Math.hypot(way, up);
        if (held < STILL)
            return Way.NONE;
        return held > 1 ? new Way(way / held, up / held) : new Way(way, up);
    }
}
