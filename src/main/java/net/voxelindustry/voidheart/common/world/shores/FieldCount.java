package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymanPattern;

/**
 * The count the Tallyman's stelae fields ({@link TallyField}) keep on whoever lingers among them: a while there and the hall's count of five strokes hangs
 * over their head, running down a stroke at a time; stepping out of the field lets it fade, and run out, its dominion's muster is told where they stood.
 * Pure.
 */
public final class FieldCount
{
    /** How long someone stands among the stelae before they are counted, and how much of that they lose each tick off the field. */
    public static final int LINGER_TICKS = 100;
    public static final int LINGER_FADES = 2;
    /** How long each of the count's strokes lasts, so the whole count runs out in 15 s. */
    public static final int STROKE_TICKS = 60;
    /** How long its player may stand off the field before their count fades. */
    public static final int FADE_TICKS   = 20;
    /** How far over or under the field's ground someone may stand and still be among its stelae. */
    public static final double ABOVE     = 2.5;
    public static final double BELOW     = 1.5;

    private FieldCount()
    {
    }

    /** How long someone has lingered among the stelae after another tick, on the field or off it. */
    public static int lingered(int linger, boolean among)
    {
        return among ? linger + 1 : Math.max(0, linger - LINGER_FADES);
    }

    /** Whether someone has lingered long enough to be counted. */
    public static boolean counted(int linger)
    {
        return linger >= LINGER_TICKS;
    }

    /** How long a count takes to run out once it hangs over someone. */
    public static int runsOut()
    {
        return TallymanPattern.STROKES * STROKE_TICKS;
    }

    /** Whether someone standing at a height is on a field's ground rather than over or under it, by the field's feet, the top of its ground. */
    public static boolean onGround(double y, int feet)
    {
        return y >= feet + 1 - BELOW && y <= feet + 1 + ABOVE;
    }
}
