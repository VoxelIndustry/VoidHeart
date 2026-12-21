package net.voxelindustry.voidheart.common.world.shores;

/**
 * The tide in a Ferryman's barque's hold: as the coast's tide comes in it seeps up through the hold's floor to a shallow sheet, and as it goes out it
 * sinks back, every barque together on the coast's one clock ({@link ShoresTide#reach}). It draws whoever stands in it toward the stern, as the
 * Ferryman's current draws toward it, but never hurts. Pure.
 */
public final class BarqueTide
{
    /** How deep it stands over the hold's floor at high water: just short of a stair's lower tread, which stands out of it as a step. */
    public static final double DEPTH = 0.45;
    /** How hard it draws whoever stands in it toward the stern each tick, gentler than the coast's own tide. */
    public static final double PULL  = 0.022;
    /** How far it must have come up before it is drawn or draws anything. */
    public static final double LEAST = 0.02;

    private BarqueTide()
    {
    }

    /** How deep it stands over the hold's floor at a time of the coast's tide. */
    public static double depth(double tideTime)
    {
        return ShoresTide.reach(tideTime) * DEPTH;
    }

    /** The height of its surface in a hold whose floor's top lies at a height, or NaN while it is out. */
    public static double surface(double floor, double tideTime)
    {
        double depth = depth(tideTime);
        return depth < LEAST ? Double.NaN : floor + depth;
    }

    /** Whether something whose feet stand at a height in a hold's column stands in its tide. */
    public static boolean standsIn(double floor, double tideTime, double feet)
    {
        double surface = surface(floor, tideTime);
        return !Double.isNaN(surface) && feet >= floor - 0.1 && feet < surface;
    }
}
