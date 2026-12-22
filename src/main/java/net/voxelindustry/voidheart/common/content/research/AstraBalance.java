package net.voxelindustry.voidheart.common.content.research;

/**
 * The numbers of the astras on the star's face, kept together for tuning. First guesses: a first breakthrough takes about three minutes of a cold astra,
 * and an astra kept fed settles near three times as fast.
 */
public final class AstraBalance
{
    /** Insights the first breakthrough of a constellation takes. */
    public static final double FIRST_COST = 6;
    /** Insights each breakthrough made adds to the price of the next, in that constellation alone. */
    public static final double COST_STEP  = 3;

    /** Insights a cold astra works through in a second. */
    public static final double BASE_RATE  = 1 / 30D;
    /** What the burn adds to that at most, as a multiple of it. */
    public static final double BURN_MAX   = 3;
    /** Insights worked through lately that bring the burn halfway to its most. */
    public static final double BURN_HALF  = 10;
    /** Seconds the heat of what was worked through takes to halve once the astra stops. */
    public static final double HEAT_HALF_LIFE = 120;

    /** Heat from which an astra is kindled, then ablaze, as its look and tooltip tell. */
    public static final double KINDLED_HEAT = 3;
    public static final double ABLAZE_HEAT  = 10;

    /** How many insights a press with shift feeds at once, as the repository's insight plate pours. */
    public static final int SHIFT_FEED = 10;

    private AstraBalance()
    {
    }
}
