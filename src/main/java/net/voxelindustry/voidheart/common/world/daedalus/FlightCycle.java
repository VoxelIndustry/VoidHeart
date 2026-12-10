package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * A swinging flight's cycle, worked out from where its turntable lies and the game time alone, so every reload agrees on it: it rests, then it
 * shudders, its chains rattling and its turntable grinding, then it swings a quarter turn onto its other way, falling away from under whoever stands
 * on it. Pure, so it is unit tested.
 */
public final class FlightCycle
{
    public enum Phase implements StringRepresentable
    {
        REST,
        WARN,
        SWING;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int REST_MIN = 240;
    public static final int REST_MAX = 400;
    public static final int WARN_TICKS = 40;
    /** How long the flight takes to swing, drawn by the clients, before it is set down on its other way. */
    public static final int SWING_TICKS = 40;

    private static final long SALT = 0xF1_16C7L;

    private final int rest;
    private final int period;
    private final int offset;

    public FlightCycle(long seed)
    {
        long mixed = DaedalusHash.mix(seed);
        rest = REST_MIN + DaedalusHash.pick(mixed, REST_MAX - REST_MIN + 1);
        period = rest + WARN_TICKS + SWING_TICKS;
        offset = DaedalusHash.pick(DaedalusHash.mix(mixed), period);
    }

    /** The seed of the flight turning on the turntable here. */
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

    /** Which cycle this time falls in, counted from the start of time, so each swings once. */
    public long cycle(long gameTime)
    {
        return Math.floorDiv(gameTime + offset, (long) period);
    }

    public Phase phase(long gameTime)
    {
        int t = cycleTime(gameTime);
        if (t < rest)
            return Phase.REST;
        return t < rest + WARN_TICKS ? Phase.WARN : Phase.SWING;
    }

    /** How far through the warning it is, from 0 to 1, which the rattle climbs with. */
    public float warning(long gameTime)
    {
        int t = cycleTime(gameTime) - rest;
        return t < 0 ? 0 : Math.min(1, t / (float) WARN_TICKS);
    }

    int startOf(Phase phase)
    {
        return switch (phase)
        {
            case REST -> 0;
            case WARN -> rest;
            case SWING -> rest + WARN_TICKS;
        };
    }

    /** How far to move the clock on for the phase to start at this time: for review, which won't wait out a cycle. */
    public long shiftTo(long gameTime, Phase phase)
    {
        return Math.floorMod(startOf(phase) - cycleTime(gameTime), (long) period);
    }

    /**
     * How far through a swing begun in that cycle it is at this time, from 0 to 1: the clients draw it by the same clock the server sets it down by, so
     * one that comes upon a swing under way draws it where it has got to.
     */
    public float swingProgress(long gameTime, float partialTicks, long swingCycle)
    {
        long cycle = cycle(gameTime);
        if (cycle != swingCycle)
            return cycle > swingCycle ? 1 : 0;
        return Math.clamp((cycleTime(gameTime) - startOf(Phase.SWING) + partialTicks) / SWING_TICKS, 0, 1);
    }

    /** How far round a swing has come, from 0 to 1, eased so the flight starts and stops slowly as a heavy thing does. */
    public static float swung(float progress)
    {
        float t = Math.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
