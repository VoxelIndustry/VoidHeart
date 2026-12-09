package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.util.Mth;

/**
 * The Cap Mother's rules, pure so its tests and game test share them: how a sprout it sows grows, ripens and bursts, how often and how many it sows as it
 * is hurt, where they land round its foe, and its stoop to eat a ripe one and its slam.
 */
public final class CapSowing
{
    // Sprouts --------------------------------------------------------------------------------------------------------------------------------------------

    /** A spore takes root over this long, then grows until it is ripe, and bursts once ripe this long. */
    public static final int ROOT_TICKS = 10;
    public static final int RIPE_AT = 100;
    public static final int BURST_AT = 160;
    /** A burst flashes this far round the sprout, hurting and setting alight every creature in it, the Cap Mother among them. */
    public static final double BURST_RADIUS = 2.5;
    public static final float BURST_DAMAGE = 4;
    public static final int BURST_FIRE_SECONDS = 3;

    public enum Stage
    {
        ROOTING,
        GROWING,
        RIPE,
        BURST
    }

    // Sowing ---------------------------------------------------------------------------------------------------------------------------------------------

    /** Ticks between two volleys, unhurt and at the brink of death. */
    public static final int SOW_INTERVAL_WHOLE = 140;
    public static final int SOW_INTERVAL_SPENT = 60;
    /** How many spores a volley throws, unhurt, below two thirds of its health and below one third. */
    public static final int VOLLEY_WHOLE = 2;
    public static final int VOLLEY_HURT = 3;
    public static final int VOLLEY_SPENT = 4;
    /** It sows only on a foe this close, and never has more than this many of its sprouts standing at once. */
    public static final double SOW_RANGE = 16;
    public static final int MOST_SPROUTS = 12;
    /** Spores land in a ring this wide round its foe. */
    public static final double LAND_NEAR = 1.5;
    public static final double LAND_FAR = 4.5;
    /** The cap shudders this long before a volley, which leaves it on {@link #SOW_THROW}. */
    public static final int SOW_TICKS = 16;
    public static final int SOW_THROW = 10;

    // Feeding --------------------------------------------------------------------------------------------------------------------------------------------

    /** It looks for a ripe sprout to eat once below this share of its health, this far round it, and eats one within reach. */
    public static final float FEED_BELOW = 0.75F;
    public static final double FEED_SEEK = 8;
    public static final double FEED_REACH = 1.9;
    /** A stoop lasts this long, the bite falling on {@link #STOOP_BITE}, and heals this much. */
    public static final int STOOP_TICKS = 22;
    public static final int STOOP_BITE = 14;
    public static final float FEED_HEAL = 16;

    // Slam -----------------------------------------------------------------------------------------------------------------------------------------------

    /** It raises its arms this long before the slam, which lands on whatever stands this close before it. */
    public static final int SLAM_WINDUP = 22;
    public static final int SLAM_TICKS = 36;
    public static final double SLAM_START = 2.6;
    public static final double SLAM_REACH = 3;
    /** How far behind its front a creature may stand and still be struck, as the cosine of the angle off its facing. */
    public static final double SLAM_ARC = -0.2;
    public static final float SLAM_DAMAGE = 9;
    public static final double SLAM_LIFT = 0.45;
    public static final double SLAM_SHOVE = 0.9;
    public static final int SLAM_COOLDOWN = 30;

    private CapSowing()
    {
    }

    public static Stage stage(long age)
    {
        if (age < ROOT_TICKS)
            return Stage.ROOTING;
        if (age < RIPE_AT)
            return Stage.GROWING;
        if (age < BURST_AT)
            return Stage.RIPE;
        return Stage.BURST;
    }

    /** How grown a sprout is, from 0 as the spore lands to 1 ripe. */
    public static float growth(float age)
    {
        return Mth.clamp(age / RIPE_AT, 0, 1);
    }

    /** How near a ripe sprout is to bursting, from 0 as it ripens to 1 as it bursts. */
    public static float swell(float age)
    {
        return Mth.clamp((age - RIPE_AT) / (BURST_AT - RIPE_AT), 0, 1);
    }

    /** Ticks until its next volley, by the share of its health it still has. */
    public static int interval(float health)
    {
        return Math.round(Mth.lerp(Mth.clamp(health, 0, 1), SOW_INTERVAL_SPENT, SOW_INTERVAL_WHOLE));
    }

    /** How many spores a volley throws, by the share of its health it still has. */
    public static int volley(float health)
    {
        if (health > 2 / 3F)
            return VOLLEY_WHOLE;
        if (health > 1 / 3F)
            return VOLLEY_HURT;
        return VOLLEY_SPENT;
    }

    /** How many it may throw now, with so many of its sprouts already standing. */
    public static int thrown(float health, int standing)
    {
        return Math.max(0, Math.min(volley(health), MOST_SPROUTS - standing));
    }

    /**
     * Where the spore of a volley lands round its foe, as x and z offsets: spread evenly round the ring from a random turn, each at its own random distance
     * within it, so a volley never lands in one heap.
     *
     * @param turn  where the volley starts round the ring, from 0 to 1
     * @param reach where in the ring's width this spore lands, from 0 to 1
     */
    public static double[] landing(int index, int count, double turn, double reach)
    {
        double angle = (turn + index / (double) Math.max(1, count)) * Math.PI * 2;
        double distance = LAND_NEAR + (LAND_FAR - LAND_NEAR) * Mth.clamp(reach, 0, 1);
        return new double[] { Math.cos(angle) * distance, Math.sin(angle) * distance };
    }

    /** Whether it goes looking for a ripe sprout to eat, with this share of its health. */
    public static boolean hungry(float health, float maxHealth)
    {
        return health < maxHealth * FEED_BELOW;
    }

    /** Whether a creature this far from it, this far off its facing, takes the slam. */
    public static boolean slams(double dx, double dz, double facingX, double facingZ)
    {
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > SLAM_REACH)
            return false;
        if (distance < 0.5)
            return true;
        return (dx * facingX + dz * facingZ) / distance >= SLAM_ARC;
    }
}
