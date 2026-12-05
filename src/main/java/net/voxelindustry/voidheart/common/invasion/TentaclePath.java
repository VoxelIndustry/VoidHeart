package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The way a tentacle crawls over the ground from a rib's foot to its pool: a wavering line lying on the ground, climbing and dropping with it, every block
 * resting against the one before by a face, thick near its root. Pure, so it is unit tested.
 * <p>
 * The ground is a square grid of heights as {@link BasinFinder} reads it; positions are in the grid's cells and real heights.
 */
public final class TentaclePath
{
    public record Step(int x, int y, int z)
    {
    }

    // How far it wavers from the straight line at its middle, in blocks, and how many times
    private static final float WAVER       = 1.6F;
    private static final float WAVES       = 1.5F;
    // Its first share is two blocks thick
    private static final float THICK_SHARE = 0.35F;

    private TentaclePath()
    {
    }

    public static List<Step> path(int[] heights, int size, int fromX, int fromZ, int toX, int toZ, long seed)
    {
        var random = new Random(seed);
        float phase = random.nextFloat() * (float) Math.PI * 2;
        float waver = WAVER * (0.6F + random.nextFloat() * 0.8F) * (random.nextBoolean() ? 1 : -1);
        double dx = toX - fromX, dz = toZ - fromZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        double sideX = length > 0 ? -dz / length : 0, sideZ = length > 0 ? dx / length : 0;

        var cells = new ArrayList<int[]>();
        cells.add(new int[] { fromX, fromZ });
        int samples = Math.max(1, (int) Math.ceil(length * 3));
        for (int i = 1; i <= samples; i++)
        {
            double t = i / (double) samples;
            double off = waver * Math.sin(t * Math.PI * WAVES * 2 + phase) * Math.sin(t * Math.PI);
            int x = clamp((int) Math.round(fromX + dx * t + sideX * off), size);
            int z = clamp((int) Math.round(fromZ + dz * t + sideZ * off), size);
            var last = cells.getLast();
            // Step one axis at a time, so each cell meets the last by a side
            while (last[0] != x || last[1] != z)
            {
                int nx = last[0] + Integer.signum(x - last[0]);
                int nz = last[1];
                if (nx == last[0])
                    nz = last[1] + Integer.signum(z - last[1]);
                last = new int[] { nx, nz };
                cells.add(last);
            }
        }

        var steps = new ArrayList<Step>();
        int previousY = Integer.MIN_VALUE;
        for (int i = 0; i < cells.size(); i++)
        {
            int x = cells.get(i)[0], z = cells.get(i)[1];
            int y = heights[x + z * size] + 1;
            if (previousY != Integer.MIN_VALUE && y != previousY)
            {
                var last = steps.getLast();
                // Rising, it climbs the face of the step it leaves; dropping, it hangs down the face it comes to
                if (y > previousY)
                    for (int climb = previousY + 1; climb <= y; climb++)
                        steps.add(new Step(last.x(), climb, last.z()));
                else
                    for (int drop = previousY; drop > y; drop--)
                        steps.add(new Step(x, drop, z));
            }
            steps.add(new Step(x, y, z));
            if (i < cells.size() * THICK_SHARE)
                steps.add(new Step(x, y + 1, z));
            previousY = y;
        }
        return dedupe(steps);
    }

    private static List<Step> dedupe(List<Step> steps)
    {
        var seen = new java.util.HashSet<Step>();
        var kept = new ArrayList<Step>(steps.size());
        for (var step : steps)
            if (seen.add(step))
                kept.add(step);
        return kept;
    }

    private static int clamp(int value, int size)
    {
        return Math.clamp(value, 0, size - 1);
    }
}
