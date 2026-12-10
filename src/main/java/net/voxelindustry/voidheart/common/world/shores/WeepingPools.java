package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The shapes the Weeping's pools of black blood take on open ground: a single puddle, or a blob a few blocks across, always joined to its first block
 * so it reads as one pool. Pure, so the shapes can be tested without a world.
 */
public final class WeepingPools
{
    /** How often, in ticks, each player under the rain may start a pool near them, the chance scaled by how hard it falls. */
    public static final int EVERY  = 20;
    /** How far from a player a pool may start. */
    public static final int REACH  = 20;
    /** The widest a pool spreads from its first block. */
    public static final int RADIUS = 2;

    private static final float LONE_SHARE  = 0.3F;
    private static final float SMALL_SHARE = 0.45F;
    /** How far a cell's distance may wander from the pool's radius before it is left dry, so edges come out ragged. */
    private static final double JITTER     = 0.9;

    private WeepingPools()
    {
    }

    /** The blocks of one pool as x and z offsets from its first block, which comes first, each joined to an earlier one by a side. */
    public static List<int[]> cells(long seed)
    {
        var random = new SplittableRandom(seed);
        float size = random.nextFloat();
        int radius = size < LONE_SHARE ? 0 : size < LONE_SHARE + SMALL_SHARE ? 1 : RADIUS;

        var cells = new ArrayList<int[]>();
        cells.add(new int[] { 0, 0 });
        if (radius == 0)
            return cells;

        var wet = new boolean[2 * RADIUS + 1][2 * RADIUS + 1];
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dz = -radius; dz <= radius; dz++)
            {
                double reach = radius + 0.5 + (random.nextDouble() * 2 - 1) * JITTER;
                wet[dx + RADIUS][dz + RADIUS] = dx * dx + dz * dz <= reach * reach;
            }
        }
        // Grow outward from the first block, so only cells joined to it by a side are kept
        var joined = new boolean[2 * RADIUS + 1][2 * RADIUS + 1];
        joined[RADIUS][RADIUS] = true;
        for (int index = 0; index < cells.size(); index++)
        {
            var cell = cells.get(index);
            for (var step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int x = cell[0] + step[0];
                int z = cell[1] + step[1];
                if (Math.abs(x) > radius || Math.abs(z) > radius || joined[x + RADIUS][z + RADIUS] || !wet[x + RADIUS][z + RADIUS])
                    continue;
                joined[x + RADIUS][z + RADIUS] = true;
                cells.add(new int[] { x, z });
            }
        }
        return cells;
    }
}
