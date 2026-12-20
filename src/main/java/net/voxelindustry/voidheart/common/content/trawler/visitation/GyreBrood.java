package net.voxelindustry.voidheart.common.content.trawler.visitation;

/**
 * The brood's head multiplies its followers: every few seconds it threads a blessing onto a follower it sees, which buds a small maw once the thread
 * has held, or with none in sight it lays one from its halo. It keeps a brood of so many alive at once, more in deeper bubbles, and they wither when
 * it falls. Close in, it flares at whoever stands under it. Pure, so it is unit tested.
 */
public final class GyreBrood
{
    /** Ticks before its first blessing, and between one and the next. */
    public static final int FIRST_TICKS    = 60;
    public static final int INTERVAL_TICKS = 160;
    /** Ticks a thread must hold before the blessed buds, and how soon it looks again when its brood is full. */
    public static final int THREAD_TICKS   = 30;
    public static final int RETRY_TICKS    = 40;
    /** How far it sees a follower to bless, and how far the thread stretches before it snaps. */
    public static final double REACH       = 16;
    public static final double SNAP_REACH  = 20;

    public static final int BROOD           = 4;
    public static final int BROOD_PER_DEPTH = 1;

    /** How far past its own body its flare reaches, how long it gathers and how long it rests after. */
    public static final double FLARE_REACH  = 2.5;
    public static final int FLARE_WINDUP    = 12;
    public static final int FLARE_COOLDOWN  = 60;
    /** How hard the flare throws whoever it catches, out and up. */
    public static final double FLARE_PUSH   = 1.1;
    public static final double FLARE_LIFT   = 0.45;

    /** What it does when a blessing falls due. */
    public enum Act
    {
        /** Threads a blessing onto the follower it sees. */
        BLESS,
        /** Lays a maw from its halo, with no follower in sight. */
        LAY,
        /** Waits, its brood as large as it keeps. */
        WAIT
    }

    private GyreBrood()
    {
    }

    /** @return how many of its brood it keeps alive at once in a bubble that deep */
    public static int brood(int depth)
    {
        return BROOD + BROOD_PER_DEPTH * Math.max(0, depth - 1);
    }

    /**
     * @param alive          how many of its brood still live
     * @param followerInSight whether a follower stands in sight and reach
     */
    public static Act act(int alive, int depth, boolean followerInSight)
    {
        if (alive >= brood(depth))
            return Act.WAIT;
        return followerInSight ? Act.BLESS : Act.LAY;
    }

    /** @return ticks until it looks to bless again after doing so */
    public static int cooldownAfter(Act act)
    {
        return act == Act.WAIT ? RETRY_TICKS : INTERVAL_TICKS;
    }
}
