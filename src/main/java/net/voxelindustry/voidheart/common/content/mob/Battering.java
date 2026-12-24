package net.voxelindustry.voidheart.common.content.mob;

import net.voxelindustry.voidheart.common.content.underway.security.KickRules;

/** How mobs sent at something that must be defended batter down what is built round it. The numbers are guesses, to tune in play. Pure. */
public final class Battering
{
    /** Ticks between two looks for a way in. */
    public static final int LOOK_EVERY = 40;
    /** Ticks between two blows on a wall. */
    public static final int BLOW_EVERY = 20;
    /** Ticks a mob walks to where it batters from before it looks again. */
    public static final int WALK_TICKS = 160;
    /** Ticks a mob that finds its own way, as fliers and crawlers do, gets no nearer before it batters what stands before it. */
    public static final int STUCK_TICKS = 60;
    /** Ticks with neither a way in nor a wall to break before a mob sinks away and comes up again beside what it is sent at. */
    public static final int RESURFACE_TICKS = 15 * 20;
    /** How much nearer counts as getting nearer, in blocks. */
    public static final double PROGRESS = 0.75;
    /** How far ahead of itself a mob that finds its own way batters, in blocks. */
    public static final double REACH = 3.5;

    private Battering()
    {
    }

    /** @return how many blows bring a block down: two for what builders carry, more the harder it is, so a wall buys time but never safety */
    public static int blows(float hardness)
    {
        return 1 + KickRules.kicks(hardness);
    }

    /** What a mob that finds its own way does next. */
    public enum Next
    {
        GO_ON,
        BATTER,
        RESURFACE
    }

    /**
     * @param stuck    ticks since it last got nearer or broke something
     * @param breaches whether something it can break stands in its way within reach
     */
    public static Next next(int stuck, boolean breaches)
    {
        if (stuck >= STUCK_TICKS && breaches)
            return Next.BATTER;
        return stuck >= RESURFACE_TICKS ? Next.RESURFACE : Next.GO_ON;
    }
}
