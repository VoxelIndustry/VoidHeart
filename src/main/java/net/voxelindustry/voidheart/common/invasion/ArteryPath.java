package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.List;

/**
 * The way an artery runs over the land from an infestation's nexus back to its breach: a gentle meander, seeded so it is the same every time it is
 * planned, laid as a chain of columns each touching the last on a side or a corner, so the cord it is drawn as never breaks and runs aslant corner to
 * corner rather than in steps. It starts beside the nexus and stops on reaching the breach's flesh, which carries the mass on. Pure, so it is unit tested.
 */
public final class ArteryPath
{
    // How far the meander strays from the straight line at most, and at most as a share of the way
    private static final double MEANDER_MAX   = 7;
    private static final double MEANDER_SHARE = 0.08;
    // Samples a block along the curve, so no column is skipped
    private static final double STEP          = 0.25;

    private ArteryPath()
    {
    }

    /**
     * A column of the path.
     */
    public record Column(int x, int z)
    {
    }

    /**
     * @param fromX      the nexus's column
     * @param toX        the breach's core's column
     * @param stopRadius how far from the core it stops, the breach's reach
     * @param seed       what shapes its meander
     * @return the columns from beside the nexus to the edge of the reach, empty where the nexus already lies within it
     */
    public static List<Column> plan(int fromX, int fromZ, int toX, int toZ, double stopRadius, long seed)
    {
        double ax = fromX + 0.5, az = fromZ + 0.5, bx = toX + 0.5, bz = toZ + 0.5;
        double dx = bx - ax, dz = bz - az, length = Math.sqrt(dx * dx + dz * dz);
        var columns = new ArrayList<Column>();
        if (length <= stopRadius || length < 1)
            return columns;
        // Across the way, how far it strays and how many times it turns back
        double px = -dz / length, pz = dx / length;
        var random = new java.util.Random(seed);
        double amplitude = Math.min(MEANDER_MAX, length * MEANDER_SHARE) * (0.6 + random.nextDouble() * 0.4) * (random.nextBoolean() ? 1 : -1);
        double waves = 1 + random.nextInt(3);
        double phase = random.nextDouble() * Math.PI * 2;

        int lastX = fromX, lastZ = fromZ;
        double stop2 = stopRadius * stopRadius;
        for (double along = 0; along <= length; along += STEP)
        {
            double t = along / length;
            // Held to the line at both ends, so it leaves the nexus and meets the flesh head on
            double stray = amplitude * Math.sin(Math.PI * t) * Math.sin(waves * Math.PI * t * 2 + phase);
            int x = (int) Math.floor(ax + dx * t + px * stray), z = (int) Math.floor(az + dz * t + pz * stray);
            if (x == lastX && z == lastZ)
                continue;
            // A jump of more than one block can't happen at this step, but stays safe: it steps toward it a column at a time, aslant where it can
            while (lastX != x || lastZ != z)
            {
                lastX += Integer.signum(x - lastX);
                lastZ += Integer.signum(z - lastZ);
                if (!add(columns, lastX, lastZ, bx, bz, stop2))
                    return smooth(columns);
            }
        }
        return smooth(columns);
    }

    /**
     * Cuts the corner off every step and turn, a side step then one across it, so the cord goes aslant there instead of in a stair.
     */
    private static List<Column> smooth(List<Column> columns)
    {
        var smooth = new ArrayList<Column>(columns.size());
        for (var column : columns)
        {
            int size = smooth.size();
            if (size >= 2)
            {
                var before = smooth.get(size - 2);
                if (Math.abs(column.x() - before.x()) == 1 && Math.abs(column.z() - before.z()) == 1)
                    smooth.removeLast();
            }
            smooth.add(column);
        }
        return smooth;
    }

    /**
     * Adds a column unless it reached the flesh or the nexus's own, or doubles back onto one already laid.
     *
     * @return whether to go on
     */
    private static boolean add(List<Column> columns, int x, int z, double bx, double bz, double stop2)
    {
        double ox = x + 0.5 - bx, oz = z + 0.5 - bz;
        if (ox * ox + oz * oz <= stop2)
            return false;
        var column = new Column(x, z);
        // A meander folding back over itself is cut short there rather than crossing
        if (columns.contains(column))
            return false;
        columns.add(column);
        return true;
    }

    /**
     * The side a column lies on from another touching it.
     */
    public static ArterySide side(Column from, Column to)
    {
        return ArterySide.of(to.x() - from.x(), to.z() - from.z());
    }
}
