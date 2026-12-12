package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The rings the Thurifer's Censer sends out as its carrier lands: a jump's ring reaches a few blocks, and the further they fell the further it reaches
 * and the harder it strikes, up to a bound. A step down a stair or a slab sends none, and a ring needs a moment's rest after the last. Its band runs out
 * quicker than the Thurifer's and is as deep and as low, so a foe in the air passes over it.
 */
public final class CenserRings
{
    /** How far its carrier must fall for a ring, the height of a jump in place, and how high they rose for the fall to count from. */
    public static final double MIN_FALL     = 1.0;
    public static final double JUMP         = 1.25;
    /** How far a jump's ring reaches, how much further for each block fallen past a jump, and the furthest. */
    public static final double FIRST_REACH  = 3;
    public static final double REACH_PER    = 1;
    public static final double FARTHEST     = 8;
    /** How hard a jump's ring strikes, how much harder for each block fallen past a jump, and the hardest. */
    public static final float  FIRST_DAMAGE = 4;
    public static final float  DAMAGE_PER   = 0.75F;
    public static final float  HARDEST      = 9;
    /** How fast it runs out, in blocks a tick, and how much harder than a blow it throws foes back. */
    public static final double SPEED        = 0.5;
    public static final float  PUSH         = 0.5F;
    /** How long a ring needs after the last, in ticks. */
    public static final int    REST         = 20;

    private CenserRings()
    {
    }

    /** Whether a landing after falling so far, so long after the last ring, sends one. */
    public static boolean rings(double fell, long sinceLast)
    {
        return fell >= MIN_FALL && sinceLast >= REST;
    }

    /** How far a ring reaches after a fall. */
    public static double reach(double fell)
    {
        return Math.clamp(FIRST_REACH + REACH_PER * Math.max(0, fell - JUMP), FIRST_REACH, FARTHEST);
    }

    /** How hard a ring strikes after a fall. */
    public static float damage(double fell)
    {
        return Math.clamp(FIRST_DAMAGE + DAMAGE_PER * (float) Math.max(0, fell - JUMP), FIRST_DAMAGE, HARDEST);
    }

    /** How far a ring has run out, so many ticks after it rose. */
    public static double radius(double age)
    {
        return age * SPEED;
    }

    /** Whether a ring's band passes over a place so far flat from where it rose during the tick that ends at that age. */
    public static boolean sweeps(int age, double distance)
    {
        double half = ThuriferPattern.BAND / 2;
        return distance + half >= radius(age - 1) && distance - half <= radius(age);
    }
}
