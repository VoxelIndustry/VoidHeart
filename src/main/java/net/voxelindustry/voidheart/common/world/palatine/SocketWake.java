package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The halls' empty sockets know a shard of what sat in them. Round whoever carries one, every socket in reach kindles deep in its hollow, the nearest
 * first in a ripple running out from them when they first bear it, then any that come into reach as they walk, the nearest the brightest; carried away,
 * they dim slowly back to empty.
 */
public final class SocketWake
{
    /** Blocks from the bearer's eyes within which a socket kindles. */
    public static final double REACH = 32;
    /** Blocks a second the first kindling runs out from the bearer. */
    public static final double RIPPLE = 12;
    /** Seconds a socket takes to kindle wholly, and to go dark again. */
    public static final double RISE = 1.2;
    public static final double FALL = 4;
    /** How bright a socket at the edge of reach kindles, and within how many blocks one kindles wholly. */
    public static final double FARTHEST = 0.3;
    public static final double NEAR = 4;
    /** How bright a socket is once it has kindled, when it chimes. */
    public static final double KINDLED = 0.25;
    /** How much a kindled socket's light wavers, and over how many seconds. */
    public static final double SHIMMER = 0.12;
    public static final double SHIMMER_PERIOD = 3.2;

    private SocketWake()
    {
    }

    /** Whether the first kindling has run out this far, so many seconds after the shard was first borne. */
    public static boolean reached(double bearingSeconds, double distance)
    {
        return distance <= REACH && bearingSeconds >= distance / RIPPLE;
    }

    /** How bright a socket kindles this far from the bearer, the nearest wholly, none past reach. */
    public static double brightness(double distance)
    {
        return brightness(distance, REACH, NEAR, FARTHEST);
    }

    static double brightness(double distance, double reach, double near, double farthest)
    {
        if (distance > reach)
            return 0;
        double t = Math.clamp((reach - distance) / (reach - near), 0, 1);
        return farthest + (1 - farthest) * t * t * (3 - 2 * t);
    }

    /** A socket's light a moment later, kindling toward what it should hold or going dark. */
    public static double step(double light, double toward, double seconds)
    {
        if (toward > light)
            return Math.min(toward, light + seconds / RISE);
        return Math.max(toward, light - seconds / FALL);
    }

    /** Whether a socket's light crossed into kindled over a step. */
    public static boolean kindled(double before, double after)
    {
        return before < KINDLED && after >= KINDLED;
    }

    /** How much of its light a socket shows at a moment, wavering on a beat of its own. */
    public static double shimmer(double seconds, long seed)
    {
        double offset = (seed & 0xFFFF) / 65536.0;
        double beat = Math.sin((seconds / SHIMMER_PERIOD + offset) * Math.PI * 2) * 0.6 + Math.sin((seconds / SHIMMER_PERIOD * 2.3 + offset * 3) * Math.PI * 2) * 0.4;
        return 1 - SHIMMER * (0.5 + 0.5 * beat);
    }
}
