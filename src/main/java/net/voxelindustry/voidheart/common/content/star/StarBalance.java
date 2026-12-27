package net.voxelindustry.voidheart.common.content.star;

/**
 * Every number of Astra Husbandry's stars. All are guesses to tune from play. Pure, so the rules built on it are unit tested.
 */
public final class StarBalance
{
    // Kindling: ten minutes of an unbroken beam, which asks for more the further it gets
    public static final int  KINDLING_TICKS      = 10 * 60 * 20;
    public static final int  FALTER_PACE         = 3;
    public static final long KINDLING_ENERGY_MIN = 500;
    public static final long KINDLING_ENERGY_MAX = 2_000;
    public static final int  KINDLING_FIERY_MIN  = 10;
    public static final int  KINDLING_FIERY_MAX  = 40;
    /** How long the beam lasts at its hungriest on what the lance holds. */
    public static final int  LANCE_KEPT_TICKS    = 40;

    // Breeding
    /** Essence that takes a trait from the middle to either end. */
    public static final int    ESSENCE_TO_END      = 60_000;
    /** How much more Contravoid does than any other essence, being far dearer. */
    public static final int    CONTRAVOID_STRENGTH = 4;
    /** How much the other two traits slacken toward the middle for what one is moved. */
    public static final double SLACK               = 0.25;
    /** A trait this far from the middle shows, and counts as had. */
    public static final double FAR                 = 0.6;
    /** Strength of all it was ever fed at which it grows a size. */
    public static final long[] GROWTH              = { 0, 300_000, 1_500_000 };

    // Overfeeding
    /** Essence it swallows in a tick without trembling: what two sluices bring. */
    public static final int    SWALLOW       = 50;
    /** What it may have in its throat before it flares, and the share of that from which it trembles. */
    public static final int    GORGE         = 10_000;
    public static final double TREMBLES_FROM = 0.25;
    /** Share of the whole way between a trait's ends a flare throws it back by. */
    public static final double FLARE_SETBACK = 0.1;
    public static final int    FLARE_TICKS   = 60 * 20;
    public static final double FLARE_REACH   = 6;

    // Sins
    public static final int   SINS_BORNE   = 2;
    /** Metal fed from which each step of a sin shows. */
    public static final int[] SIN_STEPS    = { 8, 24, 64 };
    public static final int   SALT_WASHES  = 4;
    /** What Wrath leaves of the gorge at each of its steps. */
    public static final double[] WRATH_GORGE = { 0.8, 0.65, 0.5 };

    // Brilliance
    public static final double   BRILLIANCE          = 1_000;
    public static final double[] BRILLIANCE_BY_SIZE  = { 1, 1.5, 2.5 };
    public static final int      BRILLIANCE_TICKS    = 10 * 60 * 20;
    /** How deep Greed lets it be overdrawn at each of its steps, as a share of the whole. What is owed comes back at half the pace. */
    public static final double[] GREED_DEBT          = { 0.2, 0.35, 0.5 };
    public static final double   DEBT_PACE           = 0.5;

    /** What one sluice passes in a tick, and how much of that it may have saved up. */
    public static final int SLUICE_PASSES = 25;
    public static final int SLUICE_KEEPS  = 250;

    private StarBalance()
    {
    }

    /** Void energy the beam takes in a tick with the seed this far kindled. */
    public static long kindlingEnergy(double share)
    {
        return Math.round(KINDLING_ENERGY_MIN + (KINDLING_ENERGY_MAX - KINDLING_ENERGY_MIN) * Math.clamp(share, 0, 1));
    }

    /** Fiery the beam takes in a tick with the seed this far kindled. */
    public static int kindlingFiery(double share)
    {
        return (int) Math.round(KINDLING_FIERY_MIN + (KINDLING_FIERY_MAX - KINDLING_FIERY_MIN) * Math.clamp(share, 0, 1));
    }
}
