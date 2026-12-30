package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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
    public static final double KEPT   = 30;
    // The most of it that keeps its length, so one docked high on a mountain, close under the tear, still reaches up to its root
    private static final double KEPT_SHARE = 0.75;
    // How it feels round: a slow turn, a swing to and fro on top of it, and a wriggle along its end, in radians and blocks
    private static final double TURN_RATE    = 0.0015;
    private static final double SWING        = 0.35;
    private static final double SWING_RATE   = 0.011;
    private static final double WRIGGLE      = 1.5;
    private static final double WRIGGLE_RATE = 0.045;
    private static final double WRIGGLE_FIT  = 0.25;
    // The farthest the ground may sink under it, in blocks from the breach's core
    private static final int SINKS = -24;
    // How far apart the points it lies over are, in blocks
    private static final int GRID  = 4;
    // How high over its lying end it follows the land whole, and past that over how much it stops following it
    private static final double FOLLOWS = BEND / 2;
    private static final double LEAVES  = 24;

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
     * The top of the land in a column, in whole blocks, all from the breach's core.
     */
    @FunctionalInterface
    public interface Tops
    {
        int at(int x, int z);
    }

    /**
     * The ground round a breach's core, see {@link #over}, and level with the core where it isn't loaded.
     */
    public static Ground ground(Level level, int coreX, int coreY, int coreZ)
    {
        return over((x, z) -> top(level, coreX + x, coreY, coreZ + z));
    }

    /**
     * Ground laid over the land's tops: never under the land, however steep, and without a step, so what lies on it is neither buried nor jolted. It
     * remembers what it looked at, so one is made for each moment.
     */
    public static Ground over(Tops tops)
    {
        var highest = new Long2IntOpenHashMap();
        // Points next to each other look at the same columns
        var known = new Long2IntOpenHashMap();
        Tops once = (x, z) -> known.computeIfAbsent(key(x, z), key -> tops.at(x, z));
        return (x, z) ->
        {
            // Columns run from their middle here, as the core's does
            double gx = (x + 0.5) / GRID, gz = (z + 0.5) / GRID;
            int cx = (int) Math.floor(gx), cz = (int) Math.floor(gz);
            double fx = gx - cx, fz = gz - cz;
            return (highest(highest, once, cx, cz) * (1 - fx) + highest(highest, once, cx + 1, cz) * fx) * (1 - fz)
                    + (highest(highest, once, cx, cz + 1) * (1 - fx) + highest(highest, once, cx + 1, cz + 1) * fx) * fz;
        };
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /**
     * The highest top round a point of the grid, as far as the points next to it.
     */
    private static int highest(Long2IntOpenHashMap known, Tops tops, int cx, int cz)
    {
        long key = key(cx, cz);
        if (known.containsKey(key))
            return known.get(key);
        int highest = Integer.MIN_VALUE;
        for (int dx = -GRID; dx <= GRID; dx++)
            for (int dz = -GRID; dz <= GRID; dz++)
                highest = Math.max(highest, tops.at(cx * GRID + dx, cz * GRID + dz));
        known.put(key, highest);
        return highest;
    }

    private static int top(Level level, int x, int coreY, int z)
    {
        var at = new BlockPos.MutableBlockPos(x, coreY, z);
        if (!level.hasChunkAt(at))
            return 0;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // It lies on the land, not on what stands on it: the breach's ribs and towers, and trees
        while (top > coreY + SINKS && passes(level.getBlockState(at.setY(top - 1))))
            top--;
        return Math.max(top - coreY, SINKS);
    }

    private static boolean passes(BlockState state)
    {
        return state.isAir() || state.is(InvasionContent.RIB_BONE) || state.is(InvasionContent.RIB_SINEW) || state.is(InvasionContent.BREACH_CAPILLARY)
                || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
    }

    /**
     * How much of its length from its tip it keeps when it falls, valves and all.
     */
    public static double kept(double whole)
    {
        return Math.min(KEPT, whole * KEPT_SHARE);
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
        double kept = kept(whole);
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
        // It lies on the land, down a slope as far up as its valves hang and less the higher it rises past them, and never under it
        double land = ground.height(x, z);
        double y = land >= 0 ? Math.max(high, land) : high + land * Math.clamp(1 - (high - FOLLOWS) / LEAVES, 0, 1);
        return new double[] { x, Math.min(LIFT + y, dock + whole), z };
    }
}
