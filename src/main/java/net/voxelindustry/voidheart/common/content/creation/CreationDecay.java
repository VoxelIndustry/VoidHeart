package net.voxelindustry.voidheart.common.content.creation;

/**
 * How the strands of creation a trawler winds off a world come undone. Pure, on game ticks: a strand or a thread is stamped with the tick it goes inert
 * the first time it is seen, and whatever finds it past that tick turns it inert. A powered, fed Stasis Field pushes the stamps of what it holds on, so
 * time passes there at a quarter of its pace.
 */
public final class CreationDecay
{
    /** How long a Strand of Creation holds, in ticks: an hour. */
    public static final long STRAND_TICKS = 60 * 60 * 20L;
    /** How long a Creation Thread holds, in ticks: eight hours. */
    public static final long THREAD_TICKS = 8 * 60 * 60 * 20L;
    /** How much slower time passes in a working Stasis Field. */
    public static final int  STASIS_SLOWING = 4;
    /** Stamps are rounded down to the minute, so strands found within the same minute stack. */
    public static final long STAMP_STEP = 60 * 20L;

    private CreationDecay()
    {
    }

    /** The tick a strand first seen now goes inert, rounded down to {@link #STAMP_STEP} so near ones stack. */
    public static long stamp(long now, long lifespan)
    {
        return Math.floorDiv(now + lifespan, STAMP_STEP) * STAMP_STEP;
    }

    public static boolean spent(long decaysAt, long now)
    {
        return now >= decaysAt;
    }

    /**
     * Where a stamp moves to once it spent this many ticks in a working field: on by all but a {@link #STASIS_SLOWING}th of them, so the strand lost only
     * that share of its time. Kept whole by carrying the remainder as the caller's leftover ticks.
     */
    public static long held(long decaysAt, long ticks)
    {
        return decaysAt + ticks - ticks / STASIS_SLOWING;
    }

    /** What a tooltip says of a strand: how far it has come undone, by the share of its time left. */
    public enum Stage
    {
        WHOLE,
        FRAYING,
        UNRAVELLING,
        SPENT;

        public String key()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static Stage stage(long decaysAt, long now, long lifespan)
    {
        long left = decaysAt - now;
        if (left <= 0)
            return Stage.SPENT;
        if (left > lifespan / 2)
            return Stage.WHOLE;
        if (left > lifespan / 6)
            return Stage.FRAYING;
        return Stage.UNRAVELLING;
    }
}
