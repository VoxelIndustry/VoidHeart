package net.voxelindustry.voidheart.common.ley.anchor;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * The worn paving an Old Anchor stands on: polished round its foot, broken bricks thinning out toward the edge, and the stumps of
 * monoliths that once ringed it. Pure and drawn from the anchor's node alone, so it is the same whenever it is laid.
 */
public final class AnchorPlaza
{
    public static final int RADIUS = 4;
    /** Stumps stand on the diagonals, this far out on each axis. */
    public static final int STUMP_OFFSET = 3;
    public static final int MAX_STUMP = 2;

    private static final double POLISHED_REACH = 1.5;
    private static final float STUMP_CHANCE = 0.7F;

    public enum Paving
    {
        POLISHED,
        BRICKS,
        CRACKED,
        PLAIN
    }

    /**
     * @param stump blocks of broken monolith standing on this cell, or 0
     */
    public record Cell(int dx, int dz, Paving paving, int stump)
    {
    }

    private AnchorPlaza()
    {
    }

    public static List<Cell> plan(long nodeId)
    {
        var random = RandomSource.create(nodeId * 0x9E3779B97F4A7C15L + 0x5DEECE66DL);
        var cells = new ArrayList<Cell>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
        {
            for (int dz = -RADIUS; dz <= RADIUS; dz++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > RADIUS + 0.5)
                    continue;

                boolean stumpSpot = Math.abs(dx) == STUMP_OFFSET && Math.abs(dz) == STUMP_OFFSET;
                int stump = stumpSpot && random.nextFloat() < STUMP_CHANCE ? 1 + random.nextInt(MAX_STUMP) : 0;
                if (distance <= POLISHED_REACH)
                {
                    cells.add(new Cell(dx, dz, Paving.POLISHED, 0));
                    continue;
                }
                if (stump == 0 && random.nextFloat() > keep(distance))
                    continue;
                cells.add(new Cell(dx, dz, material(random), stump));
            }
        }
        return cells;
    }

    /**
     * Whole near the anchor, a few broken pieces at the rim.
     */
    static float keep(double distance)
    {
        if (distance <= 2.5)
            return 0.9F;
        return distance <= 3.5 ? 0.6F : 0.3F;
    }

    private static Paving material(RandomSource random)
    {
        int roll = random.nextInt(20);
        if (roll < 10)
            return Paving.BRICKS;
        return roll < 17 ? Paving.CRACKED : Paving.PLAIN;
    }
}
