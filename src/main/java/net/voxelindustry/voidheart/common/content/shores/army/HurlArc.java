package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.world.phys.Vec3;

/**
 * How a Wreck-engine lobs a piece of itself: from how far, and the velocity that lands it where it aims, crossing the ground at a steady pace so a player
 * sees it coming from as far as it is thrown. Pure, so it can be tested without a world.
 */
public final class HurlArc
{
    /** How much faster it falls each tick, before it moves. */
    public static final double GRAVITY = 0.05;
    /** How fast it crosses the ground, in blocks a tick, and the least time any throw takes. */
    public static final double PACE  = 0.8;
    public static final int    LEAST = 12;
    /** How far its target must keep for it to hurl, at least and at most. */
    public static final double REACH_LEAST = 7, REACH_MOST = 24;

    private HurlArc()
    {
    }

    /** How many ticks a throw between two places takes. */
    public static int ticks(Vec3 from, Vec3 to)
    {
        double flat = Math.hypot(to.x - from.x, to.z - from.z);
        return Math.max(LEAST, (int) Math.ceil(flat / PACE));
    }

    /** The velocity that lands a piece thrown from one place on another: after n ticks it has risen n·vy − g·n(n+1)/2. */
    public static Vec3 launch(Vec3 from, Vec3 to)
    {
        return launch(from, to, ticks(from, to));
    }

    /** The velocity that lands a piece on another place in so many ticks. */
    public static Vec3 launch(Vec3 from, Vec3 to, int ticks)
    {
        double vy = (to.y - from.y + GRAVITY * ticks * (ticks + 1) / 2) / ticks;
        return new Vec3((to.x - from.x) / ticks, vy, (to.z - from.z) / ticks);
    }
}
