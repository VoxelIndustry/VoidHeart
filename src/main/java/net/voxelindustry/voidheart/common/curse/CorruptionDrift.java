package net.voxelindustry.voidheart.common.curse;

import org.jspecify.annotations.Nullable;

/**
 * Where a player's corruption drifts over some seconds: up toward the ceiling of the depth they stand in, or away out of the void's reach.
 *
 * @param change whole points to raise by, or to fade by when negative
 * @param carry  the fraction of a point gathered toward the next one, negative while fading, so turning around starts afresh
 */
public record CorruptionDrift(int change, float carry)
{
    private static final CorruptionDrift STILL = new CorruptionDrift(0, 0);

    /**
     * @param depth null out of the void's reach
     */
    public static CorruptionDrift of(int level, float carry, @Nullable VoidDepth depth, float seconds, float fadePerMinute)
    {
        if (depth == null)
            return fade(level, carry, seconds, fadePerMinute);
        if (level >= depth.ceiling() || !(depth.perMinute() > 0))
            return STILL;

        float gathered = Math.max(0, carry) + depth.perMinute() * seconds / 60;
        int points = (int) gathered;
        if (points >= depth.ceiling() - level)
            return new CorruptionDrift(depth.ceiling() - level, 0);
        return new CorruptionDrift(points, gathered - points);
    }

    private static CorruptionDrift fade(int level, float carry, float seconds, float fadePerMinute)
    {
        if (level <= 0 || !(fadePerMinute > 0))
            return STILL;

        float gathered = Math.max(0, -carry) + fadePerMinute * seconds / 60;
        int points = (int) gathered;
        if (points >= level)
            return new CorruptionDrift(-level, 0);
        float left = gathered - points;
        return new CorruptionDrift(-points, left > 0 ? -left : 0);
    }
}
