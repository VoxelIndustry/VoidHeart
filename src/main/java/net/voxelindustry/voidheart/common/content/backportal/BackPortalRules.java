package net.voxelindustry.voidheart.common.content.backportal;

/**
 * The rules of the Emergency Back Portal, kept apart from the game so they can be tested. A death spends one portal its player carried and hands it back
 * bound to where they fell; the rest come back as they were, and so do portals already bound to an earlier death.
 */
public final class BackPortalRules
{
    /** How long a bound portal takes to open once used, five seconds. */
    public static final int OPENING_TICKS = 100;
    /** How far from the death spot the last safe ground may lie and still be stepped back onto instead. */
    public static final double SAFE_REACH = 24;
    public static final int STACK_SIZE = 16;

    /** What a totem of undying gives, weaker: Regeneration I for 15 s against its II for 45 s, Absorption I for 5 s against its II, Fire Resistance 15 s against its 40 s. */
    public static final int REGENERATION_TICKS = 300;
    public static final int ABSORPTION_TICKS = 100;
    public static final int FIRE_RESISTANCE_TICKS = 300;

    private BackPortalRules()
    {
    }

    /**
     * What a death gives back of the unbound portals its player carried.
     *
     * @param unbound how many waited to be bound to a death
     * @param kept    how many come back unbound, for the next death
     * @param binds   whether one comes back bound to this death
     */
    public record Kept(int unbound, int kept, boolean binds)
    {
        public static Kept after(int unbound)
        {
            if (unbound <= 0)
                return new Kept(0, 0, false);
            return new Kept(unbound, unbound - 1, true);
        }
    }

    /** Whether the last safe ground lies near enough the death spot to step back onto it rather than the spot itself. */
    public static boolean nearEnough(double dx, double dy, double dz)
    {
        return dx * dx + dy * dy + dz * dz <= SAFE_REACH * SAFE_REACH;
    }

    /** As above, but a fall into the void dies far below the edge it left, so only how far across it fell counts. */
    public static boolean nearEnough(double dx, double dy, double dz, boolean belowWorld)
    {
        return nearEnough(dx, belowWorld ? 0 : dy, dz);
    }

    /** How far through its opening a portal used {@code elapsed} ticks ago is, from 0 to 1. */
    public static float opening(int elapsed)
    {
        return Math.clamp(elapsed / (float) OPENING_TICKS, 0, 1);
    }
}
