package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The Tallyman's count by its broken runes: how often it marks someone, how fast a mark's five strokes run out, how long its tally stones go dark once
 * used, where a marked player stands to strike their count off, and where the blow at a count's end lands. Stones are given as x and z of their stands'
 * middles. Pure, for tests.
 */
public final class TallymanPattern
{
    /** A mark's count: four strokes and the one across them. */
    public static final int    STROKES          = 5;
    /** Ticks each stroke of a count lasts, at each step its pattern grows. */
    private static final int[] STROKE_TICKS     = { 30, 24, 18 };
    /** Strokes a count loses when its keeper marks someone already marked. */
    public static final int    HASTE            = 2;
    /** Ticks between two of its marking moves, whole and at its last rune but one. */
    public static final int    MARK_GAP         = 240;
    public static final int    MARK_GAP_LEAST   = 100;
    /** Ticks after waking before its first mark. */
    public static final int    FIRST_MARK       = 60;
    /** How long a marked player stands at a lit stone to strike their count off, and how near its stand they must be, flat. */
    public static final int    STRIKE_TICKS     = 20;
    public static final double STONE_REACH      = 1.8;
    /** How much of the striking a count loses each tick its player stands away from a stone. */
    public static final int    STRIKE_FADES     = 2;
    /** How long a stone stays dark once a count is struck off at it, at each step its pattern grows. */
    private static final int[] STONE_REST       = { 300, 400, 500 };
    /** The blow at a count's end: a beat of warning over where they stood, then the fall, then the stroke lies there a while. */
    public static final int    BLOW_BEAT        = 16;
    public static final int    BLOW_FALL        = 3;
    public static final int    BLOW_LIES        = 14;
    /** Whom the blow reaches: within so far of where it falls, flat, from so far under its foot to so far over it. */
    public static final double BLOW_REACH       = 1.6;
    public static final double BLOW_BELOW       = 1.5;
    public static final double BLOW_ABOVE       = 2.5;
    public static final float  BLOW_DAMAGE      = 14;
    public static final double BLOW_THROW       = 0.8;

    private TallymanPattern()
    {
    }

    /** How far through its runes it is, 0 whole to 1 at its last rune but one. */
    private static double spent(int broken)
    {
        return Math.clamp(broken / (double) (PilgrimRunes.RUNES - 1), 0, 1);
    }

    /** Ticks each stroke of a count lasts with so many runes broken. */
    public static int strokeTicks(int broken)
    {
        return STROKE_TICKS[PilgrimRunes.step(broken)];
    }

    /** How long a whole count lasts with so many runes broken, from the mark to the blow. */
    public static int countTicks(int broken)
    {
        return STROKES * strokeTicks(broken);
    }

    /** Ticks between two of its marking moves with so many runes broken. */
    public static int markGap(int broken)
    {
        return (int) Math.round(MARK_GAP - (MARK_GAP - MARK_GAP_LEAST) * spent(broken));
    }

    /** The strokes a count has left once its keeper marks its player again: fewer, but never none, so the blow still comes on a stroke's warning. */
    public static int hasten(int strokes)
    {
        return Math.max(1, strokes - HASTE);
    }

    /** How long a stone stays dark once used with so many runes broken. */
    public static int stoneRest(int broken)
    {
        return STONE_REST[PilgrimRunes.step(broken)];
    }

    /** Whether a place lies near enough a stone's stand to strike a count off there, flat. */
    public static boolean atStone(double x, double z, double[] stand)
    {
        return Math.hypot(x - stand[0], z - stand[1]) <= STONE_REACH;
    }

    /** The lit stone a place stands at, the nearest among several, or -1 at none. */
    public static int stoneAt(double x, double z, double[][] stands, boolean[] lit)
    {
        int found = -1;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < stands.length; i++)
        {
            if (!lit[i] || !atStone(x, z, stands[i]))
                continue;
            double distance = Math.hypot(x - stands[i][0], z - stands[i][1]);
            if (distance < nearest)
            {
                nearest = distance;
                found = i;
            }
        }
        return found;
    }

    /** Whether a blow falling with its foot at x, y, z reaches someone standing at px, py, pz. */
    public static boolean hits(double x, double y, double z, double px, double py, double pz)
    {
        return Math.hypot(px - x, pz - z) <= BLOW_REACH && py >= y - BLOW_BELOW && py <= y + BLOW_ABOVE;
    }

    /** How far a blow has come down, 0 raised to 1 lying, at so many ticks since its count ran out. */
    public static double fallen(double ticks)
    {
        if (ticks <= BLOW_BEAT)
            return 0;
        double t = Math.min(1, (ticks - BLOW_BEAT) / BLOW_FALL);
        return t * t;
    }
}
