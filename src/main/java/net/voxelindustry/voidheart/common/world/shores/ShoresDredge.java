package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;

/**
 * The rules of dredging the drift with a grapnel: it catches once it has sunk into the void past the land, off the strand's edge or a mooring's chain, a
 * few seconds after, and each stretch of the drift gives up one catch a tide, from the flotsam of one taken world. Pure.
 */
public final class ShoresDredge
{
    /** How wide a stretch of the drift is, each way, every one giving up one catch a tide. */
    public static final int    SPOT        = 32;
    /** How far under the strand's top a grapnel must sink, over a column with no land, before it is in the drift. */
    public static final int    SINK_BELOW  = 3;
    /** How long after it sinks in it catches, in ticks. */
    public static final int    BITE_LEAST  = 40;
    public static final int    BITE_MOST   = 100;
    /** How far the line pays out. */
    public static final double LINE        = 32;
    /** The most stacks of a roll the catch keeps, and the least. */
    public static final int    KEEP_MOST   = 2;
    private static final long  SALT        = 0xD2ED_6E5L;

    private ShoresDredge()
    {
    }

    /** Whether a grapnel at a height over a column whose land top is given is in the drift. */
    public static boolean inDrift(int landTop, double y)
    {
        return landTop == ShoresTerrain.NONE && y < ShoresTerrain.STRAND_TOP - SINK_BELOW;
    }

    /** The stretch of the drift a place lies in. */
    public static long spot(int x, int z)
    {
        return (long) Math.floorDiv(x, SPOT) << 32 | Math.floorDiv(z, SPOT) & 0xFFFF_FFFFL;
    }

    /** What decides a catch at a stretch on a tide: when it bites, which world it comes from and what it keeps. */
    public static long hash(long seed, long tide, long spot)
    {
        return DaedalusHash.mix(seed, tide, spot, SALT);
    }

    /** How long after sinking in a grapnel catches. */
    public static int biteAfter(long hash)
    {
        return BITE_LEAST + DaedalusHash.pick(DaedalusHash.mix(hash), BITE_MOST - BITE_LEAST + 1);
    }

    /** Which taken world's flotsam the catch is. */
    public static TakenOrigin origin(long hash)
    {
        return TakenOrigin.draw((DaedalusHash.mix(hash ^ 0x5EA) >>> 11) / (double) (1L << 53));
    }

    /** How many of the stacks a roll gives the catch keeps: one or two, never more than it gave. */
    public static int keep(long hash, int rolled)
    {
        return Math.min(rolled, 1 + DaedalusHash.pick(DaedalusHash.mix(hash ^ 0x6EE9), KEEP_MOST));
    }
}
