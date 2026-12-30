package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * How a docked tentacle lies: held by the spire, a line down to its crown swaying only in its middle; loose, slumped to the ground, bending over beside
 * the tear and lying out across the land, its end feeling slowly round, so that every valve on its lowest reach comes within a player's. The server hangs
 * the valves by it and every client draws by it. Pure but for {@link #ground}, so it is unit tested.
 */
public final class TentacleSlump
{
    // Loose: how much of its end lies flat, and the quarter circle it bends down to that by, in blocks
    public static final double LIES = 16;
    public static final double BEND = 12;
    // How far off the tear it comes down, so it doesn't lie over it, and how high its middle lies over the ground
    private static final double ASIDE = 5;
    public static final double LIFT   = 2;
    // Its lowest reach, valves and all, keeps its length: only what is above gives the slack, in blocks from its tip
    private static final double KEPT  = 30;
    // The most of it that keeps its length, so one docked high on a mountain, close under the tear, still reaches up to its root
    private static final double KEPT_SHARE = 0.75;
    // How it feels round: a slow turn, a swing to and fro on top of it, and a wriggle along its end, in radians and blocks
    private static final double TURN_RATE    = 0.0015;
    private static final double SWING        = 0.35;
    private static final double SWING_RATE   = 0.011;
    private static final double WRIGGLE      = 1.5;
    private static final double WRIGGLE_RATE = 0.045;
    private static final double WRIGGLE_FIT  = 0.25;
    // The least and most the ground may rise or sink under it, in blocks from the breach's core
    private static final int SINKS = -8;
    private static final int RISES = 5;

    /**
     * How high the ground lies at a spot, all from the breach's core.
     */
    @FunctionalInterface
    public interface Ground
    {
        double height(double x, double z);
    }

    private TentacleSlump()
    {
    }

    /**
     * The ground round a breach's core, smoothed so what lies on it doesn't jolt, and level with the core where it isn't loaded.
     */
    public static Ground ground(Level level, int coreX, int coreY, int coreZ)
    {
        return (x, z) -> (top(level, coreX, coreY, coreZ, x, z) + top(level, coreX, coreY, coreZ, x + 2, z) + top(level, coreX, coreY, coreZ, x - 2, z)
                + top(level, coreX, coreY, coreZ, x, z + 2) + top(level, coreX, coreY, coreZ, x, z - 2)) / 5D;
    }

    private static int top(Level level, int coreX, int coreY, int coreZ, double x, double z)
    {
        var at = BlockPos.containing(coreX + 0.5 + x, coreY, coreZ + 0.5 + z);
        if (!level.hasChunkAt(at))
            return 0;
        return Math.clamp(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - coreY, SINKS, RISES);
    }

    /**
     * Which way its end lies out from the tear at a time, in radians from +x toward +z.
     */
    public static double heading(double time, long seed)
    {
        double phase = (seed & 0xFFFF) / 65536D * Math.PI * 2;
        return phase + time * TURN_RATE + SWING * Math.sin(time * SWING_RATE + phase);
    }

    /**
     * Where a point along it lies, {x, y, z} in blocks from the middle of its breach's core.
     *
     * @param up    how far over its tip the point is while it is held
     * @param whole how long it is while held, from the crown to its root
     * @param dock  how high over the core it docks
     * @param loose how loose it is, from 0 to 1, see {@link TentacleGrip#looseness}
     */
    public static double[] at(double up, double whole, double dock, double time, long seed, float loose, Ground ground)
    {
        float s = (float) Math.clamp(1 - up / whole, 0, 1);
        var sway = TentacleShape.sway(s, time, seed, true, -1);
        var held = new double[] { sway[0], dock + up, sway[1] };
        if (loose <= 0)
            return held;
        var slumped = slumped(up, s, whole, dock, time, seed, ground);
        for (int axis = 0; axis < 3; axis++)
            slumped[axis] = held[axis] + (slumped[axis] - held[axis]) * loose;
        return slumped;
    }

    private static double[] slumped(double up, float s, double whole, double dock, double time, long seed, Ground ground)
    {
        double arc = BEND * Math.PI / 2;
        // As long as it takes to lie, bend and then climb straight to its root
        double length = LIES + arc + dock + whole - BEND - LIFT;
        double kept = Math.min(KEPT, whole * KEPT_SHARE);
        double along = up <= kept ? up : kept + (up - kept) * (length - kept) / (whole - kept);

        double out, high;
        if (along <= LIES)
        {
            out = BEND + LIES - along;
            high = 0;
        }
        else if (along <= LIES + arc)
        {
            double angle = (along - LIES) / BEND;
            out = BEND * (1 - Math.sin(angle));
            high = BEND * (1 - Math.cos(angle));
        }
        else
        {
            out = 0;
            high = BEND + along - LIES - arc;
        }
        out += ASIDE * s * s * s;

        double heading = heading(time, seed);
        double wriggle = WRIGGLE * Math.max(0, 1 - along / (LIES + arc)) * Math.sin(time * WRIGGLE_RATE - along * WRIGGLE_FIT);
        var free = TentacleShape.sway(s, time, seed, false, -1);
        double x = Math.cos(heading) * out - Math.sin(heading) * wriggle + free[0] * 0.5;
        double z = Math.sin(heading) * out + Math.cos(heading) * wriggle + free[1] * 0.5;
        // It lies on the land, which it follows less the higher it has risen off it
        double rests = Math.max(0, 1 - high / BEND);
        return new double[] { x, LIFT + high + (rests > 0 ? rests * ground.height(x, z) : 0), z };
    }
}
