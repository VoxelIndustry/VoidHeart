package net.voxelindustry.voidheart.common.world.shores;

/**
 * The tide of nothing, one clock for the whole coast read from the game time. It lies out past the strand's edge for most of its cycle, then rises over a
 * minute across the tide zone, holds there three minutes and falls back over another. A swell is heard a minute before it rises. Pure, so the server and
 * every client work out the same line from the same time.
 */
public final class ShoresTide
{
    public static final int MINUTE = 60 * 20;

    public static final int LOW   = 15 * MINUTE;
    public static final int RISE  = MINUTE;
    public static final int HIGH  = 3 * MINUTE;
    public static final int FALL  = MINUTE;
    public static final int CYCLE = LOW + RISE + HIGH + FALL;

    /** How long before it rises the swell is heard. */
    public static final int SWELL_LEAD = MINUTE;

    /** How far inland the tide comes at its height: the whole tide zone. */
    public static final int REACH = ShoresTerrain.TIDE;

    /** The height of the tide's surface, a block and a half over the sand, so those standing keep their eyes over it and the wrecks' floors lie under it. */
    public static final double SURFACE = ShoresTerrain.STRAND_TOP + 2.5;
    /** The lowest a wreck's floor is sunk, which the tide still fills. */
    public static final double FLOOR   = ShoresTerrain.STRAND_TOP - 8;
    /** How far seaward of the strand's edge the shoreline may wander, all of it still the tide's. */
    public static final int    SHORE_SLACK = 8;

    public enum Phase
    {
        LOW,
        RISING,
        HIGH,
        FALLING
    }

    private ShoresTide()
    {
    }

    /** Where in its cycle the tide stands, from 0 at the start of low tide. */
    public static long inCycle(long time)
    {
        return Math.floorMod(time, CYCLE);
    }

    public static Phase phase(long time)
    {
        long at = inCycle(time);
        if (at < LOW)
            return Phase.LOW;
        if (at < LOW + RISE)
            return Phase.RISING;
        if (at < LOW + RISE + HIGH)
            return Phase.HIGH;
        return Phase.FALLING;
    }

    /** How much of the tide zone the tide covers, 0 at low tide to 1 at its height, easing in and out of each turn. */
    public static float reach(double time)
    {
        double at = time - Math.floor(time / CYCLE) * CYCLE;
        if (at < LOW)
            return 0;
        if (at < LOW + RISE)
            return smooth((at - LOW) / RISE);
        if (at < LOW + RISE + HIGH)
            return 1;
        return 1 - smooth((at - LOW - RISE - HIGH) / FALL);
    }

    /** How far inland the tide's edge has come, in blocks from the strand's edge. */
    public static float line(double time)
    {
        return reach(time) * REACH;
    }

    /** Whether a place this far inland lies under the tide. */
    public static boolean covers(double time, double inland)
    {
        return inland < line(time);
    }

    /** Whether a place lies in the tide's water, under its surface and between the strand's edge and its line, never while the tide is out. */
    public static boolean inTide(double time, double y, double z)
    {
        double inland = -z;
        double line = line(time);
        return line > 0 && y < SURFACE && y > FLOOR && inland > -SHORE_SLACK && inland < line;
    }

    public static boolean coversBlockTop(double time, int y, int z)
    {
        return inTide(time, y + 1, z + 0.5);
    }

    /** Whether the swell that heralds the tide is sounding, in the minute before it rises. */
    public static boolean swelling(long time)
    {
        long at = inCycle(time);
        return at >= LOW - SWELL_LEAD && at < LOW;
    }

    /** How far into its cycle a phase begins. */
    public static int start(Phase phase)
    {
        return switch (phase)
        {
            case LOW -> 0;
            case RISING -> LOW;
            case HIGH -> LOW + RISE;
            case FALLING -> LOW + RISE + HIGH;
        };
    }

    /** The shift to add to a time so the tide stands at the start of a phase at that time. */
    public static long shiftTo(long time, Phase phase)
    {
        return Math.floorMod(start(phase) - inCycle(time), (long) CYCLE);
    }

    private static float smooth(double t)
    {
        double clamped = Math.clamp(t, 0, 1);
        return (float) (clamped * clamped * (3 - 2 * clamped));
    }
}
