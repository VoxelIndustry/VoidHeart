package net.voxelindustry.voidheart.common.content.palatine.seneschal;

/**
 * The rules of the court the High Seneschal calls, each one of the lines cut on the halls' steles. A fourth, that nothing flies, is never called and always kept.
 * Pure and unit tested.
 */
public enum CourtRule
{
    /** A light goes out, to be knelt to, and comes back, not to be. */
    KNEEL(11, LightWave.COURT.ticks() + 6),
    /** One walks while the drum beats, and stands while it doesn't. */
    MEASURE(1, 286),
    /** Nobody strikes while its hand is raised. */
    KNOCK(10, 190);

    /** The measure: how long it beats and how long it is silent, by turns, beating first. */
    private static final int[] MEASURES = { 60, 40, 46, 44, 56, 40 };
    /** How long after the drum starts or stops one may still be at the other. */
    public static final int LATE = 14;
    /** How long its hand is up before nobody may strike. */
    public static final int RAISED = 26;
    public static final int BEAT = 10;

    private final int line;
    public final int  ticks;

    CourtRule(int line, int ticks)
    {
        this.line = line;
        this.ticks = ticks;
    }

    /** The stele line that says it. */
    public String key()
    {
        return "voidheart.stele.line." + line;
    }

    /** Whether the drum beats at a tick of the measure. */
    public static boolean beats(int tick)
    {
        return beat(tick) % 2 == 0;
    }

    /** Which stretch of the measure a tick falls in, beating ones even. */
    static int beat(int tick)
    {
        int left = tick;
        for (int n = 0; n < MEASURES.length; n++)
        {
            if (left < MEASURES[n])
                return n;
            left -= MEASURES[n];
        }
        return MEASURES.length - 1;
    }

    /** How long the stretch a tick falls in has gone on. */
    static int into(int tick)
    {
        int left = tick;
        for (int n = 0; n < MEASURES.length - 1 && left >= MEASURES[n]; n++)
            left -= MEASURES[n];
        return left;
    }

    /** Whether a drum is struck at that very tick. */
    public static boolean drums(int tick)
    {
        return beats(tick) && into(tick) % BEAT == 0;
    }

    static int measure()
    {
        int sum = 0;
        for (int stretch : MEASURES)
            sum += stretch;
        return sum;
    }
}
