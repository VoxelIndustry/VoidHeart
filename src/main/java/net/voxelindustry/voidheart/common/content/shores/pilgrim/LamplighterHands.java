package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The hands that reach up out of the Lamplighter's dark: how long a fighter may stand on unlit floor before they come, how often more come while they
 * stay, how many at once as its runes break, where they rise round whoever lingers, and whom one closes on. Pure, for tests.
 */
public final class LamplighterHands
{
    /** How long someone may stand in the dark before the first hands come, and how often more come while they stay, whole and at its last runes. */
    public static final int    GRACE       = 60;
    public static final int    AGAIN       = 50;
    public static final int    AGAIN_LEAST = 30;
    /** A hand's life: the dark stirring before its fingers break through, rising until it closes, holding, then sinking away, in ticks. */
    public static final int    STIR        = 6;
    public static final int    CLOSES      = 16;
    public static final int    HOLD        = 8;
    public static final int    SINK        = 12;
    public static final int    LIFE        = CLOSES + HOLD + SINK;
    /** How far from its base, flat, it closes on someone, and from how far under its base to how far over their feet may stand. */
    public static final double REACH       = 1.0;
    public static final double REACH_BELOW = 0.5;
    public static final double REACH_ABOVE = 1.6;
    /** The blow it deals as it closes, and how long it slows whoever it caught. */
    public static final float  DAMAGE      = 38;
    public static final int    SLOWED      = 40;
    /** The farthest ahead of someone moving the first hand of a wave rises, and how far round them the others. */
    public static final double LEAD_MOST   = 2.5;
    public static final double RING        = 1.6;
    /** Where hands rise round the Lamplighter itself at whoever keeps to its side: how far out each ring of them, and how many in it. */
    public static final double[] CLUTCH_RADII = { 1.4, 3 };
    public static final int[]    CLUTCH_HANDS = { 5, 9 };

    private LamplighterHands()
    {
    }

    /** How many hands come at once with so many runes broken: one, and one more at each step its pattern grows. */
    public static int count(int broken)
    {
        return 1 + PilgrimRunes.step(broken);
    }

    /** Ticks between two waves of hands at someone staying in the dark, with so many runes broken. */
    public static int again(int broken)
    {
        double spent = Math.clamp(broken / (double) (PilgrimRunes.RUNES - 1), 0, 1);
        return (int) Math.round(AGAIN - (AGAIN - AGAIN_LEAST) * spent);
    }

    /** Whether a wave comes at someone who has stood in the dark so many ticks: once their grace is out, then again every so often. */
    public static boolean comes(int inDark, int broken)
    {
        return inDark >= GRACE && (inDark - GRACE) % again(broken) == 0;
    }

    /**
     * Where a wave's hands rise round someone at x, z moving dx, dz a tick, as x and z: the first where they will be as it closes, no farther ahead than
     * {@link #LEAD_MOST}, and the others round them, evenly spread from a turn in radians.
     */
    public static double[][] wave(double x, double z, double dx, double dz, int count, double turn)
    {
        double[][] hands = new double[count][];
        double leadX = dx * CLOSES, leadZ = dz * CLOSES;
        double lead = Math.hypot(leadX, leadZ);
        if (lead > LEAD_MOST)
        {
            leadX *= LEAD_MOST / lead;
            leadZ *= LEAD_MOST / lead;
        }
        hands[0] = new double[] { x + leadX, z + leadZ };
        for (int i = 1; i < count; i++)
        {
            double angle = turn + Math.TAU * (i - 1) / (count - 1);
            hands[i] = new double[] { x + Math.cos(angle) * RING, z + Math.sin(angle) * RING };
        }
        return hands;
    }

    /** Whether a hand risen at its base closes on someone whose feet stand at x, y, z. */
    public static boolean grasps(double handX, double handY, double handZ, double x, double y, double z)
    {
        return Math.hypot(x - handX, z - handZ) <= REACH && y >= handY - REACH_BELOW && y <= handY + REACH_ABOVE;
    }
}
