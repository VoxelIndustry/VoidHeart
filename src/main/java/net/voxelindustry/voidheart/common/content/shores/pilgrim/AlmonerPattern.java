package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Almoner's biting coins: how many it flings, where they fall round its target, how long each flies and lies glinting before it opens and snaps shut,
 * and whom its jaw takes. The first coin falls where its target stands and the rest round them, never so near one another that a player can't stand
 * between two jaws.
 */
public final class AlmonerPattern
{
    /** Coins in a handful with its runes whole, and how many more at each step its pattern grows. */
    public static final int    COINS       = 5;
    public static final int    COINS_STEP  = 3;
    /** How near and far from its target the coins after the first fall, the far reach growing at each step. */
    public static final double NEAR        = 1.8;
    public static final double FAR         = 4.2;
    public static final double FAR_STEP    = 0.6;
    /** How far apart any two coins fall at the least, flat. */
    public static final double SPACING     = 2.2;
    private static final int   TRIES       = 40;
    /** The coins it scatters round itself at whoever keeps to its side: how far out each ring of them lies and how many in it, and how long they lie. */
    public static final double[] SCATTER_RADII = { 1.9, 3.4 };
    public static final int[]    SCATTER_COINS = { 6, 10 };
    public static final int      SCATTER_LIES  = 30;
    /** How far apart a scattered coin and one under someone lie at the least, so their jaws don't cross. */
    public static final double   SCATTER_SPACING = 1.5;

    /** Ticks a coin flies before it lands, and the tick more each coin after the first takes, so a handful lands in a patter. */
    public static final int    FLIGHT      = 12;
    public static final int    STAGGER     = 1;
    /** How high over the straight line from the purse a coin's arc rises, at the least and for each block it flies. */
    public static final double ARC         = 1.2;
    public static final double ARC_PER     = 0.15;
    /** Ticks a coin lies glinting once landed before it snaps, the last of them opening its mouth, and how far open it gapes, 0 to 1. */
    public static final int    LIES        = 60;
    public static final int    OPENS       = 14;
    public static final float  GAPE        = 1;
    /** Ticks its jaw takes to slam shut, how long it stays shut, and how long it keeps chewing on whoever it bit. */
    public static final int    SNAP        = 2;
    public static final int    SHUT        = 8;
    public static final int    CHEWS       = 20;

    /** How far from a coin flat whoever's feet stand is bitten, and how far under and over it. */
    public static final double BITE_REACH  = 0.75;
    public static final double BITE_BELOW  = 0.5;
    public static final double BITE_ABOVE  = 0.9;
    public static final float  BITE_DAMAGE = 50;
    /** How long whoever it bit is held near still, and how hard. */
    public static final int    HELD        = 20;
    public static final int    HELD_LEVEL  = 4;

    /** Where on the Almoner its purse hangs, in blocks before it, to its right and over its feet. */
    public static final double PURSE_AHEAD = 0.65;
    public static final double PURSE_RIGHT = 0.4;
    public static final double PURSE_UP    = 1.45;

    private AlmonerPattern()
    {
    }

    /** How many coins it flings at a step. */
    public static int coins(int step)
    {
        return COINS + COINS_STEP * Math.max(0, step);
    }

    /** How far from its target the coins fall at the most at a step. */
    public static double far(int step)
    {
        return FAR + FAR_STEP * Math.max(0, step);
    }

    /**
     * Where a handful falls round its target, as flat offsets from them, the first under them; as many as fit with room between, up to {@link #coins}.
     */
    public static List<double[]> scatter(long seed, int step)
    {
        var random = new Random(seed);
        int count = coins(step);
        double far = far(step);
        var coins = new ArrayList<double[]>(count);
        coins.add(new double[] { 0, 0 });
        for (int tries = 0; coins.size() < count && tries < count * TRIES; tries++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            // Even over the ring's area, so the far part isn't left thin
            double reach = Math.sqrt(NEAR * NEAR + random.nextDouble() * (far * far - NEAR * NEAR));
            double x = Math.cos(angle) * reach, z = Math.sin(angle) * reach;
            if (clear(coins, x, z))
                coins.add(new double[] { x, z });
        }
        return coins;
    }

    private static boolean clear(List<double[]> coins, double x, double z)
    {
        return clear(coins, x, z, SPACING);
    }

    /** Whether a place lies so far from every coin, flat. */
    public static boolean clear(List<double[]> coins, double x, double z, double spacing)
    {
        for (double[] coin : coins)
        {
            double dx = coin[0] - x, dz = coin[1] - z;
            if (dx * dx + dz * dz < spacing * spacing)
                return false;
        }
        return true;
    }

    /** How long the coin flung in that order flies. */
    public static int flight(int order)
    {
        return FLIGHT + STAGGER * order;
    }

    /** How high its arc rises for a throw so far flat. */
    public static double arc(double distance)
    {
        return ARC + ARC_PER * distance;
    }

    /** The tick a coin that flies so long snaps shut on. */
    public static int snapsAt(int flight)
    {
        return flight + LIES;
    }

    /** How long a coin lasts in all, whether it bit or not. */
    public static int life(int flight, boolean bit)
    {
        return lifeFrom(snapsAt(flight), bit);
    }

    /** How long a coin that snaps shut on that tick lasts in all, whether it bit or not. */
    public static int lifeFrom(int snaps, boolean bit)
    {
        return snaps + SNAP + (bit ? CHEWS : SHUT);
    }

    /**
     * How far open its mouth is at an age, 0 shut to {@link #GAPE}: shut as it flies and lies, opening slowly over its last {@link #OPENS} ticks, then
     * slammed shut in {@link #SNAP}.
     */
    public static float open(float age, int flight)
    {
        return open(age, snapsAt(flight), OPENS);
    }

    /** How far open the mouth of a coin that snaps on that tick, opening over so many ticks before, is at an age. */
    public static float open(float age, int snaps, int opens)
    {
        if (age >= snaps)
            return GAPE * Math.max(0, 1 - (age - snaps) / SNAP);
        float opening = (age - (snaps - opens)) / opens;
        if (opening <= 0)
            return 0;
        // Eased in, so it creaks open and gapes in its last ticks
        return GAPE * opening * opening * (3 - 2 * opening);
    }

    /** How far along its throw a coin is, 0 leaving the purse to 1 landed. */
    public static float thrown(float age, int flight)
    {
        return Math.clamp(age / flight, 0, 1);
    }

    /** Whether its jaw takes someone whose feet stand at x, y, z when it snaps. */
    public static boolean bites(double coinX, double coinY, double coinZ, double x, double y, double z)
    {
        return bites(coinX, coinY, coinZ, x, y, z, BITE_REACH);
    }

    /** Whether a jaw reaching so far flat takes someone whose feet stand at x, y, z when it snaps. */
    public static boolean bites(double coinX, double coinY, double coinZ, double x, double y, double z, double reach)
    {
        double dx = x - coinX, dz = z - coinZ;
        return dx * dx + dz * dz <= reach * reach && y >= coinY - BITE_BELOW && y <= coinY + BITE_ABOVE;
    }
}
