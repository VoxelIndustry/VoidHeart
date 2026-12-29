package net.voxelindustry.voidheart.common.invasion.overgrowth;

/**
 * How the Verdure of an overgrowth turns once its wound is shut: a front runs out from the flower, and what it has passed goes gold, copper and brown, then
 * falls and lies as litter a while. Worked out from when it began alone, so that ground nobody had loaded comes out the same. Pure.
 */
public final class AutumnRules
{
    /** How a patch has turned. {@link #GONE} is none at all. */
    public static final int GREEN = 0, GOLD = 1, COPPER = 2, BROWN = 3, LITTER = 4, GONE = 5;

    /** How far the front runs in a tick, in blocks. */
    static final float PACE = 0.1F;
    /** How long each colour lasts and litter lies, and by how much one patch is behind another, in ticks. */
    static final int   TURNS = 40, LIES = 100, UNEVEN = 24;

    /** How far round where it stood Teeming never wakes again, in blocks. */
    static final int   SCAR = 48;

    private AutumnRules()
    {
    }

    /** How far out the front is. */
    static float front(long elapsed)
    {
        return elapsed * PACE;
    }

    /** For how long the front has been past a place so far out, in ticks, below 0 for one it hasn't come to. */
    static long since(long elapsed, float distance)
    {
        return elapsed - arrives(distance);
    }

    /** How long after it began the front comes to a place so far out, in ticks. */
    static long arrives(float distance)
    {
        return (long) Math.ceil(distance / PACE);
    }

    /** @param odd what sets a patch apart from the next, from 0 to 1 */
    static int turn(long since, float odd)
    {
        long turned = since - (long) (odd * UNEVEN);
        if (turned < 0)
            return GREEN;
        return turned < TURNS * 3 ? GOLD + (int) (turned / TURNS) : turned < TURNS * 3 + LIES ? LITTER : GONE;
    }

    /** How long all of it takes over Verdure lying so far out. */
    static long takes(float spread)
    {
        return arrives(spread) + UNEVEN + TURNS * 3 + LIES;
    }
}
