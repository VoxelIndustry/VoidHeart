package net.voxelindustry.voidheart.common.invasion.overgrowth;

/** What the wound in a Monstrance with a Barren graft on it asks to be shut, how fast it takes it, and what one without breathes out. Pure. */
public final class SutureRules
{
    /** What each stage reached adds to its cost, the most it takes a tick and at once, in Contravoid. */
    static final int   PER_STAGE = 2000, INTAKE = 5, BURST = 100;
    /** How many eyes look out of it before any is paid. */
    public static final int EYES = 9;
    /** How long it takes to shut once paid, in ticks. */
    public static final int SHUTS = 60;
    /** What each stage reached has it breathe out in a second with no graft on it, and how near a collector has to stand to catch that, in blocks. */
    static final float LEAKS = 0.5F;
    static final int   LEAKS_TO = 12;

    private SutureRules()
    {
    }

    static int cost(OvergrowthStage stage)
    {
        return PER_STAGE * (stage.ordinal() + 1);
    }

    /** How much of it is paid, from 0 to 1. */
    static float share(int paid, OvergrowthStage stage)
    {
        return Math.clamp((float) paid / cost(stage), 0, 1);
    }

    /** How many eyes still look out of it, one going out for each stretch paid. */
    public static int eyes(float share)
    {
        return Math.clamp((int) Math.ceil((1 - share) * EYES), 0, EYES);
    }

    /** What it may take in all once so many ticks have passed since it last took any and could then have taken {@code left} more. */
    static int may(int left, long since)
    {
        return (int) Math.min(BURST, left + Math.max(0, since) * INTAKE);
    }

    /** What it breathes out in a second. */
    static float leak(OvergrowthStage stage)
    {
        return LEAKS * (stage.ordinal() + 1);
    }
}
