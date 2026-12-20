package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;

/**
 * How the dark's head shows the anchor's defenders to their seats. It offers a seat to the defender standing nearest the anchor within its reach and in
 * its sight: a ring of dark closes at their feet, and stepping out of it, or a blow on the head, refuses it. Taken, the seat holds them in the dark a
 * while, longer deeper, where they can neither move, act nor be reached, until it ends or a blow on the head frees everyone it seated. Pure, so it is unit
 * tested.
 */
public final class UsherSeating
{
    /** How far off it offers a seat. */
    public static final double REACH      = 12;
    /** How long the ring closes before the seat is taken. */
    public static final int    WINDUP     = 30;
    /** How far from where the ring closes its defender must step to refuse it, across the floor. */
    public static final double ESCAPE     = 1.8;
    /** The ring's radius as it is offered, closing to {@link #RING_SEATED} as the seat is taken. */
    public static final double RING_OPEN  = 1.6;
    public static final double RING_SEATED = 0.7;
    /** Ticks before its first offer once it has taken shape. */
    public static final int    FIRST      = 60;
    /** Ticks between offers after a seat taken, and after one refused. */
    public static final int    INTERVAL   = 240;
    public static final int    RETRY      = 100;
    /** Ticks a seat holds at the shallowest depth, more for each depth below it, never past {@link #SEAT_MAX}. */
    public static final int    SEAT       = 80;
    public static final int    SEAT_PER_DEPTH = 20;
    public static final int    SEAT_MAX   = 160;
    /** How close a defender comes before its rod strikes them, and how often. */
    public static final double ROD_REACH  = 2.8;
    public static final int    ROD_COOLDOWN = 30;
    /** How far it keeps from the defender it means to seat. */
    public static final double KEEP_MIN   = 4;
    public static final double KEEP_MAX   = 8;

    private UsherSeating()
    {
    }

    /** @return the ticks a seat holds in a bubble that deep */
    public static int seatTicks(int depth)
    {
        int deeper = Math.clamp(depth, DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY) - DungeonAddress.MIN_DIFFICULTY;
        return Math.min(SEAT_MAX, SEAT + SEAT_PER_DEPTH * deeper);
    }

    /** @return whether a defender that far across the floor from where the ring closes has stepped out of it */
    public static boolean escaped(double dx, double dz)
    {
        return dx * dx + dz * dz > ESCAPE * ESCAPE;
    }

    /** @return the ring's radius that many ticks into its closing */
    public static double ring(float age)
    {
        float closed = Math.clamp(age / WINDUP, 0, 1);
        return RING_OPEN + (RING_SEATED - RING_OPEN) * closed;
    }

    /** @return the ticks it waits before its next offer, after one taken or one refused */
    public static int cooldownAfter(boolean seated)
    {
        return seated ? INTERVAL : RETRY;
    }

    /** @return whether a seat taken at that game time for that long still holds at another */
    public static boolean holds(long from, int ticks, long now)
    {
        return now >= from && now < from + ticks;
    }
}
