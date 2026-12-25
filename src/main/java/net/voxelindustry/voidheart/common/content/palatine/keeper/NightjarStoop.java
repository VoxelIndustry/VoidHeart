package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance.*;

/**
 * How a Nightjar goes for a flyer: from a place before them with a clear way through them, on a straight line that no longer turns once it is on it, its
 * wings held flat, so that it is left by going over or under it, or aside of its wings. Pure and unit tested.
 */
public final class NightjarStoop
{
    private static final int      BEARINGS = 16;
    private static final double[] RISES = { 0.15, 0.4, -0.15, 0.7 };
    // What stone in the way, being come at from behind and a long way round cost a line
    private static final double STONE = 3, BEHIND = 9, ROUND = 0.12;
    private static final double DRIFTS = 0.2;

    private NightjarStoop()
    {
    }

    /** Where to line up from, as it lies from the flyer: with the least stone on the way through them and after, before them rather than behind, and near. */
    public static Vec3 lineUp(HallGround ground, Vec3 flyer, Vec3 drift, Vec3 from)
    {
        var ahead = drift.horizontalDistance() < DRIFTS ? null : drift.normalize();
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (int n = 0; n < BEARINGS; n++)
        {
            double bearing = n * Math.PI * 2 / BEARINGS;
            for (double rise : RISES)
            {
                var way = new Vec3(Math.cos(bearing) * Math.cos(rise), Math.sin(rise), Math.sin(bearing) * Math.cos(rise));
                var start = flyer.add(way.scale(LEAD));
                double cost = stone(ground, start, flyer.subtract(way.scale(PAST / 2))) * STONE + from.distanceTo(start) * ROUND;
                if (ahead != null)
                    cost += (1 - ahead.dot(way)) / 2 * BEHIND;
                if (cost < least)
                {
                    least = cost;
                    best = way.scale(LEAD);
                }
            }
        }
        return best;
    }

    /** How many blocks of stone lie on a line. */
    static int stone(HallGround ground, Vec3 from, Vec3 to)
    {
        int steps = (int) Math.ceil(from.distanceTo(to)), met = 0;
        for (int step = 0; step <= steps; step++)
        {
            var at = from.lerp(to, (double) step / Math.max(1, steps));
            if (ground.solid((int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z)))
                met++;
        }
        return met;
    }

    /** The way it goes from a place to pass through a flyer, allowing for some of where they are heading. */
    public static Vec3 heading(Vec3 from, Vec3 flyer, Vec3 drift)
    {
        double ticks = from.distanceTo(flyer) / PASS_SPEED;
        var way = flyer.add(drift.scale(ticks * FORESIGHT)).subtract(from);
        return way.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : way.normalize();
    }

    /**
     * Whether it goes through somebody in a tick of a pass, its wings flat to its sides.
     *
     * @param at   where the middle of it was
     * @param gone how far on it went
     * @param body the middle of whom it may pass through
     * @param half half of how tall they are
     */
    public static boolean passes(Vec3 at, Vec3 heading, double gone, Vec3 body, double half)
    {
        var off = body.subtract(at);
        double along = off.dot(heading);
        if (along < -1.5 || along > gone + HEAD_AHEAD)
            return false;
        var aside = new Vec3(-heading.z, 0, heading.x);
        aside = aside.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : aside.normalize();
        var over = aside.cross(heading);
        return Math.abs(off.dot(aside)) <= PASS_ASIDE && Math.abs(off.dot(over)) <= PASS_OVER + half;
    }
}
