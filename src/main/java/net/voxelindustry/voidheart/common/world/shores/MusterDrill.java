package net.voxelindustry.voidheart.common.world.shores;

/**
 * A muster's drill on its yard, on a drum clock of its own: every couple of minutes the drums call its two companies to it, and each one of them, Standard
 * and Novice too, paces forward from its post, halts with a stamp, turns about, paces back onto its post, halts again, turns about once more and presents
 * arms, then orders them with a last stamp. Nobody leaves its post by more than {@link #PACES} blocks, and the ranks, {@link ShoresArmy}'s three apart,
 * never step into one another. Each dominion's drill falls at its own time, from the game time and a review shift alone.
 */
public final class MusterDrill
{
    /** How often a muster drills, and how far apart in that the dominions' drills fall. */
    public static final int EVERY   = 2 * 60 * 20;
    static final int        STAGGER = 557;

    /** How far forward of its post each one paces. */
    public static final int PACES = 2;

    // The drill's beats, in ticks from the drums' first call
    static final int        FALL_IN     = 40;
    public static final int HALT        = 80;
    static final int        ABOUT       = 100;
    public static final int BACK        = 130;
    static final int        HALT_BACK   = 170;
    static final int        ABOUT_AGAIN = 190;
    public static final int PRESENT     = 220;
    static final int        ORDER       = 290;
    static final int        LAST_STAMP  = 300;
    public static final int LENGTH      = 320;

    /** How long a stamp's foot is up and down, how often the drums roll while the companies fall in, and how often they beat the time after. */
    static final int STAMP = 8;
    static final int ROLL  = 5;
    static final int TIME  = 20;
    /** The drums' double beat closing the drill, after the last stamp. */
    static final int CLOSE = 6;

    /** Standing at its post, facing its post's way, arms ordered. */
    public static final Step AT_EASE = new Step(0, false, false, false);

    private MusterDrill()
    {
    }

    /** Where in its drill a dominion's muster is at a time, in ticks from the drums' first call, or -1 between drills. */
    public static int age(long time, int dominion, long shift)
    {
        long cycle = Math.floorMod(time + shift + (long) dominion * STAGGER, EVERY);
        return cycle < LENGTH ? (int) cycle : -1;
    }

    /** The shift that has a dominion's muster begin its drill at a time. */
    public static long startingAt(long time, int dominion)
    {
        return Math.floorMod(-(time + (long) dominion * STAGGER), EVERY);
    }

    /** What each one drilling does at an age of the drill. */
    public static Step at(int age)
    {
        if (age < 0 || age >= LENGTH)
            return AT_EASE;
        int forward = age >= FALL_IN && age < BACK ? PACES : 0;
        boolean about = age >= ABOUT && age < ABOUT_AGAIN;
        boolean present = age >= PRESENT && age < ORDER;
        boolean stamp = stampsAt(age, HALT) || stampsAt(age, HALT_BACK) || stampsAt(age, LAST_STAMP);
        return new Step(forward, about, present, stamp);
    }

    private static boolean stampsAt(int age, int at)
    {
        return age >= at && age < at + STAMP;
    }

    /** Whether the drums beat at an age: rolling as the companies fall in, then beating the time, then a double beat to close. */
    public static boolean beat(int age)
    {
        if (age < 0 || age >= LENGTH)
            return false;
        if (age < FALL_IN)
            return age % ROLL == 0;
        if (age < LAST_STAMP)
            return (age - FALL_IN) % TIME == 0;
        return age == LAST_STAMP || age == LAST_STAMP + CLOSE;
    }

    /** Whether the companies' feet come down together at an age, as each stamp's raised foot comes down. */
    public static boolean stamped(int age)
    {
        return age == HALT + STAMP || age == HALT_BACK + STAMP || age == LAST_STAMP + STAMP;
    }

    /** Whether the companies' arms come up to present at an age. */
    public static boolean presented(int age)
    {
        return age == PRESENT;
    }

    /**
     * What one drilling does: how far forward of its post it stands, along its post's facing; whether it has turned about; whether it presents arms; and
     * whether it stamps.
     */
    public record Step(int forward, boolean about, boolean present, boolean stamp)
    {
    }
}
