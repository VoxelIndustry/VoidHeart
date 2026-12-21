package net.voxelindustry.voidheart.common.content.trawler.visitation;

/**
 * The veiled one's head undoes the anchor's work: standing within reach of it and in sight, threads from its sleeves turn the charge back faster than
 * a player standing by winds it on, but never past where the charge stood when the visitation came, so at worst it holds the ritual there. A blow
 * cuts its threads a while, and every third one it veils itself and steps away round the anchor. Meanwhile it lays glyphs under the players near,
 * which burst after a moment. Pure, so it is unit tested.
 */
public final class VotaryUnwinding
{
    /** How far from the anchor it unwinds, and the ring round the anchor it keeps to. */
    public static final double REACH    = 14;
    public static final double KEEP_MIN = 7;
    public static final double KEEP_MAX = 11;
    /** Charge it takes back each tick its threads hold, against the one a player standing by winds on. */
    public static final int UNWIND_PER_TICK = 2;
    /** Ticks a blow leaves its threads cut. */
    public static final int CUT_TICKS = 100;
    /** Every so many blows it veils itself and steps away. */
    public static final int VEIL_BLOWS = 3;

    /** Ticks between its castings of glyphs, how long one smoulders before it bursts, and how far it reaches. */
    public static final int GLYPH_INTERVAL = 100;
    public static final int GLYPH_FUSE     = 25;
    public static final double GLYPH_RADIUS = 1.5;
    public static final double GLYPH_REACH  = 12;
    /** The most glyphs it lays in one casting, one under each of the nearest players. */
    public static final int GLYPHS_AT_ONCE = 3;

    private VotaryUnwinding()
    {
    }

    /** @return the charge it never turns an anchor in a bubble that deep back past: where it stood when the visitation came */
    public static int floor(int depth)
    {
        return Visitation.arrivesAt(Visitation.wave(depth));
    }

    /** @return the charge after its threads have held that many ticks on it */
    public static int unwound(int charge, int ticks, int floor)
    {
        if (charge <= floor)
            return charge;
        return Math.max(floor, charge - ticks * UNWIND_PER_TICK);
    }

    /** @return whether the blow that brings its count to that many veils it */
    public static boolean veils(int blows)
    {
        return blows > 0 && blows % VEIL_BLOWS == 0;
    }
}
