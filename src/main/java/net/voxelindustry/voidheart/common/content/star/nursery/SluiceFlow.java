package net.voxelindustry.voidheart.common.content.star.nursery;

import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;

/**
 * How much runs through a sluice, as the few widths its thread is shown at. Relays bring essence in gulps, so it is counted over a stretch of time: more
 * shows at once, and less only once two stretches in a row brought less, so an uneven stream doesn't waver. Pure, so it is unit tested.
 */
public final class SluiceFlow
{
    /** The most each width but the widest carries in a tick. A plentiful source feeds one sluice at the widest, two at the next and four at the one under. */
    private static final int[] CARRIES = { 4, 9, 18 };
    /** The widest it is shown, the narrowest being 1. */
    public static final  int   WIDEST  = CARRIES.length + 1;

    /** Whole routes of the relays, or a steady stream would seem uneven. */
    static final int STRETCH = RelayNetwork.ROUTE_INTERVAL_TICKS * 2;

    private boolean counts;
    private long    since;
    private int     passed;
    private int     last;
    private int     before;

    public void stop()
    {
        counts = false;
    }

    public void pass(int amount, long time)
    {
        if (!counts)
        {
            counts = true;
            since = time;
            passed = before = 0;
            // As much is taken to come with every route, until that is seen
            last = amount * (STRETCH / RelayNetwork.ROUTE_INTERVAL_TICKS);
        }
        turn(time);
        passed += amount;
    }

    /** How wide it runs, 1 to {@link #WIDEST}, or 0 while nothing does. */
    public int width(long time)
    {
        if (!counts)
            return 0;
        turn(time);
        int most = Math.max(passed, Math.max(last, before));
        int width = 1;
        while (width < WIDEST && most > CARRIES[width - 1] * STRETCH)
            width++;
        return width;
    }

    private void turn(long time)
    {
        long stretches = (time - since) / STRETCH;
        if (stretches <= 0)
            return;
        before = stretches == 1 ? last : stretches == 2 ? passed : 0;
        last = stretches == 1 ? passed : 0;
        passed = 0;
        since += stretches * STRETCH;
    }
}
