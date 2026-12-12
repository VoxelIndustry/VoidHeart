package net.voxelindustry.voidheart.common.invasion;

import java.util.function.IntBinaryOperator;

/**
 * Where a breach's land lies under water. A column is wet where the world was made with water over its floor: its surface, fluids counted, stands
 * higher than its solid floor, as {@code LeyHeights.isSubmerged} tells a submerged node. Both heights are those a heightmap gives, the first y over the
 * top block, so a wet column's top water block lies at its surface less one. Pure, so it is unit tested.
 */
public final class BreachWaters
{
    // How far apart the columns sampled for a breach's wet share lie
    public static final int SAMPLE_STEP = 8;

    private BreachWaters()
    {
    }

    /**
     * @param surface the first y over the column's top block, fluids counted
     * @param floor   the first y over its top solid block
     */
    public static boolean wet(int surface, int floor)
    {
        return floor < surface;
    }

    /**
     * The y of a wet column's top water block, where a raft lies.
     */
    public static int waterTop(int surface)
    {
        return surface - 1;
    }

    /**
     * The share of columns within a radius of a point that are wet, sampled every {@link #SAMPLE_STEP} blocks.
     *
     * @param surface the first y over each column's top block, fluids counted
     * @param floor   the first y over each column's top solid block
     * @return from 0, all dry, to 1, all wet
     */
    public static float wetShare(IntBinaryOperator surface, IntBinaryOperator floor, int x, int z, int radius, int step)
    {
        int wet = 0, sampled = 0;
        int reach = radius / step * step;
        for (int dx = -reach; dx <= reach; dx += step)
        {
            for (int dz = -reach; dz <= reach; dz += step)
            {
                if (dx * dx + dz * dz > radius * radius)
                    continue;
                sampled++;
                if (wet(surface.applyAsInt(x + dx, z + dz), floor.applyAsInt(x + dx, z + dz)))
                    wet++;
            }
        }
        return sampled == 0 ? 0 : wet / (float) sampled;
    }
}
