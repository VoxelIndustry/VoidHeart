package net.voxelindustry.voidheart.common.content.rune;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Where Rime Glaze lays its ice: the columns of floor ahead of its caster, from the block in front of them out to {@link #LENGTH} blocks, one wide at first
 * and widening as it goes. Each column has a rank from 0 to 1 that says when it cracks once the glaze gives way: the edges and the far end go first, the
 * middle near the caster last.
 */
public final class GlazeCells
{
    public static final int    LENGTH = 8;
    /** How finely the way is stepped along and across, in blocks. */
    private static final double STEP  = 0.25;

    public record Column(int dx, int dz, float rank)
    {
    }

    private GlazeCells()
    {
    }

    /** Half the glaze's width this far along it, past its middle column: one, then three, then five wide. */
    static double halfWidth(double along)
    {
        return along < 3 ? 0 : along < 6 ? 1 : 2;
    }

    /**
     * The columns, as offsets from the block the caster stands in, heading the way a yaw in degrees faces.
     */
    public static List<Column> columns(float yaw)
    {
        double rad = Math.toRadians(yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        // To the caster's right
        double rx = -fz, rz = fx;
        var ranks = new LinkedHashMap<Long, Column>();
        for (double along = 1; along <= LENGTH; along += STEP)
        {
            double half = halfWidth(along);
            for (double across = -half; across <= half + 1.0E-9; across += STEP)
            {
                int dx = (int) Math.floor(0.5 + fx * along + rx * across);
                int dz = (int) Math.floor(0.5 + fz * along + rz * across);
                if (dx == 0 && dz == 0)
                    continue;
                float rank = (float) Math.max(Math.abs(across) / 2, along / LENGTH);
                long key = ((long) dx << 32) ^ (dz & 0xFFFFFFFFL);
                var held = ranks.get(key);
                // A column cracks when the earliest of its points would, its outermost
                if (held == null || held.rank() < rank)
                    ranks.put(key, new Column(dx, dz, rank));
            }
        }
        return new ArrayList<>(ranks.values());
    }

    /**
     * Whether a column of this rank still holds, with the glaze this far through cracking, from 0 whole to 1 gone.
     */
    public static boolean holds(float rank, float cracked)
    {
        return cracked <= 0 || rank < 1 - cracked;
    }
}
