package net.voxelindustry.voidheart.common.content.palatine.mask;

/** Where the Gisant's Mask has its wearer's reflection stand, across a foe from them, and when and at whom it strikes. Pure and unit tested. */
public final class MirrorStance
{
    /** Every how many blows by hand it strikes too, how much of the blow lands, how far past a foe's side it reaches and how wide to either side, in degrees. */
    public static final int    EVERY = 3;
    public static final float  SHARE = 0.7F;
    public static final double REACH = 3.2;
    public static final double ARC   = 75;
    /** How near a foe's side and how far off its middle it stands. */
    public static final double NEAREST = 0.8, FARTHEST = 4;
    /** How long it stays without a blow, how far its wearer may go from it, and how long it takes to rise and to sink, in ticks. */
    public static final int    STAYS  = 100;
    public static final double STRAYS = 14;
    public static final int    RISES  = 6;

    private MirrorStance()
    {
    }

    public static boolean strikes(int blows)
    {
        return blows > 0 && blows % EVERY == 0;
    }

    /** Whether a blow is let pass: on another foe in the very tick a blow was counted, as a sweep's are, so that one swing counts once. */
    public static boolean passes(boolean sameFoe, long sinceCounted)
    {
        return !sameFoe && sinceCounted == 0;
    }

    /** How far from the foe's middle it stands, its wearer standing so far from it. */
    public static double off(double wearer, double foeRadius)
    {
        return Math.clamp(wearer, foeRadius + NEAREST, Math.max(FARTHEST, foeRadius + NEAREST));
    }

    /** Whether something so far east and south of it is before it, as it faces another way so far east and south. */
    public static boolean before(double east, double south, double radius, double faceEast, double faceSouth)
    {
        double away = Math.hypot(east, south), face = Math.hypot(faceEast, faceSouth);
        if (away > REACH + radius)
            return false;
        if (away <= radius || face < 1.0E-6)
            return true;
        return (east * faceEast + south * faceSouth) / (away * face) >= Math.cos(Math.toRadians(ARC));
    }
}
