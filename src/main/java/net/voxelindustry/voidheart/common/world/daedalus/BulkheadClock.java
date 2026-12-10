package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * When a bulkhead stands open and when shut, worked out from its seed and the game time alone, so every column of a doorway, every player and every
 * reload agrees on it. A cycle starts as the plate drops a row at a time, holds shut, rises a row at a time more slowly, stands open, and ends with a
 * warning before it drops again. Pure, so it is unit tested.
 */
public final class BulkheadClock
{
    public static final int OPEN_MIN = 600;
    public static final int OPEN_MAX = 1200;
    public static final int SHUT_MIN = 400;
    public static final int SHUT_MAX = 800;
    public static final int WARNING_TICKS = 40;
    public static final int LOWER_TICKS = 6;
    public static final int RAISE_TICKS = 12;

    public enum Phase
    {
        OPEN,
        WARNING,
        CLOSING,
        SHUT,
        OPENING
    }

    private final int shut;
    private final int period;
    private final int offset;
    private final int rows;

    /**
     * @param rows how many rows of plate fill the doorway
     */
    public BulkheadClock(long seed, int rows)
    {
        this.rows = rows;
        long mixed = DaedalusHash.mix(seed);
        shut = SHUT_MIN + DaedalusHash.pick(mixed, SHUT_MAX - SHUT_MIN + 1);
        mixed = DaedalusHash.mix(mixed);
        int open = OPEN_MIN + DaedalusHash.pick(mixed, OPEN_MAX - OPEN_MIN + 1);
        period = shut + open;
        offset = DaedalusHash.pick(DaedalusHash.mix(mixed), period);
    }

    public int rows()
    {
        return rows;
    }

    /** How far into its cycle the bulkhead is at this time. */
    int cycleTime(long gameTime)
    {
        return (int) Math.floorMod(gameTime + offset, (long) period);
    }

    public Phase phase(long gameTime)
    {
        int t = cycleTime(gameTime);
        if (t < rows * LOWER_TICKS)
            return Phase.CLOSING;
        if (t < shut)
            return Phase.SHUT;
        if (t < shut + rows * RAISE_TICKS)
            return Phase.OPENING;
        if (t < period - WARNING_TICKS)
            return Phase.OPEN;
        return Phase.WARNING;
    }

    /** How many rows of plate hang in the doorway at this time, counted from the top. */
    public int rowsDown(long gameTime)
    {
        int t = cycleTime(gameTime);
        if (t < rows * LOWER_TICKS)
            return Math.min(rows, t / LOWER_TICKS + 1);
        if (t < shut)
            return rows;
        if (t < shut + rows * RAISE_TICKS)
            return rows - 1 - (t - shut) / RAISE_TICKS;
        return 0;
    }

    /** How far into a cycle the phase starts. */
    int startOf(Phase phase)
    {
        return switch (phase)
        {
            case CLOSING -> 0;
            case SHUT -> rows * LOWER_TICKS;
            case OPENING -> shut;
            case OPEN -> shut + rows * RAISE_TICKS;
            case WARNING -> period - WARNING_TICKS;
        };
    }

    /** How far to move the clock on for the phase to start at this time: for review, which won't wait out a cycle. */
    public long shiftTo(long gameTime, Phase phase)
    {
        return Math.floorMod(startOf(phase) - cycleTime(gameTime), (long) period);
    }

    /** The game time at which the plate it holds now, or next, starts to rise. */
    public long nextOpening(long gameTime)
    {
        int t = cycleTime(gameTime);
        return t < shut ? gameTime + shut - t : gameTime + period - t + shut;
    }

    /**
     * Until when a plate burst open at this time stays open: until the end of the opening it is in or comes to next, when it would stand open anyway.
     * Ending as it starts to rise would drop again the rows it hadn't raised yet, and ending later would keep it from the next closure.
     */
    public long burstEnd(long gameTime)
    {
        int t = cycleTime(gameTime);
        int opened = shut + rows * RAISE_TICKS;
        return t < opened ? gameTime + opened - t : gameTime + period - t + opened;
    }
}
