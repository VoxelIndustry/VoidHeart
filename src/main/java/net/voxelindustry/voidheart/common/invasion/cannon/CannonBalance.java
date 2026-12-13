package net.voxelindustry.voidheart.common.invasion.cannon;

/**
 * Every number of the Contravoid Cannon. All are guesses until play tunes them.
 */
public final class CannonBalance
{
    // How far round it reaches a breach, across the land
    public static final double RANGE          = 128;
    // While it fires: void energy drawn and Contravoid spent a tick, and the Contravoid it holds at most
    public static final long   ENERGY_PER_TICK     = 300;
    public static final int    CONTRAVOID_PER_TICK = 10;
    public static final int    CONTRAVOID_TANK     = 4_000;
    // Harm a tick its beam deals a rib or a valve
    public static final float  HARM_PER_TICK  = 6;
    // How fast its barrel turns, in degrees a tick, and how near on target it must be to fire
    public static final float  SLEW_PER_TICK  = 2.5F;
    public static final float  ON_TARGET      = 2;
    // While it beams a sky tear, the tear answers every so often: a gorger dropped on it from this high, and a clump of spores, this far off at most
    public static final int    ANSWER_TICKS   = 5 * 20;
    public static final int    ANSWER_HEIGHT  = 24;
    public static final int    ANSWER_SPREAD  = 8;

    private CannonBalance()
    {
    }
}
