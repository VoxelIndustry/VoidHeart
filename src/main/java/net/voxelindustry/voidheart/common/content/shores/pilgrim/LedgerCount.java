package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The count the Tallyman's Ledger keeps of its carrier's blows: each blow on the foe it counts, landed before the count lapses, adds a stroke, and the
 * fifth strikes again. A blow on another foe, or after the count lapsed, starts it over at one, and so does the blow after the fifth. Blows landing in
 * the same tick as a counted one on another foe, as a sweep's do, are let pass so a sweep doesn't throw the count off its foe.
 */
public final class LedgerCount
{
    /** Which blow strikes again. */
    public static final int EVERY       = 5;
    /** How long the count waits for the next blow before it lapses. */
    public static final int LAPSE       = 100;
    /** How long after the fifth blow its second lands, once the foe can be struck again. */
    public static final int AGAIN_AFTER = 6;
    /** How long a closed count stays over its foe once it struck again. */
    public static final int CLOSES      = 14;

    private LedgerCount()
    {
    }

    /** The count after a blow, from the count before it on the foe it counts, whether this blow lands on that foe, and how long since its last. */
    public static int next(int count, boolean sameFoe, long sinceLast)
    {
        return sameFoe && sinceLast <= LAPSE && count > 0 && count < EVERY ? count + 1 : 1;
    }

    public static boolean strikesAgain(int count)
    {
        return count == EVERY;
    }

    /** Whether a blow is let pass: on another foe than the count's, in the very tick a blow was counted. */
    public static boolean passes(boolean sameFoe, long sinceCounted)
    {
        return !sameFoe && sinceCounted == 0;
    }
}
