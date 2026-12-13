package net.voxelindustry.voidheart.common.invasion;

/**
 * The tentacle's descent from a breach's sky tear, timed from when it began: it lowers toward the spire over minutes, slowing as it nears, searches a
 * while over the crown, plunges in and docks, and once docked a slow swallow runs up it on a beat. Every client and the server read it from the same
 * start, so all see the same moment. Pure, so it is unit tested.
 */
public final class TentacleDescent
{
    public static final int LOWER_TICKS  = 5 * 60 * 20;
    public static final int SEARCH_TICKS = 20 * 20;
    public static final int DOCK_TICKS   = 3 * 20;
    public static final int TOTAL_TICKS  = LOWER_TICKS + SEARCH_TICKS + DOCK_TICKS;
    // How far over the crown it hangs while it searches, as a share of the whole way down
    public static final float SEARCH_SHORT = 0.04F;
    // A swallow's beat once docked, and how long one takes to run up it
    public static final int   SWALLOW_TICKS = 4 * 20;
    public static final int   SWALLOW_RISE  = 3 * 20;
    // During the harvest, swallow after swallow runs up it
    public static final int   HARVEST_SWALLOW_TICKS = 30;
    public static final int   HARVEST_SWALLOW_RISE  = 40;

    public enum Phase
    {
        NONE,
        LOWERING,
        SEARCHING,
        DOCKING,
        DOCKED
    }

    /**
     * Where the descent stands at a time.
     *
     * @param phase   its part
     * @param reached how far down the tip has come, as a share of the whole way from the tear to the crown
     * @param within  how far into its part, from 0 to 1, or for the docked the ticks since it docked
     */
    public record Moment(Phase phase, float reached, float within)
    {
    }

    private TentacleDescent()
    {
    }

    /**
     * @param elapsed ticks since the descent began, negative for none begun
     */
    public static Moment at(double elapsed)
    {
        if (!(elapsed >= 0))
            return new Moment(Phase.NONE, 0, 0);
        if (elapsed < LOWER_TICKS)
        {
            float t = (float) (elapsed / LOWER_TICKS);
            // Fast out of the tear, slowing as it nears the crown
            float eased = 1 - (1 - t) * (1 - t) * (1 - t);
            return new Moment(Phase.LOWERING, eased * (1 - SEARCH_SHORT), t);
        }
        elapsed -= LOWER_TICKS;
        if (elapsed < SEARCH_TICKS)
            return new Moment(Phase.SEARCHING, 1 - SEARCH_SHORT, (float) (elapsed / SEARCH_TICKS));
        elapsed -= SEARCH_TICKS;
        if (elapsed < DOCK_TICKS)
        {
            float t = (float) (elapsed / DOCK_TICKS);
            // A plunge: slow to start, slamming home
            return new Moment(Phase.DOCKING, 1 - SEARCH_SHORT + SEARCH_SHORT * t * t, t);
        }
        return new Moment(Phase.DOCKED, 1, (float) (elapsed - DOCK_TICKS));
    }

    /**
     * Whether a descent begun so long ago has docked.
     */
    public static boolean docked(double elapsed)
    {
        return elapsed >= TOTAL_TICKS;
    }

    /**
     * How far up the tentacle a swallow has run, from 0 at its foot to 1 at the tear, at so many ticks docked, or a negative number between swallows.
     */
    public static float swallow(double docked)
    {
        if (!(docked >= 0))
            return -1;
        double into = docked % SWALLOW_TICKS;
        return into < SWALLOW_RISE ? (float) (into / SWALLOW_RISE) : -1;
    }

    /**
     * During the harvest, how far up each of the swallows following one another has run, from its foot to the tear: the newest first.
     */
    public static float[] harvestSwallows(double docked)
    {
        if (!(docked >= 0))
            return new float[0];
        int count = (int) Math.ceil(HARVEST_SWALLOW_RISE / (double) HARVEST_SWALLOW_TICKS);
        var swallows = new float[count];
        double into = docked % HARVEST_SWALLOW_TICKS;
        for (int i = 0; i < count; i++)
        {
            double age = into + i * HARVEST_SWALLOW_TICKS;
            swallows[i] = age < HARVEST_SWALLOW_RISE && age <= docked ? (float) (age / HARVEST_SWALLOW_RISE) : -1;
        }
        return swallows;
    }
}
