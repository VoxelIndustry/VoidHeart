package net.voxelindustry.voidheart.common.content.trawler;

/**
 * What stands between a set anchor and the mobs sent against it: four ribs arched over it, one on each side, one cracked away by each hit, then the anchor itself for a
 * few hits more. Left alone for a while, the broken ribs grow back from the floor and stand whole again. The anchor's own hits never come back.
 * A rib a visitation's glutton tore off and swallowed doesn't grow back until it retches them all up, when they stand at once. Pure, so it is unit
 * tested.
 */
public final class AnchorDefence
{
    /** Ribs stand on the block grid's axes round the anchor, the first due east and the rest following toward the south. */
    public static final int RIBS     = 4;
    public static final int ALL_RIBS = (1 << RIBS) - 1;

    public enum Outcome
    {
        ABSORBED,
        RIBS_DOWN,
        ANCHOR_HIT,
        ANCHOR_BROKEN
    }

    private int ribs;
    private int anchorHits;
    private int lull;
    private int eaten;

    public AnchorDefence()
    {
        this(ALL_RIBS, TrawlBalance.ANCHOR_HITS, 0, 0);
    }

    public AnchorDefence(int ribs, int anchorHits, int lull)
    {
        this(ribs, anchorHits, lull, 0);
    }

    public AnchorDefence(int ribs, int anchorHits, int lull, int eaten)
    {
        this.eaten = eaten & ALL_RIBS;
        this.ribs = ribs & ALL_RIBS & ~this.eaten;
        this.anchorHits = Math.clamp(anchorHits, 0, TrawlBalance.ANCHOR_HITS);
        this.lull = Math.clamp(lull, 0, TrawlBalance.RIB_LULL_TICKS);
    }

    /** @return a bit for each rib swallowed, which stays down until it is retched up */
    public int eaten()
    {
        return eaten;
    }

    /** Swallows a broken rib, so it doesn't grow back. */
    public void eat(int rib)
    {
        if (rib >= 0 && rib < RIBS && (ribs & 1 << rib) == 0)
            eaten |= 1 << rib;
    }

    /** @return whether any swallowed rib came back, standing whole at once */
    public boolean retch()
    {
        if (eaten == 0)
            return false;
        ribs |= eaten;
        eaten = 0;
        return true;
    }

    /** @return a bit for each rib still standing */
    public int ribs()
    {
        return ribs;
    }

    public int anchorHits()
    {
        return anchorHits;
    }

    /** @return ticks since the last hit while a rib is down, 0 with all of them standing */
    public int lull()
    {
        return lull;
    }

    public boolean isShielded()
    {
        return ribs != 0;
    }

    /** @return the turn of a rib's foot, in radians from east toward south */
    public static double angleOf(int rib)
    {
        return rib * 2 * Math.PI / RIBS;
    }

    /**
     * @param dx where the blow came from, east of the anchor
     * @param dz where the blow came from, south of the anchor
     * @return the standing rib nearest the side the blow came from, -1 with all of them down
     */
    public int ribFor(double dx, double dz)
    {
        if (ribs == 0)
            return -1;
        double angle = Math.atan2(dz, dx);
        int best = -1;
        double bestGap = Double.MAX_VALUE;
        for (int rib = 0; rib < RIBS; rib++)
        {
            if ((ribs & 1 << rib) == 0)
                continue;
            double gap = Math.abs(Math.IEEEremainder(angle - angleOf(rib), 2 * Math.PI));
            if (gap < bestGap)
            {
                bestGap = gap;
                best = rib;
            }
        }
        return best;
    }

    public Outcome hit(double dx, double dz)
    {
        lull = 0;
        int rib = ribFor(dx, dz);
        if (rib >= 0)
        {
            ribs &= ~(1 << rib);
            return ribs == 0 ? Outcome.RIBS_DOWN : Outcome.ABSORBED;
        }
        anchorHits = Math.max(0, anchorHits - 1);
        return anchorHits == 0 ? Outcome.ANCHOR_BROKEN : Outcome.ANCHOR_HIT;
    }

    /** @return whether the broken ribs stood whole again on this tick, those swallowed staying down */
    public boolean tick()
    {
        int growing = ALL_RIBS & ~eaten;
        if ((ribs & growing) == growing)
            return false;
        if (++lull < TrawlBalance.RIB_LULL_TICKS)
            return false;
        ribs = growing;
        lull = 0;
        return true;
    }

    /** @return how far broken ribs have grown back, from 0 just after a hit to 1 as they stand whole */
    public static float regrowth(int lull)
    {
        return Math.clamp(lull / (float) TrawlBalance.RIB_LULL_TICKS, 0, 1);
    }
}
