package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rule of the Almoner's alms tables. The first stack a player takes from an alms table's urn is theirs freely; another taken within a minute of their
 * last is greed, and a heaped bowl on the table flings a handful of the hall's biting coins round them, which lie glinting a moment, then snap shut on
 * whoever still stands on them, more gently than the Almoner's own. A bowl flung from lies empty a while, then heaps again. Pure.
 */
public final class AlmsGreed
{
    /** How long after a take another counts as greed. */
    public static final int    WINDOW     = 60 * 20;
    /** How many coins a bowl flings, how near and how far round the taker they fall, the first under them, and how far apart. */
    public static final int    COINS      = 5;
    public static final double NEAR       = 1.3;
    public static final double FAR        = 2.8;
    public static final double SPACING    = 1.3;
    private static final int   TRIES      = 40;
    /** How long a coin lies glinting once landed before it snaps, a little shorter than in the hall, and how hard it bites. */
    public static final int    LIES       = 40;
    public static final float  BITE       = 4;
    /** How long a bowl flung from lies empty before it heaps again. */
    public static final int    REFILL     = 3 * 60 * 20;
    /** A take no earlier one stands before. */
    public static final long   NEVER      = Long.MIN_VALUE;

    private AlmsGreed()
    {
    }

    /** Whether a take on a tick is greed, the taker's last one having been on another, or {@link #NEVER}. */
    public static boolean greedy(long last, long now)
    {
        return last != NEVER && now >= last && now - last < WINDOW;
    }

    /** Where a handful falls round the taker on open ground, as flat offsets from them, the first under them. */
    public static List<double[]> scatter(long seed)
    {
        return scatter(seed, (x, z) -> true);
    }

    /**
     * Where a handful falls round the taker, as flat offsets from them, the first under them; as many as fit with room between on ground that takes a coin,
     * up to {@link #COINS}, so a wall or a table beside them only moves the rest elsewhere.
     */
    public static List<double[]> scatter(long seed, Ground ground)
    {
        var random = new Random(seed);
        var coins = new ArrayList<double[]>(COINS);
        coins.add(new double[] { 0, 0 });
        for (int tries = 0; coins.size() < COINS && tries < COINS * TRIES; tries++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double reach = Math.sqrt(NEAR * NEAR + random.nextDouble() * (FAR * FAR - NEAR * NEAR));
            double x = Math.cos(angle) * reach, z = Math.sin(angle) * reach;
            boolean clear = true;
            for (double[] coin : coins)
            {
                double dx = coin[0] - x, dz = coin[1] - z;
                clear &= dx * dx + dz * dz >= SPACING * SPACING;
            }
            if (clear && ground.takes(x, z))
                coins.add(new double[] { x, z });
        }
        return coins;
    }

    /** Whether a coin may land at a flat offset from the taker. */
    @FunctionalInterface
    public interface Ground
    {
        boolean takes(double x, double z);
    }
}
