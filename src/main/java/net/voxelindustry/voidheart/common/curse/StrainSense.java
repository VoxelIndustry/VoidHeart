package net.voxelindustry.voidheart.common.curse;

import org.jspecify.annotations.Nullable;

/**
 * What a player senses of their hidden corruption against the strain they bear: nothing while it is low, a whisper as it nears what they bear, another
 * once it is past, and one more when it falls back under. It settles with a little slack, so a gauge resting on a line never whispers twice.
 */
public final class StrainSense
{
    public enum Stage
    {
        CLEAR, NEAR, PAST
    }

    public static final String NEAR_KEY  = "voidheart.strain.near";
    public static final String PAST_KEY  = "voidheart.strain.past";
    public static final String EASED_KEY = "voidheart.strain.eased";

    private StrainSense()
    {
    }

    /**
     * Where corruption stands against what the player bears, without slack.
     */
    public static Stage stage(int level, int tolerance)
    {
        if (level > tolerance)
            return Stage.PAST;
        if (level > 0 && level >= nearFrom(tolerance))
            return Stage.NEAR;
        return Stage.CLEAR;
    }

    /**
     * The stage after {@code last}: it rises as soon as corruption reaches the next one, and falls only once it is {@link CorruptionBalance#STRAIN_SLACK}
     * under the line it crossed, or gone altogether.
     */
    public static Stage settle(Stage last, int level, int tolerance)
    {
        var now = stage(level, tolerance);
        if (now.ordinal() >= last.ordinal() || level <= 0)
            return now;
        if (last == Stage.PAST && level > tolerance - CorruptionBalance.STRAIN_SLACK)
            return Stage.PAST;
        if (now == Stage.CLEAR && level > nearFrom(tolerance) - CorruptionBalance.STRAIN_SLACK)
            return Stage.NEAR;
        return now;
    }

    private static int nearFrom(int tolerance)
    {
        return tolerance - CorruptionBalance.STRAIN_NEAR_MARGIN;
    }

    /**
     * The line the void whispers as the stage moves, or null when it keeps silent.
     */
    public static @Nullable String whisper(Stage last, Stage now)
    {
        if (now == last)
            return null;
        if (now == Stage.PAST)
            return PAST_KEY;
        if (last == Stage.PAST)
            return EASED_KEY;
        return now == Stage.NEAR ? NEAR_KEY : null;
    }
}
