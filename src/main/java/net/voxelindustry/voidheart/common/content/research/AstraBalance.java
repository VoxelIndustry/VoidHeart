package net.voxelindustry.voidheart.common.content.research;

/**
 * The numbers of the astras on the star's face, kept together for tuning. A player first reaches it with some 100 to 200 insights unspent, which should
 * pay for one to three breakthroughs and never the whole face. A first breakthrough takes under three minutes of a cold astra, and an astra kept fed settles
 * near three times as fast: the rate and the heats go with the prices, so scale them together.
 */
public final class AstraBalance
{
    /** Insights the first breakthrough of a constellation takes. */
    public static final double FIRST_COST = 60;
    /** Insights each breakthrough made adds to the price of the next, in that constellation alone. */
    public static final double COST_STEP  = 30;

    /** Insights a cold astra works through in a second. */
    public static final double BASE_RATE  = 1 / 3D;
    /** What the burn adds to that at most, as a multiple of it. */
    public static final double BURN_MAX   = 3;
    /** Insights worked through lately that bring the burn halfway to its most. */
    public static final double BURN_HALF  = 100;
    /** Seconds the heat of what was worked through takes to halve once the astra stops. */
    public static final double HEAT_HALF_LIFE = 120;

    /** Heat from which an astra is kindled, then ablaze, as its look and tooltip tell. */
    public static final double KINDLED_HEAT = 30;
    public static final double ABLAZE_HEAT  = 100;

    /** How many insights a plain press feeds or takes back at once; with shift it feeds all the next breakthrough lacks, or takes back all that waits. */
    public static final int PRESS_FEED = 10;

    private AstraBalance()
    {
    }
}
