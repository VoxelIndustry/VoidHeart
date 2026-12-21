package net.voxelindustry.voidheart.common.content.trawler.visitation;

/**
 * What the glutton becomes as it gorges on an anchor's ribs: each rib it swallows heals it, swells it and hardens its bite, up to the four an anchor
 * has. Pure, so it is unit tested.
 */
public final class GluttonGorge
{
    /** The most ribs it can hold, an anchor's four. */
    public static final int MOST      = 4;
    /** The share of its full health each rib swallowed gives back. */
    public static final float HEAL    = 0.2F;
    /** How much larger, and how much harder its bite, each rib swallowed makes it, as shares of what it was made with. */
    public static final double SWELL  = 0.1;
    public static final double BITE   = 0.15;
    /** How long it stands chewing a rib down, open to blows, in ticks. */
    public static final int CHEW_TICKS = 40;

    private GluttonGorge()
    {
    }

    /** @return the ribs it holds after swallowing one more */
    public static int swallow(int gorged)
    {
        return Math.min(MOST, gorged + 1);
    }

    /** @return the share its size grows by, holding that many ribs */
    public static double swell(int gorged)
    {
        return SWELL * Math.clamp(gorged, 0, MOST);
    }

    /** @return the share its bite grows by, holding that many ribs */
    public static double bite(int gorged)
    {
        return BITE * Math.clamp(gorged, 0, MOST);
    }
}
