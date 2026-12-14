package net.voxelindustry.voidheart.common.invasion.keep;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Finds everywhere a player on foot gets to in a keep's whole fortress from a starting point, climbing only up stairs and dropping up to three. The land
 * round it is left out, so a route never leans on it.
 */
final class KeepWalker
{
    private static final int   MAX_DROP = 3;
    private static final int[] DX       = { 0, 1, 0, -1 };
    private static final int[] DZ       = { -1, 0, 1, 0 };

    private final KeepPlan  plan;
    private final Set<Long> reached = new HashSet<>();

    KeepWalker(KeepPlan plan, int[] start)
    {
        this.plan = plan;
        if (!canStand(start[0], start[1], start[2]))
            throw new IllegalArgumentException("Nowhere to stand at " + start[0] + " " + start[1] + " " + start[2]);

        var open = new ArrayDeque<int[]>();
        open.add(start);
        reached.add(key(start[0], start[1], start[2]));
        while (!open.isEmpty())
        {
            int[] at = open.poll();
            for (int direction = 0; direction < 4; direction++)
            {
                int x = at[0] + DX[direction];
                int z = at[2] + DZ[direction];
                for (int y = at[1] + 1; y >= at[1] - MAX_DROP; y--)
                {
                    // Climbing needs room over the head before the step, and a stair to walk up
                    if (y == at[1] + 1 && (!isOpen(at[0], at[1] + 2, at[2]) || KeepBlock.of(plan.code(x, y - 1, z)) != KeepBlock.STAIRS))
                        continue;
                    if (!canStand(x, y, z))
                    {
                        if (y <= at[1] && !isOpen(x, y + 1, z))
                            break;
                        continue;
                    }
                    if (reached.add(key(x, y, z)))
                        open.add(new int[] { x, y, z });
                    break;
                }
            }
        }
    }

    boolean reaches(int[] at)
    {
        return reached.contains(key(at[0], at[1], at[2]));
    }

    boolean canStand(int x, int y, int z)
    {
        return isOpen(x, y, z) && isOpen(x, y + 1, z) && KeepBlock.of(plan.code(x, y - 1, z)).isSolid();
    }

    boolean isOpen(int x, int y, int z)
    {
        var block = KeepBlock.of(plan.code(x, y, z));
        return block == KeepBlock.NONE || block == KeepBlock.AIR;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) (z & 0xFFFFF) << 20) | (y & 0xFFFFF);
    }
}
