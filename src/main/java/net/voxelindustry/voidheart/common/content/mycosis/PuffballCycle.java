package net.voxelindustry.voidheart.common.content.mycosis;

import it.unimi.dsi.fastutil.HashCommon;

/**
 * A spore puffball's life, worked out from how long ago it burst: it swells a moment when a player comes near or it is struck, bursts into a cloud of
 * spores that spreads as it lingers, and grows back through three stages before it can burst again. Pure, so the block, its tests and the game test share
 * one clock.
 */
public final class PuffballCycle
{
    /** How close a player's feet must come to the puffball's middle for it to swell. */
    public static final double TRIGGER_RANGE = 2;
    /** The wheeze before the burst, the one warning a player gets. */
    public static final int SWELL_TICKS = 10;
    /** How long the cloud lingers. */
    public static final int CLOUD_TICKS = 120;
    /** The cloud starts this wide round the puffball and spreads to {@link #CLOUD_MOST_RADIUS} as it lingers, so a flame a little way off catches late. */
    public static final double CLOUD_LEAST_RADIUS = 1.2;
    public static final double CLOUD_MOST_RADIUS = 2.5;
    /** How often the cloud touches what breathes it, and looks for a flame. */
    public static final int PULSE_TICKS = 5;
    /** Each breath of spores keeps a creature blind and sick this long, so it lasts a little past the cloud. */
    public static final int BLIND_TICKS = 50;
    public static final int NAUSEA_TICKS = 140;
    public static final float FLASH_DAMAGE = 3;
    public static final int FLASH_FIRE_SECONDS = 4;

    public static final int SPENT = 0;
    public static final int RIPE = 3;
    /** Each stage of regrowth lasts between these, so a burst puffball is ripe again in one to two minutes. */
    public static final int MIN_STAGE_TICKS = 400;
    public static final int STAGE_SPREAD_TICKS = 400;

    private PuffballCycle()
    {
    }

    public static long seed(long position)
    {
        return HashCommon.murmurHash3(position ^ 0x50FF_BA11L);
    }

    /** How long a puffball stays at one stage of its regrowth before the next. */
    public static int stageTicks(long seed, int stage)
    {
        long hash = HashCommon.murmurHash3(seed + stage * 0x9E37_79B9L);
        return MIN_STAGE_TICKS + (int) Math.floorMod(hash, STAGE_SPREAD_TICKS);
    }

    /**
     * The stage a puffball has grown back to, so many ticks after it burst: {@link #SPENT} at first, {@link #RIPE} at last.
     */
    public static int stage(long seed, long sinceBurst)
    {
        if (sinceBurst < 0)
            return SPENT;
        long elapsed = 0;
        for (int stage = SPENT; stage < RIPE; stage++)
        {
            elapsed += stageTicks(seed, stage);
            if (sinceBurst < elapsed)
                return stage;
        }
        return RIPE;
    }

    /** How long a puffball takes to be ripe again after bursting. */
    public static long regrowTicks(long seed)
    {
        long total = 0;
        for (int stage = SPENT; stage < RIPE; stage++)
            total += stageTicks(seed, stage);
        return total;
    }

    /** How far the cloud reaches so many ticks after the burst, or 0 once it has gone. */
    public static double cloudRadius(long sinceBurst)
    {
        if (sinceBurst < 0 || sinceBurst >= CLOUD_TICKS)
            return 0;
        return CLOUD_LEAST_RADIUS + (CLOUD_MOST_RADIUS - CLOUD_LEAST_RADIUS) * sinceBurst / (double) CLOUD_TICKS;
    }

    public static boolean inCloud(double dx, double dy, double dz, double radius)
    {
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    public static boolean senses(double dx, double dy, double dz)
    {
        return dx * dx + dy * dy + dz * dz <= TRIGGER_RANGE * TRIGGER_RANGE;
    }
}
