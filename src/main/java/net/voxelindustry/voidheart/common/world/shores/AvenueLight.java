package net.voxelindustry.voidheart.common.world.shores;

/**
 * The lamps of the Lamplighter's avenues ({@link LampAvenue}): whoever stands at a cold one a moment kindles it, and it burns a while, gutters, and goes
 * out, to be kindled again. While it burns the muster's army won't step into its light: a step from outside that would end inside is turned along the
 * light's edge instead, and one already inside walks out. Pure.
 */
public final class AvenueLight
{
    /** A lamp's flame: out, guttering, or burning. */
    public static final int OUT       = 0;
    public static final int GUTTERING = 1;
    public static final int LIT       = 2;

    /** How long someone stands at a cold lamp to kindle it, and how much of that it loses each tick nobody does. */
    public static final int    KINDLE_TICKS = 40;
    public static final int    KINDLE_FADES = 2;
    /** How near a lamp's post, flat, someone stands to kindle it, and how far over or under the post's foot. */
    public static final double KINDLE_REACH = 1.8;
    public static final double KINDLE_BELOW = 0.5;
    public static final double KINDLE_ABOVE = 1.5;
    /** How long a kindled lamp burns before it gutters, and how long it gutters before it goes out: 45 s in all. */
    public static final int    BURN         = 800;
    public static final int    GUTTER       = 100;
    /** How far from its post, flat, a burning and a guttering lamp's light keeps the army out. */
    public static final double SHUN_LIT       = 6;
    public static final double SHUN_GUTTERING = 3.5;
    /** How deep inside a light something must stand to be walked out of it, so one pressed against its edge stays there. */
    public static final double EDGE           = 0.25;
    /** How far past the edge a step cut back to it ends, so it is never counted inside. */
    private static final double PAST_EDGE     = 1e-3;

    private static final int[] LIGHT = { 0, 8, 15 };

    private AvenueLight()
    {
    }

    /** The light a lamp gives. */
    public static int light(int flame)
    {
        return LIGHT[flame];
    }

    /** How far from its post a lamp's light keeps the army out, 0 while it is out. */
    public static double shun(int flame)
    {
        return switch (flame)
        {
            case LIT -> SHUN_LIT;
            case GUTTERING -> SHUN_GUTTERING;
            default -> 0;
        };
    }

    /** Whether someone stands near enough a lamp's post to kindle it, flat, and on the ground round its foot. */
    public static boolean atPost(double x, double y, double z, double postX, double foot, double postZ)
    {
        return Math.hypot(x - postX, z - postZ) <= KINDLE_REACH && y >= foot - KINDLE_BELOW && y <= foot + KINDLE_ABOVE;
    }

    /** Whether a place lies deep enough in a light to be walked out of it. */
    public static boolean deepIn(double x, double z, double postX, double postZ, double radius)
    {
        return inside(x, z, postX, postZ, radius - EDGE);
    }

    /** Whether a place lies in a light of a radius round a post, flat. */
    public static boolean inside(double x, double z, double postX, double postZ, double radius)
    {
        double dx = x - postX, dz = z - postZ;
        return dx * dx + dz * dz < radius * radius;
    }

    /**
     * A step kept out of a light: as it is when it starts inside, which it may leave by, or ends outside; otherwise with its part toward the post taken
     * off, so it slides along the light's edge, and cut back to the edge should that still end inside.
     *
     * @return the step's x and z
     */
    public static double[] keepOut(double x, double z, double dx, double dz, double postX, double postZ, double radius)
    {
        if (radius <= 0 || inside(x, z, postX, postZ, radius) || !inside(x + dx, z + dz, postX, postZ, radius))
            return new double[] { dx, dz };
        double ox = x - postX, oz = z - postZ;
        double away = Math.hypot(ox, oz);
        double ux = ox / away, uz = oz / away;
        double inward = dx * ux + dz * uz;
        double sx = dx, sz = dz;
        if (inward < 0)
        {
            sx -= inward * ux;
            sz -= inward * uz;
        }
        double ex = x + sx - postX, ez = z + sz - postZ;
        double reach = Math.hypot(ex, ez);
        if (reach < radius)
        {
            if (reach < 1e-6)
                return new double[] { 0, 0 };
            sx = postX + ex / reach * (radius + PAST_EDGE) - x;
            sz = postZ + ez / reach * (radius + PAST_EDGE) - z;
        }
        return new double[] { sx, sz };
    }
}
