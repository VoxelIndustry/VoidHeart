package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * A bay of rolling stacks' cycle, worked out from where its lead lies and the game time alone, so every reload agrees on it: it rests, then dust
 * sifts from its carriages and a ratchet clicks for about a second, then the carriages between the open aisle and the next roll across a block at a
 * time. Which aisle opens next hangs on the cycle and the one open now. What is caught as an aisle closes is crushed and pushed out at its end.
 * Pure, so it is unit tested.
 */
public final class StackCycle
{
    public enum Phase implements StringRepresentable
    {
        REST,
        WARN,
        ROLL;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int REST_MIN = 160;
    public static final int REST_MAX = 300;
    public static final int WARN_TICKS = 24;
    /** How long each block of a roll takes: a piston's move, then a pause on the ratchet. */
    public static final int STEP_TICKS = 6;
    public static final int ROLL_TICKS = DaedalusStacks.AISLE * STEP_TICKS;
    /** How many carriages one roll moves at most, so the next aisle opens near the last. */
    public static final int MAX_ROLL = 2;
    /** How much being crushed hurts before armour. */
    public static final float CRUSH_DAMAGE = 8;

    private static final long SALT = 0x57AC_C1C1L;

    private final long seed;
    private final int rest;
    private final int period;
    private final int offset;

    public StackCycle(long seed)
    {
        this.seed = seed;
        long mixed = DaedalusHash.mix(seed);
        rest = REST_MIN + DaedalusHash.pick(mixed, REST_MAX - REST_MIN + 1);
        period = rest + WARN_TICKS + ROLL_TICKS;
        offset = DaedalusHash.pick(DaedalusHash.mix(mixed), period);
    }

    /** The seed of the bay led from the floor block here. */
    public static long seed(int x, int y, int z)
    {
        return DaedalusHash.mix(SALT, x, ((long) y << 32) ^ (z & 0xFFFF_FFFFL), SALT);
    }

    public int period()
    {
        return period;
    }

    int cycleTime(long gameTime)
    {
        return (int) Math.floorMod(gameTime + offset, (long) period);
    }

    /** Which cycle this time falls in, counted from the start of time, for each to pick its own next aisle. */
    public long cycle(long gameTime)
    {
        return Math.floorDiv(gameTime + offset, (long) period);
    }

    public Phase phase(long gameTime)
    {
        int t = cycleTime(gameTime);
        if (t < rest)
            return Phase.REST;
        return t < rest + WARN_TICKS ? Phase.WARN : Phase.ROLL;
    }

    /** How far through the warning it is, from 0 to 1, which the ratchet's clicks climb with. */
    public float warning(long gameTime)
    {
        int t = cycleTime(gameTime) - rest;
        return t < 0 ? 0 : Math.min(1, t / (float) WARN_TICKS);
    }

    /** How many blocks of the roll should have started by this time: none before it rolls, all of them once it is done. */
    public int stepsDue(long gameTime)
    {
        int t = cycleTime(gameTime) - rest - WARN_TICKS;
        if (t < 0)
            return 0;
        return Math.min(DaedalusStacks.AISLE, t / STEP_TICKS + 1);
    }

    int startOf(Phase phase)
    {
        return switch (phase)
        {
            case REST -> 0;
            case WARN -> rest;
            case ROLL -> rest + WARN_TICKS;
        };
    }

    /** How far to move the clock on for the phase to start at this time: for review, which won't wait out a cycle. */
    public long shiftTo(long gameTime, Phase phase)
    {
        return Math.floorMod(startOf(phase) - cycleTime(gameTime), (long) period);
    }

    /**
     * The aisle a cycle opens, from the one open before it: another within {@link #MAX_ROLL} carriages, never the one at either edge.
     *
     * @param carriages how many carriages the bay holds, at least three
     */
    public int next(long cycle, int from, int carriages)
    {
        int low = Math.max(1, from - MAX_ROLL);
        int high = Math.min(carriages - 1, from + MAX_ROLL);
        int choices = high - low;
        if (choices <= 0)
            return from;
        int pick = low + DaedalusHash.pick(DaedalusHash.mix(seed, cycle, from, SALT), choices);
        return pick >= from ? pick + 1 : pick;
    }
}
