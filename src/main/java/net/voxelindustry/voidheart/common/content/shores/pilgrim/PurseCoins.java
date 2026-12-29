package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The coins the Almoner's Purse drops from the foes its carrier slays, pure: each hops from where its foe fell to the floor under it and lies there until a
 * foe steps on it, then opens quickly and snaps shut; left lying long enough it springs on its own, on nothing. It bites as
 * the Almoner's coins do ({@link AlmonerPattern}), but softer, its jaw reaching wider, since a foe walks over it rather than standing still.
 */
public final class PurseCoins
{
    /** How long a coin hops from its foe to the floor, how far round where its foe fell it lands, and how far down it looks for floor. */
    public static final int    HOP     = 8;
    public static final double SCATTER = 0.3;
    public static final int    FALLS   = 8;
    /** How long a coin lies waiting for a foe before it springs on its own, and how many one carrier may have waiting at once. */
    public static final int    LASTS   = 600;
    public static final int    MOST    = 6;
    /** How quickly it opens and snaps once a foe steps on it, and how far its jaw reaches flat. */
    public static final int    SPRING  = 3;
    public static final double REACH   = 1;
    /** How hard it bites, whatever the Almoner's own coins do. */
    public static final float  BITE    = 8;
    /** The fastest a foe walks, in blocks a tick, that a coin should still catch going straight over it. */
    public static final double FASTEST = 0.45;

    private PurseCoins()
    {
    }

    /** The tick a coin that hops so long springs on its own if no foe steps on it first. */
    public static int snapsAt(int hop)
    {
        return hop + LASTS;
    }

    /** The tick a coin snaps on once a foe steps on it at a tick: never later than it would have. */
    public static int springs(int now, int snaps)
    {
        return Math.min(snaps, now + SPRING);
    }

    /** Whether a foe stepping onto a coin's reach at its edge and going straight over it at that speed is still in its reach when it snaps. */
    public static boolean catches(double speed)
    {
        return speed * SPRING <= 2 * REACH;
    }
}
