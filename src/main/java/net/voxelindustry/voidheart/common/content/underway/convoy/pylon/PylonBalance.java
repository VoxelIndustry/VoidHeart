package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

/**
 * The Contravoid Pylon's numbers. Times are in ticks.
 */
public final class PylonBalance
{
    private static final int SECOND = 20;

    /** How far its field reaches once it stands. */
    public static final double RADIUS = 16;
    /** What it draws from the grid every tick from the moment it is set down until it is folded. */
    public static final long   DRAW   = 12;

    public static final int DEPLOY = 10 * SECOND;
    public static final int FOLD   = 10 * SECOND;
    /** How fast its field falls once its draw goes unmet, and rises again once it is met. */
    public static final int FALL   = SECOND;

    /** How often monsters in its field are made sick, matching Void Sickness's own beat so they waste at its pace. */
    public static final int SICKNESS_EVERY = 2 * SECOND;
    /** How long the sickness lasts on one caught outside the field. */
    public static final int SICKNESS_TICKS = 5 * SECOND;

    private PylonBalance()
    {
    }
}
