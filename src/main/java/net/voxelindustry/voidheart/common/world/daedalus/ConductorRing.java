package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The Conductor's charge and the ring of current it sends along the floor. It drinks one charge from each arc that strikes it, up to {@link #MAX_CHARGE},
 * and spends one on each plant of its staff: after a tell of {@link #TELL_TICKS}, a ring runs out from its feet at {@link #SPEED} blocks a tick to
 * {@link #REACH}. Whatever stands on its floor as the ring passes under it is struck once; jumping, or standing on a stair or anything else raised, lets
 * the ring pass. Pure, so it is unit tested.
 */
public final class ConductorRing
{
    public static final int MAX_CHARGE = 3;
    /** How long it plants its staff before the ring leaves it, in ticks. */
    public static final int TELL_TICKS = 20;
    /** How far the ring runs each tick, in blocks: ten a second. */
    public static final double SPEED = 0.5;
    public static final double REACH = 12;
    /** How long the ring runs. */
    public static final int RUN_TICKS = (int) Math.ceil(REACH / SPEED);
    /** How high off the ring's floor feet may stand and still be struck: a carpet or a pressure plate, not a slab or a stair. */
    public static final double FLOOR_SLACK = 0.2;
    /** How much the ring hurts before armour. */
    public static final float DAMAGE = 12;
    public static final int SLOW_TICKS = 60;
    public static final int SLOW_AMPLIFIER = 1;

    private ConductorRing()
    {
    }

    /** How far the ring has run, the given number of ticks after it left the staff, counting from 1. */
    public static double radius(int ticks)
    {
        return Math.clamp(ticks * SPEED, 0, REACH);
    }

    /**
     * Whether the ring reaches a body this tick: its edge nearest the staff lies between where the ring was last tick and where it is now.
     *
     * @param ticks     ticks since the ring left the staff, from 1
     * @param distance  how far the body's middle stands from the staff, across the floor
     * @param halfWidth half the body's width
     */
    public static boolean reaches(int ticks, double distance, double halfWidth)
    {
        return reaches(ticks, distance, distance, halfWidth);
    }

    /**
     * Whether the ring reaches a body this tick, one that may have moved since the last: its edge nearest the staff lay beyond the ring last tick and
     * lies within it now, so one stepping in across the ring is caught as surely as one standing.
     *
     * @param previousDistance how far the body's middle stood from the staff last tick
     */
    public static boolean reaches(int ticks, double distance, double previousDistance, double halfWidth)
    {
        double edge = Math.max(0, distance - halfWidth);
        double previousEdge = Math.max(0, previousDistance - halfWidth);
        return ticks >= 1 && ticks <= RUN_TICKS && edge <= radius(ticks) && (ticks == 1 || previousEdge > radius(ticks - 1));
    }

    /** Whether a body stands on the ring's floor, rather than in the air over it or on something raised. */
    public static boolean onFloor(boolean onGround, double feetY, double floorY)
    {
        return onGround && feetY >= floorY - FLOOR_SLACK && feetY <= floorY + FLOOR_SLACK;
    }

    /** Its charge after drinking an arc. */
    public static int drink(int charge)
    {
        return Math.min(MAX_CHARGE, charge + 1);
    }
}
