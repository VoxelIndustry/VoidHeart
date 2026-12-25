package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The halls' breath: waves of light sent out from the Seat, which run across the halls away from it, one after another, so the lines of light swell as a
 * wave reaches them and ebb after it has passed, as if the palace breathed. Every place is reached once a {@link #PERIOD}, the wave front a straight line
 * across the halls square to the Seat's bearing; how far behind the last front a place lies is its phase, from 0 as a front reaches it to 1 as the next
 * does. The clients draw it, both on the land (see {@code palatine_breath.fsh}) and on the horizon, from the same numbers, and sound it as a front
 * reaches the listener.
 */
public final class PalatineBreath
{
    /** Blocks a second a wave runs. */
    public static final double SPEED = 160;
    /** Seconds from one wave to the next at any place. */
    public static final double PERIOD = 36;
    public static final double WAVELENGTH = SPEED * PERIOD;
    /** Shares of the period over which the light swells as a wave comes, and ebbs after it has passed. */
    public static final double SWELL = 0.012;
    public static final double EBB = 0.14;
    /** At the crest, how much brighter the lines are, and how much of a pale light they take on. */
    public static final float LIFT = 0.6F;
    public static final float FLARE = 0.2F;
    /** Seconds before a wave reaches the listener that its sound starts, so it swells with the light. */
    public static final double SOUND_LEAD = 1.2;

    private PalatineBreath()
    {
    }

    /** The way the waves run on x and z, away from the Seat. */
    public static double[] travel(long key)
    {
        double bearing = PalatineSeat.bearing(key);
        return new double[] { -Math.sin(bearing), Math.cos(bearing) };
    }

    /** How far along the way the waves run a place lies. */
    public static double along(long key, double x, double z)
    {
        var travel = travel(key);
        return x * travel[0] + z * travel[1];
    }

    /** How far behind the last front a place lies, as a share of the period. */
    public static double phase(double along, double seconds)
    {
        double turns = (seconds * SPEED - along) / WAVELENGTH;
        return turns - Math.floor(turns);
    }

    /** How strongly the light swells at a phase, from 0 to 1 at the front. */
    public static double glow(double phase)
    {
        if (phase >= 1 - SWELL)
            return smooth((phase - (1 - SWELL)) / SWELL);
        return 1 - smooth(phase / EBB);
    }

    /** Whether the light swells anywhere within a share of the wavelength either side of a phase. */
    public static boolean glowsWithin(double phase, double share)
    {
        if (share >= 0.5)
            return true;
        // The light swells from 1 - SWELL round through 0 to EBB
        double fromSwell = phase - (1 - SWELL);
        fromSwell -= Math.floor(fromSwell);
        return fromSwell <= SWELL + EBB + share || fromSwell >= 1 - share;
    }

    /** Whether a front reaches a place after one time and no later than another, in seconds. */
    public static boolean reaches(double along, double from, double to)
    {
        return Math.floor((to * SPEED - along) / WAVELENGTH) > Math.floor((from * SPEED - along) / WAVELENGTH);
    }

    /** Seconds of the halls' clock at a game time. */
    public static double seconds(long gameTime, float partialTick)
    {
        return (gameTime + (double) partialTick) / 20;
    }

    private static double smooth(double t)
    {
        double clamped = Math.clamp(t, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
