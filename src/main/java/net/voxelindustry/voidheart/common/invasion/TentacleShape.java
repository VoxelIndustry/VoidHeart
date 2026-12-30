package net.voxelindustry.voidheart.common.invasion;

/**
 * The tentacle a calling breach lowers, seeded from the breach so every client and the server hold the same one: how wide it is anywhere along it,
 * swelling and thinning gently as it tapers from its root in the sky tear to its tip, and how the cords of muscle it is made of wind round one another.
 * And how it sways: in two slow waves out of step, more toward the tip while it hangs free, only in its middle once its tip is docked, and probing round
 * in circles while it searches. How it lies once the spire that held it has fallen is {@link TentacleSlump}'s. Pure, so it is unit tested.
 * <p>
 * Along it, s runs from 0 at its root to 1 at its tip. What belongs to its flesh, its swells and its cords' winding, goes by how far up from its tip it
 * is, in blocks, so that it comes down with it as it lowers.
 */
public final class TentacleShape
{
    public static final float ROOT_WIDTH  = 14;
    public static final float TIP_WIDTH   = 4;
    // Where it leaves the tear it flares: this much wider at the root, the flare fading over this share of its length
    public static final float FLARE      = 1.5F;
    private static final float FLARE_SPAN = 0.1F;
    // Above the tear it reaches on up the gullet as its throat: this far, in blocks, narrowing toward the depths to this share of the flare's width
    public static final float THROAT        = 48;
    public static final float THROAT_NARROW = 0.35F;
    // How much its width swells and thins, as a share of it, and how far apart its swells are, in blocks
    public static final float SWELL       = 0.13F;
    private static final float SWELL_EVERY = 9;
    // The cords it is made of: how many, how thick each is as a share of the whole's half width, how much one strays from that and over what length,
    // how many blocks they take to wind once round, and how far they stray from an even winding, in radians
    public static final int    CORDS       = 5;
    public static final float  CORD_HALF   = 0.46F;
    public static final float  CORD_STRAY  = 0.14F;
    private static final float CORD_EVERY  = 13;
    private static final float WINDS_IN    = 80;
    private static final float WIND_STRAY  = 0.45F;
    private static final float WIND_EVERY  = 21;
    // Swaying: how far at most, hanging free and docked, the two waves' rates in radians a tick and how many fit down its length, and the search's
    // circles, how wide and how fast
    public static final float SWAY_FREE    = 6;
    public static final float SWAY_DOCKED  = 2.5F;
    private static final float WAVE_A_RATE = 0.011F;
    private static final float WAVE_B_RATE = 0.0072F;
    private static final float WAVE_A_FIT  = 1.3F;
    private static final float WAVE_B_FIT  = 0.7F;
    public static final float SEARCH_RADIUS = 3;
    private static final float SEARCH_RATE  = 0.09F;

    private TentacleShape()
    {
    }

    /**
     * How wide it is across, in blocks.
     *
     * @param up     how far up from its tip, in blocks, past {@code length} for its throat over the tear
     * @param length how much of it hangs out of the tear now
     * @param whole  how much does once it is docked
     */
    public static float width(double up, double length, double whole, long seed)
    {
        double hung = Math.min(up, length);
        double width = TIP_WIDTH + (ROOT_WIDTH - TIP_WIDTH) * Math.clamp(hung / whole, 0, 1);
        width *= 1 + FLARE * Math.exp(-(length - hung) / whole / FLARE_SPAN);
        if (up > length)
            width *= 1 + (THROAT_NARROW - 1) * Math.min(1, (up - length) / THROAT);
        return (float) (width * (1 + SWELL * stray(up / SWELL_EVERY, seed, 0)));
    }

    /**
     * How thick one of its cords is there, as a share of the whole's half width.
     */
    public static float cordHalf(int cord, double up, long seed)
    {
        return CORD_HALF * (1 + CORD_STRAY * stray(up / CORD_EVERY, seed, 1 + cord));
    }

    /**
     * How far round it one of its cords lies there, in radians.
     */
    public static double cordAngle(int cord, double up, long seed)
    {
        return Math.PI * 2 * (cord / (double) CORDS + up / WINDS_IN) + WIND_STRAY * stray(up / WIND_EVERY, seed, 1 + CORDS);
    }

    /**
     * A smooth wander between -1 and 1, one of several a seed gives.
     */
    static float stray(double at, long seed, int which)
    {
        long cell = (long) Math.floor(at);
        double into = at - cell;
        into = into * into * (3 - 2 * into);
        return (float) (knot(cell, seed, which) * (1 - into) + knot(cell + 1, seed, which) * into);
    }

    private static double knot(long cell, long seed, int which)
    {
        long hash = seed * 0x9E3779B97F4A7C15L + cell * 0xC2B2AE3D27D4EB4FL + which * 0x165667B19E3779F9L;
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        return (hash >>> 11) / (double) (1L << 53) * 2 - 1;
    }

    /**
     * How far a point along it sways off its line, {x, z} in blocks.
     *
     * @param s        along it, 0 at the root, 1 at the tip
     * @param time     ticks, for the waves
     * @param seed     its breach's, so each sways on its own beat
     * @param docked   whether its tip is held in the spire
     * @param search   how far into its search over the crown, 0 to 1, or a negative number when it isn't searching
     */
    public static float[] sway(float s, double time, long seed, boolean docked, float search)
    {
        double phase = (seed & 0xFFFF) / 65536D * Math.PI * 2;
        float reach = docked ? SWAY_DOCKED * (float) Math.sin(Math.PI * s) : SWAY_FREE * (float) Math.pow(s, 1.5);
        double a = Math.sin(time * WAVE_A_RATE + s * WAVE_A_FIT * Math.PI * 2 + phase);
        double b = Math.cos(time * WAVE_B_RATE + s * WAVE_B_FIT * Math.PI * 2 + phase * 1.7);
        // The two waves together never reach past the sway's reach: 0.7 and 0.3 of each, at most root 1.16 together
        double fit = 1 / Math.sqrt(2 * (0.7 * 0.7 + 0.3 * 0.3));
        float x = (float) (reach * (a * 0.7 + b * 0.3) * fit);
        float z = (float) (reach * (b * 0.7 - a * 0.3) * fit);
        if (search >= 0 && search <= 1 && !docked)
        {
            // The tip feels round over the crown, widest midway through its search, the rest of it following less
            float probe = SEARCH_RADIUS * (float) Math.sin(Math.PI * search) * s * s * s;
            double angle = time * SEARCH_RATE + phase;
            x += (float) (Math.cos(angle) * probe);
            z += (float) (Math.sin(angle) * probe);
        }
        return new float[] { x, z };
    }
}
