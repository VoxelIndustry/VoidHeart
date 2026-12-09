package net.voxelindustry.voidheart.common.content.armillary;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;

/**
 * How long a connection to a dungeon holds. A small, shallow bubble gives a short visit and a large, deep one a long one. Every newcomer after the
 * first weighs on it and takes a share of its time, as they bring a wave of mobs, until it is down to its last stretch, which no crowd shortens.
 */
public final class ConnectionSpan
{
    /** How much of the span's weight comes from the bubble's size, the rest coming from its depth. */
    static final float SIZE_WEIGHT = 0.6F;
    /** How far a span may stray from its bubble's, either way. */
    static final float JITTER     = 0.05F;

    /** The share of the whole span each newcomer takes away. */
    public static final float NEWCOMER_SHARE = 0.15F;
    /** Below this share of the whole span left, newcomers take nothing more. */
    public static final float FLOOR_SHARE    = 0.4F;

    private ConnectionSpan()
    {
    }

    /**
     * @param roll from 0 to 1, where the span falls within its jitter
     */
    public static long ticks(long minTicks, long maxTicks, DungeonSize size, int difficulty, float roll)
    {
        long max = Math.max(minTicks, maxTicks);
        float span = SIZE_WEIGHT * sizeShare(size) + (1 - SIZE_WEIGHT) * depthShare(difficulty);
        float base = minTicks + (max - minTicks) * span;
        float jitter = 1 + JITTER * (2 * Math.clamp(roll, 0, 1) - 1);
        return Math.max(1, Math.round(base * jitter));
    }

    static float sizeShare(DungeonSize size)
    {
        return size.ordinal() / (float) (DungeonSize.values().length - 1);
    }

    static float depthShare(int difficulty)
    {
        int clamped = Math.clamp(difficulty, DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY);
        return (clamped - DungeonAddress.MIN_DIFFICULTY) / (float) (DungeonAddress.MAX_DIFFICULTY - DungeonAddress.MIN_DIFFICULTY);
    }

    /**
     * @return the time left once a newcomer has come in, never under the floor, nor more than was left
     */
    public static long afterNewcomer(long remaining, long duration)
    {
        long floor = Math.round(duration * (double) FLOOR_SHARE);
        if (remaining <= floor)
            return remaining;
        return Math.max(floor, remaining - Math.round(duration * (double) NEWCOMER_SHARE));
    }
}
